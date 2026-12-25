package com.saiyanstrong.domain.model

/**
 * The rest between two sets. [endsMs] = the time of day it ends. [setMs] = the set it comes after ([SetLog.timestampMs]).
 * [totalSec] = how long all of it is.
 */
data class RunningRest(val exerciseId: Int, val endsMs: Long, val setMs: Long?, val totalSec: Int = 0)

/** [canUndo] = its end is still ahead. */
data class SkippedRest(val rest: RunningRest, val canUndo: Boolean)
