package com.zudon.app.domain.usecase

import com.zudon.app.domain.repository.AuthRepository
import javax.inject.Inject

class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend fun execute() = authRepository.signOut()
}
