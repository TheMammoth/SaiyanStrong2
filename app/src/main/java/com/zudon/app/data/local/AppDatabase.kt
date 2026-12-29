package com.zudon.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zudon.app.data.local.dao.BarPathMetricsDao
import com.zudon.app.data.local.dao.CoachSummaryDao
import com.zudon.app.data.local.dao.BodyWeightDao
import com.zudon.app.data.local.dao.ExerciseDao
import com.zudon.app.data.local.dao.ExerciseLogDao
import com.zudon.app.data.local.dao.ProgramDao
import com.zudon.app.data.local.dao.SessionDao
import com.zudon.app.data.local.dao.SetLogDao
import com.zudon.app.data.local.dao.TemplateDao
import com.zudon.app.data.local.dao.VideoAnalysisDao
import com.zudon.app.data.local.entity.BarPathMetricsEntity
import com.zudon.app.data.local.entity.CoachSummaryEntity
import com.zudon.app.data.local.entity.BodyWeightEntity
import com.zudon.app.data.local.dao.BodyProfileDao
import com.zudon.app.data.local.dao.ExerciseRomDao
import com.zudon.app.data.local.entity.BodyProfileEntity
import com.zudon.app.data.local.entity.ExerciseRomEntity
import com.zudon.app.data.local.entity.ExerciseEntity
import com.zudon.app.data.local.entity.ExerciseLogEntity
import com.zudon.app.data.local.entity.ExerciseNoteEntity
import com.zudon.app.data.local.entity.ProgramDayEntity
import com.zudon.app.data.local.entity.ProgramEntity
import com.zudon.app.data.local.entity.ProgramRunEntity
import com.zudon.app.data.local.entity.ProgramRunLoadEntity
import com.zudon.app.data.local.entity.SessionEntity
import com.zudon.app.data.local.entity.SetLogEntity
import com.zudon.app.data.local.entity.TemplateEntity
import com.zudon.app.data.local.entity.TemplateExerciseEntity
import com.zudon.app.data.local.entity.TemplateSetEntity
import com.zudon.app.data.local.entity.VideoAnalysisEntity

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Clear exercises so ExerciseSeeder re-inserts updated names on next app launch
        database.execSQL("DELETE FROM exercises")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `templates` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`created_ms` INTEGER NOT NULL)"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `template_exercises` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`template_id` INTEGER NOT NULL, " +
                "`exercise_id` INTEGER NOT NULL, " +
                "`order_index` INTEGER NOT NULL, " +
                "FOREIGN KEY(`template_id`) REFERENCES `templates`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_template_exercises_template_id` ON `template_exercises` (`template_id`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_template_exercises_exercise_id` ON `template_exercises` (`exercise_id`)")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `body_weight_logs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date_ms` INTEGER NOT NULL, " +
                "`weight_kg` REAL NOT NULL)"
        )
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE exercises ADD COLUMN rest_timer_sec INTEGER")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE templates ADD COLUMN is_from_coach INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `bar_path_metrics` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`set_log_id` INTEGER NOT NULL, " +
                "`peak_velocity_ms` REAL NOT NULL, " +
                "`mean_concentric_velocity_ms` REAL NOT NULL, " +
                "`peak_power_watts` REAL NOT NULL, " +
                "`mean_power_watts` REAL NOT NULL, " +
                "`range_of_motion_cm` REAL NOT NULL, " +
                "`bar_path_deviation_cm` REAL NOT NULL, " +
                "`velocity_zone` TEXT NOT NULL, " +
                "FOREIGN KEY(`set_log_id`) REFERENCES `set_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bar_path_metrics_set_log_id` ON `bar_path_metrics` (`set_log_id`)")
    }
}

// Widens bar_path_metrics from "one row per set" to "one row per exercise, optionally
// linked to a set" so a standalone (non-workout) bar path analysis has somewhere to live.
// SQLite can't alter a column's NOT NULL-ness or drop a unique index in place, so this is
// a full table-recreate migration: build the new shape, backfill exercise_id/created_at_ms
// for existing (always set-linked) rows via a join, swap the table, recreate indices.
// v10: per-rep detail metrics + the rep's full time series (JSON) on bar_path_metrics — all nullable,
// so plain ADD COLUMNs; older rows simply have no details.
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(database: SupportSQLiteDatabase) {
        listOf(
            "series_json TEXT", "lift_off_ms INTEGER", "concentric_end_ms INTEGER", "full_lockout_cm REAL",
            "peak_velocity_height_cm REAL", "sticking_velocity_ms REAL", "sticking_height_cm REAL",
            "second_peak_velocity_ms REAL", "second_peak_height_cm REAL", "drift_min_cm REAL", "drift_max_cm REAL",
            "eccentric_duration_ms INTEGER", "peak_eccentric_velocity_ms REAL", "eccentric_start_ms INTEGER",
        ).forEach { database.execSQL("ALTER TABLE `bar_path_metrics` ADD COLUMN $it") }
    }
}

// v11: Coach summary cache (one row per rep request already answered by the vbt-summary function).
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `coach_summaries` (" +
                "`request_hash` TEXT NOT NULL, `summary` TEXT NOT NULL, `created_at_ms` INTEGER NOT NULL, " +
                "PRIMARY KEY(`request_hash`))"
        )
    }
}

/** v12: one row per analysed video (trim range, set link); reps point to it via analysis_id. */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `velocity_loss` REAL")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `rep1_mean_velocity_ms` REAL")
    }
}

/** v16: body measurements for Work (kJ). Adds a table only; existing data is untouched. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `body_profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measured_at_ms` INTEGER NOT NULL, `height_cm` REAL NOT NULL, `knuckle_height_cm` REAL, " +
                "`shoulder_height_cm` REAL, `upper_arm_cm` REAL, `forearm_cm` REAL, `foot_lever_cm` REAL)"
        )
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `set_logs` ADD COLUMN `set_type` TEXT NOT NULL DEFAULT 'WORK'")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `thumbnail_path` TEXT")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `track_path` TEXT")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `video_start_us` INTEGER")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `meters_per_pixel` REAL")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `mass_kg` REAL")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `is_pr` INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `is_gallery` INTEGER NOT NULL DEFAULT 0")
        // Every analysis saved without a set so far came from the gallery/Home card.
        database.execSQL("UPDATE `video_analyses` SET `is_gallery` = 1 WHERE `set_log_id` IS NULL")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `confidence_level` TEXT")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `cam_shift_pct` REAL")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `rejected_frac` REAL")
        database.execSQL("ALTER TABLE `video_analyses` ADD COLUMN `median_inliers` INTEGER")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `video_analyses` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`set_log_id` INTEGER, " +
                "`exercise_id` INTEGER NOT NULL, " +
                "`created_at_ms` INTEGER NOT NULL, " +
                "`video_path` TEXT, " +
                "`trim_start_us` INTEGER NOT NULL, " +
                "`trim_end_us` INTEGER NOT NULL, " +
                "FOREIGN KEY(`set_log_id`) REFERENCES `set_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)"
        )
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_video_analyses_set_log_id` ON `video_analyses` (`set_log_id`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_video_analyses_exercise_id` ON `video_analyses` (`exercise_id`)")
        database.execSQL("ALTER TABLE `bar_path_metrics` ADD COLUMN `analysis_id` INTEGER")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_bar_path_metrics_analysis_id` ON `bar_path_metrics` (`analysis_id`)")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE `bar_path_metrics_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`set_log_id` INTEGER, " +
                "`exercise_id` INTEGER NOT NULL, " +
                "`created_at_ms` INTEGER NOT NULL, " +
                "`peak_velocity_ms` REAL NOT NULL, " +
                "`mean_concentric_velocity_ms` REAL NOT NULL, " +
                "`peak_power_watts` REAL NOT NULL, " +
                "`mean_power_watts` REAL NOT NULL, " +
                "`range_of_motion_cm` REAL NOT NULL, " +
                "`bar_path_deviation_cm` REAL NOT NULL, " +
                "`velocity_zone` TEXT NOT NULL, " +
                "FOREIGN KEY(`set_log_id`) REFERENCES `set_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)"
        )
        database.execSQL(
            "INSERT INTO `bar_path_metrics_new` " +
                "(id, set_log_id, exercise_id, created_at_ms, peak_velocity_ms, mean_concentric_velocity_ms, " +
                "peak_power_watts, mean_power_watts, range_of_motion_cm, bar_path_deviation_cm, velocity_zone) " +
                "SELECT bpm.id, bpm.set_log_id, " +
                "(SELECT el.exercise_id FROM set_logs sl JOIN exercise_logs el ON el.id = sl.exercise_log_id WHERE sl.id = bpm.set_log_id), " +
                "(SELECT sl.timestamp_ms FROM set_logs sl WHERE sl.id = bpm.set_log_id), " +
                "bpm.peak_velocity_ms, bpm.mean_concentric_velocity_ms, bpm.peak_power_watts, bpm.mean_power_watts, " +
                "bpm.range_of_motion_cm, bpm.bar_path_deviation_cm, bpm.velocity_zone " +
                "FROM bar_path_metrics bpm"
        )
        database.execSQL("DROP TABLE `bar_path_metrics`")
        database.execSQL("ALTER TABLE `bar_path_metrics_new` RENAME TO `bar_path_metrics`")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_bar_path_metrics_set_log_id` ON `bar_path_metrics` (`set_log_id`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_bar_path_metrics_exercise_id` ON `bar_path_metrics` (`exercise_id`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_bar_path_metrics_created_at_ms` ON `bar_path_metrics` (`created_at_ms`)")
    }
}

/** W3: ranges of motion measured by hand. Only adds a table. */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_roms` (`exercise_id` INTEGER NOT NULL, `rom_cm` REAL NOT NULL, " +
                "`source` TEXT NOT NULL, `measured_at_ms` INTEGER NOT NULL, PRIMARY KEY(`exercise_id`))"
        )
    }
}

/** Knee and hip height, calf and curl range: empty columns, existing measurements stay. */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(database: SupportSQLiteDatabase) {
        listOf("knee_height_cm", "hip_height_cm", "calf_range_cm", "curl_range_cm").forEach { column ->
            database.execSQL("ALTER TABLE `body_profiles` ADD COLUMN `$column` REAL")
        }
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `body_profiles` ADD COLUMN `squat_hip_cm` REAL")
    }
}

/** Lift styles: a new table and an empty style column on sets (old sets stay untagged). */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `lift_styles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exercise_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `bar_position` TEXT, " +
                "`squat_hip_cm` REAL, `arch` TEXT, `grip_width_cm` REAL, `stance` TEXT, `rep_stop` TEXT, " +
                "`archived` INTEGER NOT NULL DEFAULT 0)"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_lift_styles_exercise_id` ON `lift_styles` (`exercise_id`)")
        database.execSQL("ALTER TABLE `set_logs` ADD COLUMN `style_id` INTEGER")
    }
}

/** Tape measurements per style: the table is rebuilt with a style column (0 = no style), every row copied. */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_roms_new` (`exercise_id` INTEGER NOT NULL, `style_id` INTEGER NOT NULL, " +
                "`rom_cm` REAL NOT NULL, `source` TEXT NOT NULL, `measured_at_ms` INTEGER NOT NULL, " +
                "PRIMARY KEY(`exercise_id`, `style_id`))"
        )
        database.execSQL(
            "INSERT INTO `exercise_roms_new` (`exercise_id`, `style_id`, `rom_cm`, `source`, `measured_at_ms`) " +
                "SELECT `exercise_id`, 0, `rom_cm`, `source`, `measured_at_ms` FROM `exercise_roms`"
        )
        database.execSQL("DROP TABLE `exercise_roms`")
        database.execSQL("ALTER TABLE `exercise_roms_new` RENAME TO `exercise_roms`")
    }
}

/** Knee travel at the bottom of the squat, for the normal squat and per style. */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `body_profiles` ADD COLUMN `knee_travel_cm` REAL")
        database.execSQL("ALTER TABLE `lift_styles` ADD COLUMN `knee_travel_cm` REAL")
    }
}

/** Planned sets and notes in templates, and a fixed max per exercise for % targets. */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `template_sets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`template_exercise_id` INTEGER NOT NULL, " +
                "`set_number` INTEGER NOT NULL, " +
                "`set_type` TEXT NOT NULL, " +
                "`reps_min` INTEGER NOT NULL, " +
                "`reps_max` INTEGER NOT NULL, " +
                "`is_amrap` INTEGER NOT NULL, " +
                "`load_mode` TEXT NOT NULL, " +
                "`target_kg` REAL, " +
                "`target_percent` REAL, " +
                "`target_rpe` REAL, " +
                "`rest_sec` INTEGER, " +
                "FOREIGN KEY(`template_exercise_id`) REFERENCES `template_exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_template_sets_template_exercise_id` ON `template_sets` (`template_exercise_id`)")
        database.execSQL("ALTER TABLE `template_exercises` ADD COLUMN `note` TEXT")
        database.execSQL("ALTER TABLE `exercises` ADD COLUMN `fixed_max_kg` REAL")
    }
}

/** Supersets in workouts and templates, and the user's own note per exercise. */
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `exercise_logs` ADD COLUMN `superset_group` INTEGER")
        database.execSQL("ALTER TABLE `template_exercises` ADD COLUMN `superset_group` INTEGER")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_notes` (" +
                "`exercise_id` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, " +
                "`updated_ms` INTEGER NOT NULL, " +
                "PRIMARY KEY(`exercise_id`))"
        )
    }
}

/** Programs, the program day of a session, and "+kg when all reps are done" on template exercises. */
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `programs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, " +
                "`created_ms` INTEGER NOT NULL, " +
                "`built_in_key` TEXT, " +
                "`weeks` INTEGER NOT NULL, " +
                "`days_per_week` INTEGER NOT NULL)"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `program_days` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`program_id` INTEGER NOT NULL, " +
                "`week` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, " +
                "`template_id` INTEGER NOT NULL, " +
                "FOREIGN KEY(`program_id`) REFERENCES `programs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`template_id`) REFERENCES `templates`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_program_days_program_id` ON `program_days` (`program_id`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_program_days_template_id` ON `program_days` (`template_id`)")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `program_runs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`program_id` INTEGER NOT NULL, " +
                "`started_ms` INTEGER NOT NULL, " +
                "`finished_ms` INTEGER, " +
                "`current_week` INTEGER NOT NULL, " +
                "`current_day` INTEGER NOT NULL, " +
                "FOREIGN KEY(`program_id`) REFERENCES `programs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_program_runs_program_id` ON `program_runs` (`program_id`)")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `program_run_loads` (" +
                "`run_id` INTEGER NOT NULL, " +
                "`exercise_id` INTEGER NOT NULL, " +
                "`added_kg` REAL NOT NULL, " +
                "PRIMARY KEY(`run_id`, `exercise_id`), " +
                "FOREIGN KEY(`run_id`) REFERENCES `program_runs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        database.execSQL("ALTER TABLE `sessions` ADD COLUMN `program_day_id` INTEGER")
        database.execSQL("ALTER TABLE `template_exercises` ADD COLUMN `progression_kg` REAL")
    }
}

/** Filmed videos that aren't analysed yet. Only a new table: nothing that exists is touched. */
val MIGRATION_25_26 = object : Migration(25, 26) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_clips` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`set_log_id` INTEGER, " +
                "`exercise_id` INTEGER NOT NULL, " +
                "`set_ms` INTEGER NOT NULL, " +
                "`file_name` TEXT NOT NULL, " +
                "`filmed_ms` INTEGER NOT NULL, " +
                "`trim_start_ms` INTEGER NOT NULL, " +
                "`trim_end_ms` INTEGER NOT NULL, " +
                "`ask_ms` INTEGER NOT NULL, " +
                "FOREIGN KEY(`set_log_id`) REFERENCES `set_logs`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_clips_set_log_id` ON `pending_clips` (`set_log_id`)")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_clips_file_name` ON `pending_clips` (`file_name`)")
    }
}

/** How wide somebody stands in a squat or deadlift, per style. Only one empty column. */
val MIGRATION_26_27 = object : Migration(26, 27) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `lift_styles` ADD COLUMN `stance_width_cm` REAL")
    }
}

@Database(
    entities = [
        ExerciseEntity::class,
        ExerciseNoteEntity::class,
        SessionEntity::class,
        ExerciseLogEntity::class,
        SetLogEntity::class,
        TemplateEntity::class,
        TemplateExerciseEntity::class,
        TemplateSetEntity::class,
        ProgramEntity::class,
        ProgramDayEntity::class,
        ProgramRunEntity::class,
        ProgramRunLoadEntity::class,
        BodyWeightEntity::class,
        BarPathMetricsEntity::class,
        CoachSummaryEntity::class,
        VideoAnalysisEntity::class,
        BodyProfileEntity::class,
        ExerciseRomEntity::class,
        com.zudon.app.data.local.entity.LiftStyleEntity::class,
        com.zudon.app.data.local.entity.PendingClipEntity::class
    ],
    version = 27,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun sessionDao(): SessionDao
    abstract fun exerciseLogDao(): ExerciseLogDao
    abstract fun setLogDao(): SetLogDao
    abstract fun templateDao(): TemplateDao
    abstract fun programDao(): ProgramDao
    abstract fun bodyWeightDao(): BodyWeightDao
    abstract fun barPathMetricsDao(): BarPathMetricsDao
    abstract fun coachSummaryDao(): CoachSummaryDao
    abstract fun videoAnalysisDao(): VideoAnalysisDao
    abstract fun bodyProfileDao(): BodyProfileDao
    abstract fun exerciseRomDao(): ExerciseRomDao
    abstract fun liftStyleDao(): com.zudon.app.data.local.dao.LiftStyleDao
    abstract fun pendingClipDao(): com.zudon.app.data.local.dao.PendingClipDao
}
