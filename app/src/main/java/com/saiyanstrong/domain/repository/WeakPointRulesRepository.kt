package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.WeakPointRules

interface WeakPointRulesRepository {
    /** Null when the rules file can't be read. */
    suspend fun getRules(): WeakPointRules?
}
