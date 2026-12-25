package com.saiyanstrong.domain.repository

/** Several changes of the database as one: all of them happen, or none. */
interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}
