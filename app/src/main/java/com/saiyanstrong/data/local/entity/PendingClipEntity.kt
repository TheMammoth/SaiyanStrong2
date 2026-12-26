package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A filmed video that isn't analysed yet (DB v26). When its set goes, the row stays without a set: only
 * [com.saiyanstrong.domain.repository.PendingClipRepository.delete] deletes a clip. Not in the backup.
 */
@Entity(
    tableName = "pending_clips",
    foreignKeys = [
        ForeignKey(
            entity = SetLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["set_log_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["set_log_id"], unique = true), Index(value = ["file_name"], unique = true)]
)
data class PendingClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "set_log_id") val setLogId: Long?,
    @ColumnInfo(name = "exercise_id") val exerciseId: Int,
    @ColumnInfo(name = "set_ms") val setMs: Long,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "filmed_ms") val filmedMs: Long,
    @ColumnInfo(name = "trim_start_ms") val trimStartMs: Long,
    @ColumnInfo(name = "trim_end_ms") val trimEndMs: Long,
    @ColumnInfo(name = "ask_ms") val askMs: Long
)
