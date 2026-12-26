package com.zudon.app.domain.repository

import com.zudon.app.domain.model.WeakPointRules

interface WeakPointRulesRepository {
    /** Null when the rules file can't be read. */
    suspend fun getRules(): WeakPointRules?
}
