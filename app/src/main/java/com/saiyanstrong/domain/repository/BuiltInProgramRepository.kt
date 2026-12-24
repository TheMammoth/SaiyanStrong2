package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.BuiltInProgram

interface BuiltInProgramRepository {
    /** The library, without exercises the app doesn't have. Empty when it can't be read. */
    suspend fun getPrograms(): List<BuiltInProgram>
}
