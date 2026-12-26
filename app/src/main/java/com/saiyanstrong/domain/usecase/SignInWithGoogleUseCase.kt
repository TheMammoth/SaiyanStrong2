package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.AuthUser
import com.saiyanstrong.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    private val _signedIn = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Once per sign-in, wherever it was; not when the app starts with somebody signed in. */
    val signedIn: SharedFlow<Unit> = _signedIn.asSharedFlow()

    suspend fun execute(idToken: String, rawNonce: String): Result<AuthUser> =
        authRepository.signInWithGoogle(idToken = idToken, rawNonce = rawNonce).onSuccess { _signedIn.tryEmit(Unit) }
}
