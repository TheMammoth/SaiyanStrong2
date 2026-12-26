package com.zudon.app.domain.repository

import com.zudon.app.domain.model.CoachSummaryRequest

interface CoachSummaryRepository {
    /** The cached summary for this exact rep request, or a fresh one from the vbt-summary function
     * (then cached). Failure covers network errors, the daily limit and non-Coach callers. */
    suspend fun getSummary(request: CoachSummaryRequest): Result<String>
}
