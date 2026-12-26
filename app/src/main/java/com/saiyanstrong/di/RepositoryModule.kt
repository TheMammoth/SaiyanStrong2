package com.saiyanstrong.di

import com.saiyanstrong.data.repository.BackupRepositoryImpl
import com.saiyanstrong.data.repository.BarPathRepositoryImpl
import com.saiyanstrong.data.repository.BiomechanicsRepositoryImpl
import com.saiyanstrong.data.repository.CoachRepositoryImpl
import com.saiyanstrong.data.repository.CoachSummaryRepositoryImpl
import com.saiyanstrong.data.repository.ExerciseDrawingRepositoryImpl
import com.saiyanstrong.data.repository.ExerciseMediaRepositoryImpl
import com.saiyanstrong.data.repository.ExerciseRepositoryImpl
import com.saiyanstrong.data.repository.ProgramRepositoryImpl
import com.saiyanstrong.data.repository.RoomTransactionRunner
import com.saiyanstrong.data.repository.SessionRepositoryImpl
import com.saiyanstrong.data.repository.TemplateRepositoryImpl
import com.saiyanstrong.data.repository.UserRepositoryImpl
import com.saiyanstrong.data.repository.WorkoutDraftRepositoryImpl
import com.saiyanstrong.domain.repository.BackupRepository
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.BiomechanicsRepository
import com.saiyanstrong.domain.repository.CoachRepository
import com.saiyanstrong.domain.repository.CoachSummaryRepository
import com.saiyanstrong.domain.repository.ExerciseDrawingRepository
import com.saiyanstrong.domain.repository.ExerciseMediaRepository
import com.saiyanstrong.domain.repository.ExerciseRepository
import com.saiyanstrong.domain.repository.ProgramRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.TemplateRepository
import com.saiyanstrong.domain.repository.TransactionRunner
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.repository.WorkoutDraftRepository
import com.saiyanstrong.util.barpath.BarPathVideoTracker
import com.saiyanstrong.util.barpath.PlateHubTracker
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindExerciseRepository(impl: ExerciseRepositoryImpl): ExerciseRepository

    @Binds
    abstract fun bindSessionRepository(impl: SessionRepositoryImpl): SessionRepository

    @Binds
    abstract fun bindWorkoutDraftRepository(impl: WorkoutDraftRepositoryImpl): WorkoutDraftRepository

    @Binds
    abstract fun bindPendingClipRepository(
        impl: com.saiyanstrong.data.repository.PendingClipRepositoryImpl
    ): com.saiyanstrong.domain.repository.PendingClipRepository

    @Binds
    abstract fun bindTransactionRunner(impl: RoomTransactionRunner): TransactionRunner

    @Binds
    abstract fun bindUserRepository(impl: UserRepositoryImpl): UserRepository

    @Binds
    abstract fun bindTemplateRepository(impl: TemplateRepositoryImpl): TemplateRepository

    @Binds
    abstract fun bindProgramRepository(impl: ProgramRepositoryImpl): ProgramRepository

    @Binds
    abstract fun bindExerciseDrawingRepository(impl: ExerciseDrawingRepositoryImpl): ExerciseDrawingRepository

    @Binds
    abstract fun bindExerciseMediaRepository(impl: ExerciseMediaRepositoryImpl): ExerciseMediaRepository

    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindCoachRepository(impl: CoachRepositoryImpl): CoachRepository

    @Binds
    abstract fun bindCoachSummaryRepository(impl: CoachSummaryRepositoryImpl): CoachSummaryRepository

    @Binds
    abstract fun bindBarPathRepository(impl: BarPathRepositoryImpl): BarPathRepository

    @Binds
    abstract fun bindBiomechanicsRepository(impl: BiomechanicsRepositoryImpl): BiomechanicsRepository

    @Binds
    abstract fun bindMilestoneRepository(impl: com.saiyanstrong.data.repository.MilestoneRepositoryImpl): com.saiyanstrong.domain.repository.MilestoneRepository

    /** Offline bar-path tracker. */
    @Binds
    abstract fun bindBarPathVideoTracker(impl: PlateHubTracker): BarPathVideoTracker

    @Binds
    abstract fun bindBuiltInProgramRepository(impl: com.saiyanstrong.data.repository.BuiltInProgramRepositoryImpl): com.saiyanstrong.domain.repository.BuiltInProgramRepository

    @Binds
    abstract fun bindWeakPointRulesRepository(impl: com.saiyanstrong.data.repository.WeakPointRulesRepositoryImpl): com.saiyanstrong.domain.repository.WeakPointRulesRepository

    @Binds
    abstract fun bindMechanicsRepository(impl: com.saiyanstrong.data.repository.MechanicsRepositoryImpl): com.saiyanstrong.domain.repository.MechanicsRepository

    @Binds
    abstract fun bindBodyProfileRepository(impl: com.saiyanstrong.data.repository.BodyProfileRepositoryImpl): com.saiyanstrong.domain.repository.BodyProfileRepository

    @Binds
    abstract fun bindExerciseRomRepository(impl: com.saiyanstrong.data.repository.ExerciseRomRepositoryImpl): com.saiyanstrong.domain.repository.ExerciseRomRepository

    @Binds
    abstract fun bindLiftStyleRepository(impl: com.saiyanstrong.data.repository.LiftStyleRepositoryImpl): com.saiyanstrong.domain.repository.LiftStyleRepository
}
