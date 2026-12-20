package com.saiyanstrong.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A Coach summary already fetched for one rep. Keyed by a SHA-256 of the exact request sent to the
 * vbt-summary Edge Function (rep metrics + lift + load + RPE), so the same rep is never sent twice
 * — whether or not the analysis was saved to a set.
 */
@Entity(tableName = "coach_summaries")
data class CoachSummaryEntity(
    @PrimaryKey @ColumnInfo(name = "request_hash") val requestHash: String,
    val summary: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)
