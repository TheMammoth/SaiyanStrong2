package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/** A range of motion the user measured by hand (DB v17). One row per exercise and
 * style (v21; style 0 = the lift's normal ROM); measuring again replaces it.
 * Video ROMs are not stored here, they come from the saved analyses. */
@Entity(tableName = "exercise_roms", primaryKeys = ["exercise_id", "style_id"])
data class ExerciseRomEntity(
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    @ColumnInfo(name = "style_id") val styleId: Long,
    @ColumnInfo(name = "rom_cm") val romCm: Double,
    /** [com.saiyanstrong.domain.model.RomSource] name; always TAPE for now. */
    @ColumnInfo(name = "source") val source: String,
    @ColumnInfo(name = "measured_at_ms") val measuredAtMs: Long
)
