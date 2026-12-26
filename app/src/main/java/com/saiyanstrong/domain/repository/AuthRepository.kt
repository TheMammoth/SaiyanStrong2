package com.saiyanstrong.domain.repository

import com.saiyanstrong.domain.model.AccountDeletion
import com.saiyanstrong.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authState: Flow<AuthUser?>

    suspend fun signInWithGoogle(idToken: String, rawNonce: String): Result<AuthUser>
    suspend fun signOut()

    /** Asks the server to delete the account and its cloud data. Changes nothing on the phone. */
    suspend fun deleteAccount(): AccountDeletion

    /** Signs out on this phone only, without the internet: for an account that is gone. */
    suspend fun forgetSession()
    fun currentUserId(): String?
}
