package com.saiyanstrong.di

import android.content.Context
import androidx.room.Room
import com.saiyanstrong.data.local.MIGRATION_3_4
import com.saiyanstrong.data.local.MIGRATION_4_5
import com.saiyanstrong.data.local.MIGRATION_5_6
import com.saiyanstrong.data.local.MIGRATION_6_7
import com.saiyanstrong.data.local.MIGRATION_7_8
import com.saiyanstrong.data.local.MIGRATION_8_9
import com.saiyanstrong.data.local.MIGRATION_9_10
import com.saiyanstrong.data.local.MIGRATION_10_11
import com.saiyanstrong.data.local.MIGRATION_11_12
import com.saiyanstrong.data.local.MIGRATION_12_13
import com.saiyanstrong.data.local.MIGRATION_13_14
import com.saiyanstrong.data.local.MIGRATION_14_15
import com.saiyanstrong.data.local.MIGRATION_15_16
import com.saiyanstrong.data.local.MIGRATION_16_17
import com.saiyanstrong.data.local.MIGRATION_17_18
import com.saiyanstrong.data.local.MIGRATION_18_19
import com.saiyanstrong.data.local.MIGRATION_19_20
import com.saiyanstrong.data.local.MIGRATION_20_21
import com.saiyanstrong.data.local.MIGRATION_21_22
import com.saiyanstrong.data.local.MIGRATION_22_23
import com.saiyanstrong.data.local.MIGRATION_23_24
import com.saiyanstrong.data.local.MIGRATION_24_25
import com.saiyanstrong.data.local.MIGRATION_25_26
import com.saiyanstrong.data.local.AppDatabase
import com.saiyanstrong.data.local.dao.BarPathMetricsDao
import com.saiyanstrong.data.local.dao.CoachSummaryDao
import com.saiyanstrong.data.local.dao.BodyWeightDao
import com.saiyanstrong.data.local.dao.ExerciseDao
import com.saiyanstrong.data.local.dao.ExerciseLogDao
import com.saiyanstrong.data.local.dao.ProgramDao
import com.saiyanstrong.data.local.dao.SessionDao
import com.saiyanstrong.data.local.dao.SetLogDao
import com.saiyanstrong.data.local.dao.TemplateDao
import com.saiyanstrong.data.local.dao.VideoAnalysisDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "saiyanstrong.db")
            .addMigrations(
                object : androidx.room.migration.Migration(1, 2) {
                    override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                        database.execSQL("ALTER TABLE sessions ADD COLUMN title TEXT NOT NULL DEFAULT ''")
                    }
                },
                object : androidx.room.migration.Migration(2, 3) {
                    override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                        database.execSQL("ALTER TABLE set_logs ADD COLUMN is_failure INTEGER NOT NULL DEFAULT 0")
                    }
                },
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
                MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
                MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26
            )
            .build()

    @Provides
    @Singleton
    fun provideExerciseDao(database: AppDatabase): ExerciseDao = database.exerciseDao()

    @Provides
    @Singleton
    fun provideSessionDao(database: AppDatabase): SessionDao = database.sessionDao()

    @Provides
    @Singleton
    fun provideExerciseLogDao(database: AppDatabase): ExerciseLogDao = database.exerciseLogDao()

    @Provides
    @Singleton
    fun provideSetLogDao(database: AppDatabase): SetLogDao = database.setLogDao()

    @Provides
    @Singleton
    fun provideTemplateDao(database: AppDatabase): TemplateDao = database.templateDao()

    @Provides
    @Singleton
    fun provideProgramDao(database: AppDatabase): ProgramDao = database.programDao()

    @Provides
    @Singleton
    fun provideBodyWeightDao(database: AppDatabase): BodyWeightDao = database.bodyWeightDao()

    @Provides
    @Singleton
    fun provideBarPathMetricsDao(database: AppDatabase): BarPathMetricsDao = database.barPathMetricsDao()

    @Provides
    @Singleton
    fun provideCoachSummaryDao(database: AppDatabase): CoachSummaryDao = database.coachSummaryDao()

    @Provides
    @Singleton
    fun provideVideoAnalysisDao(database: AppDatabase): VideoAnalysisDao = database.videoAnalysisDao()

    @Provides
    @Singleton
    fun provideBodyProfileDao(database: AppDatabase): com.saiyanstrong.data.local.dao.BodyProfileDao = database.bodyProfileDao()

    @Provides
    @Singleton
    fun provideExerciseRomDao(database: AppDatabase): com.saiyanstrong.data.local.dao.ExerciseRomDao = database.exerciseRomDao()

    @Provides
    @Singleton
    fun provideLiftStyleDao(database: AppDatabase): com.saiyanstrong.data.local.dao.LiftStyleDao = database.liftStyleDao()

    @Provides
    @Singleton
    fun providePendingClipDao(database: AppDatabase): com.saiyanstrong.data.local.dao.PendingClipDao = database.pendingClipDao()
}
