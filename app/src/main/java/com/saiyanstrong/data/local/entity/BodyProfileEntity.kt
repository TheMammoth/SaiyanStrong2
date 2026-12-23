package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One set of body measurements (cm). A new row each time the user measures again; the newest is used. */
@Entity(tableName = "body_profiles")
data class BodyProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "measured_at_ms") val measuredAtMs: Long,
    @ColumnInfo(name = "height_cm") val heightCm: Double,
    @ColumnInfo(name = "knuckle_height_cm") val knuckleHeightCm: Double? = null,
    @ColumnInfo(name = "shoulder_height_cm") val shoulderHeightCm: Double? = null,
    @ColumnInfo(name = "upper_arm_cm") val upperArmCm: Double? = null,
    @ColumnInfo(name = "forearm_cm") val forearmCm: Double? = null,
    @ColumnInfo(name = "foot_lever_cm") val footLeverCm: Double? = null
)
