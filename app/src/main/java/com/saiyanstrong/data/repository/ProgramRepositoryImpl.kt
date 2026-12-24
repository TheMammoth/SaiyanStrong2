package com.saiyanstrong.data.repository

import androidx.room.withTransaction
import com.saiyanstrong.data.local.AppDatabase
import com.saiyanstrong.data.local.dao.ProgramDao
import com.saiyanstrong.data.local.entity.ProgramDayEntity
import com.saiyanstrong.data.local.entity.ProgramEntity
import com.saiyanstrong.data.local.entity.ProgramRunEntity
import com.saiyanstrong.data.local.entity.ProgramRunLoadEntity
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.BuiltInProgram
import com.saiyanstrong.domain.model.FinishedRun
import com.saiyanstrong.domain.model.PlannedDay
import com.saiyanstrong.domain.model.Program
import com.saiyanstrong.domain.model.ProgramDay
import com.saiyanstrong.domain.model.ProgramPosition
import com.saiyanstrong.domain.model.WeekChange
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.TemplateRepository
import com.saiyanstrong.domain.util.ProgramPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgramRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val programDao: ProgramDao,
    private val templateRepository: TemplateRepository
) : ProgramRepository {

    override fun getPrograms(): Flow<List<Program>> = combine(
        programDao.getPrograms(), programDao.getDays(), templateRepository.getProgramDayTemplates()
    ) { programs, days, templates ->
        val templatesById = templates.associateBy { it.id }
        val daysByProgram = days.groupBy { it.programId }
        programs.map { program ->
            Program(
                id = program.id, name = program.name, description = program.description,
                weeks = program.weeks, daysPerWeek = program.daysPerWeek,
                days = daysByProgram[program.id].orEmpty().mapNotNull { day ->
                    templatesById[day.templateId]?.let { ProgramDay(day.id, ProgramPosition(day.week, day.day), it) }
                }
            )
        }
    }.distinctUntilChanged()

    override fun getActiveProgram(): Flow<ActiveProgram?> = combine(
        programDao.getActiveRun(), getPrograms(), programDao.getRunLoads()
    ) { run, programs, loads ->
        val program = programs.firstOrNull { it.id == run?.programId }
        if (run == null || program == null) null
        else ActiveProgram(run.id, run.startedMs, program, ProgramPosition(run.currentWeek, run.currentDay), loads.filter { it.runId == run.id }.associate { it.exerciseId to it.addedKg })
    }.distinctUntilChanged()

    override fun getLastFinishedRun(): Flow<FinishedRun?> = combine(programDao.getRuns(), getPrograms()) { runs, programs ->
        if (runs.any { it.finishedMs == null }) return@combine null
        val run = runs.maxByOrNull { it.finishedMs ?: 0L } ?: return@combine null
        val program = programs.firstOrNull { it.id == run.programId } ?: return@combine null
        FinishedRun(run.id, program, run.startedMs, run.finishedMs ?: return@combine null)
    }.distinctUntilChanged()

    override fun getDayPositions(): Flow<Map<Long, ProgramPosition>> =
        programDao.getDays().map { days -> days.associate { it.id to ProgramPosition(it.week, it.day) } }.distinctUntilChanged()

    override suspend fun createProgram(name: String, weeks: Int, daysPerWeek: Int): Long = appDatabase.withTransaction {
        val programId = programDao.insert(
            ProgramEntity(name = name, createdMs = System.currentTimeMillis(), weeks = weeks, daysPerWeek = daysPerWeek)
        )
        addMissingDays(programId, weeks, daysPerWeek)
        programId
    }

    override suspend fun createFromBuiltIn(builtIn: BuiltInProgram, days: List<PlannedDay>): Long = appDatabase.withTransaction {
        val programId = programDao.insert(
            ProgramEntity(
                name = builtIn.name, description = builtIn.goal, createdMs = System.currentTimeMillis(), builtInKey = builtIn.key,
                weeks = builtIn.weeks, daysPerWeek = builtIn.daysPerWeek
            )
        )
        days.forEach { day ->
            val templateId = templateRepository.saveTemplate(day.name, day.exercises)
            programDao.insertDay(
                ProgramDayEntity(programId = programId, week = day.position.week, day = day.position.day, templateId = templateId)
            )
        }
        programId
    }

    override suspend fun updateProgram(programId: Long, name: String, weeks: Int, daysPerWeek: Int) = appDatabase.withTransaction {
        programDao.update(programId, name, weeks, daysPerWeek)
        // A day's row goes with its template.
        programDao.getDaysOf(programId)
            .filter { it.week > weeks || it.day > daysPerWeek }
            .forEach { templateRepository.deleteTemplate(it.templateId) }
        addMissingDays(programId, weeks, daysPerWeek)
        programDao.getActiveRun().first()?.takeIf { it.programId == programId }?.let { run ->
            val position = ProgramPlanner.clamp(ProgramPosition(run.currentWeek, run.currentDay), weeks, daysPerWeek)
            programDao.updatePosition(run.id, position.week, position.day)
        }
        Unit
    }

    private suspend fun addMissingDays(programId: Long, weeks: Int, daysPerWeek: Int) {
        val existing = programDao.getDaysOf(programId).map { it.week to it.day }.toSet()
        for (week in 1..weeks) for (day in 1..daysPerWeek) {
            if (week to day in existing) continue
            val templateId = templateRepository.saveTemplate("Day $day", emptyList())
            programDao.insertDay(ProgramDayEntity(programId = programId, week = week, day = day, templateId = templateId))
        }
    }

    override suspend fun copyToNextWeek(programId: Long, week: Int, change: WeekChange) {
        val program = getPrograms().first().firstOrNull { it.id == programId } ?: return
        appDatabase.withTransaction {
            program.daysOfWeek(week).forEach { source ->
                val target = program.dayAt(source.position.copy(week = week + 1)) ?: return@forEach
                templateRepository.updateTemplate(
                    target.template.id, source.template.name, ProgramPlanner.change(source.template.exercises, change)
                )
            }
        }
    }

    override suspend fun deleteProgram(programId: Long) = appDatabase.withTransaction {
        programDao.getDaysOf(programId).forEach { templateRepository.deleteTemplate(it.templateId) }
        programDao.deleteById(programId)
    }

    override suspend fun startProgram(programId: Long) = appDatabase.withTransaction {
        programDao.deleteActiveRuns()
        programDao.insertRun(
            ProgramRunEntity(programId = programId, startedMs = System.currentTimeMillis(), currentWeek = 1, currentDay = 1)
        )
        Unit
    }

    override suspend fun stopProgram() = programDao.deleteActiveRuns()

    override suspend fun moveRun(runId: Long, position: ProgramPosition?) =
        if (position == null) programDao.finishRun(runId, System.currentTimeMillis())
        else programDao.updatePosition(runId, position.week, position.day)

    override suspend fun setAddedKg(runId: Long, exerciseId: Int, addedKg: Double) =
        programDao.setRunLoad(ProgramRunLoadEntity(runId, exerciseId, addedKg))
}
