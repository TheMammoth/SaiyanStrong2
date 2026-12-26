package com.zudon.app.data.repository

import androidx.room.withTransaction
import com.zudon.app.data.local.AppDatabase
import com.zudon.app.domain.repository.TransactionRunner
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomTransactionRunner @Inject constructor(private val appDatabase: AppDatabase) : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = appDatabase.withTransaction { block() }
}
