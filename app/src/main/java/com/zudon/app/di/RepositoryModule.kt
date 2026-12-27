package com.zudon.app.di

import com.zudon.app.data.repository.BackupRepositoryImpl
import com.zudon.app.data.repository.BarPathRepositoryImpl
import com.zudon.app.data.repository.BiomechanicsRepositoryImpl
import com.zudon.app.data.repository.CoachRepositoryImpl
import com.zudon.app.data.repository.CoachSummaryRepositoryImpl
import com.zudon.app.data.repository.ExerciseDrawingRepositoryImpl
import com.zudon.app.data.repository.LicenceRepositoryImpl
import com.zudon.app.data.repository.ExerciseMediaRepositoryImpl
import com.zudon.app.data.repository.ExerciseRepositoryImpl
import com.zudon.app.data.repository.ProgramRepositoryImpl
import com.zudon.app.data.repository.RoomTransactionRunner
import com.zudon.app.data.repository.SessionRepositoryImpl
import com.zudon.app.data.repository.TemplateRepositoryImpl
import com.zudon.app.data.repository.UserRepositoryImpl
import com.zudon.app.data.repository.WorkoutDraftRepositoryImpl
import com.zudon.app.domain.repository.BackupRepository
import com.zudon.app.domain.repository.BarPathRepository
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.repository.CoachRepository
import com.zudon.app.domain.repository.CoachSummaryRepository
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import com.zudon.app.domain.repository.LicenceRepository
import com.zudon.app.domain.repository.ExerciseMediaRepository
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.repository.ProgramRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.repository.TemplateRepository
import com.zudon.app.domain.repository.TransactionRunner
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.repository.WorkoutDraftRepository
import com.zudon.app.util.barpath.BarPathVideoTracker
import com.zudon.app.util.barpath.PlateHubTracker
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
        impl: com.zudon.app.data.repository.PendingClipRepositoryImpl
    ): com.zudon.app.domain.repository.PendingClipRepository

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
    abstract fun bindLicenceRepository(impl: LicenceRepositoryImpl): LicenceRepository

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
    abstract fun bindMilestoneRepository(impl: com.zudon.app.data.repository.MilestoneRepositoryImpl): com.zudon.app.domain.repository.MilestoneRepository

    /** Offline bar-path tracker. */
    @Binds
    abstract fun bindBarPathVideoTracker(impl: PlateHubTracker): BarPathVideoTracker

    @Binds
    abstract fun bindBuiltInProgramRepository(impl: com.zudon.app.data.repository.BuiltInProgramRepositoryImpl): com.zudon.app.domain.repository.BuiltInProgramRepository

    @Binds
    abstract fun bindWeakPointRulesRepository(impl: com.zudon.app.data.repository.WeakPointRulesRepositoryImpl): com.zudon.app.domain.repository.WeakPointRulesRepository

    @Binds
    abstract fun bindMechanicsRepository(impl: com.zudon.app.data.repository.MechanicsRepositoryImpl): com.zudon.app.domain.repository.MechanicsRepository

    @Binds
    abstract fun bindBodyProfileRepository(impl: com.zudon.app.data.repository.BodyProfileRepositoryImpl): com.zudon.app.domain.repository.BodyProfileRepository

    @Binds
    abstract fun bindExerciseRomRepository(impl: com.zudon.app.data.repository.ExerciseRomRepositoryImpl): com.zudon.app.domain.repository.ExerciseRomRepository

    @Binds
    abstract fun bindLiftStyleRepository(impl: com.zudon.app.data.repository.LiftStyleRepositoryImpl): com.zudon.app.domain.repository.LiftStyleRepository
}
