package com.saiyanstrong.data.repository

import com.saiyanstrong.data.remote.cloudCall
import com.saiyanstrong.domain.model.AccountDeletion
import com.saiyanstrong.domain.model.AuthUser
import com.saiyanstrong.domain.repository.AuthRepository
import com.saiyanstrong.domain.util.OwnMessageException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.timeout
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : AuthRepository {

    override val authState: Flow<AuthUser?> =
        supabaseClient.auth.sessionStatus.map { status ->
            (status as? SessionStatus.Authenticated)?.session?.user?.toAuthUser()
        }

    override suspend fun signInWithGoogle(idToken: String, rawNonce: String): Result<AuthUser> =
        cloudCall {
            supabaseClient.auth.signInWith(IDToken) {
                this.idToken = idToken
                provider = Google
                nonce = rawNonce
            }
            supabaseClient.auth.currentUserOrNull()?.toAuthUser()
                ?: throw OwnMessageException("Sign-in didn't finish. Try again.")
        }

    override suspend fun signOut() {
        // Without internet too: this phone forgets the session, whatever the server says.
        cloudCall { supabaseClient.auth.signOut() }.onFailure { supabaseClient.auth.clearSession() }
    }

    override suspend fun deleteAccount(): AccountDeletion = try {
        val response = supabaseClient.functions.invoke(DELETE_FUNCTION) {
            method = HttpMethod.Post
            timeout { requestTimeoutMillis = DELETE_TIMEOUT_MS }
        }
        AccountDeletion.ofStatus(response.status.value)
    } catch (e: RestException) {
        // Never log or show its message: the sign-in token is in it.
        AccountDeletion.ofStatus(e.statusCode)
    } catch (e: Exception) {
        AccountDeletion.FAILED
    }

    override suspend fun forgetSession() = supabaseClient.auth.clearSession()

    override fun currentUserId(): String? = supabaseClient.auth.currentUserOrNull()?.id

    private fun UserInfo.toAuthUser(): AuthUser {
        val metadata: JsonObject? = userMetadata
        return AuthUser(
            id = id,
            email = email,
            displayName = metadata.stringOrNull("full_name") ?: metadata.stringOrNull("name"),
            photoUrl = metadata.stringOrNull("avatar_url") ?: metadata.stringOrNull("picture")
        )
    }

    private fun JsonObject?.stringOrNull(key: String): String? =
        this?.get(key)?.jsonPrimitive?.contentOrNull

    private companion object {
        const val DELETE_FUNCTION = "delete-account"

        /** The files go first, so it can take longer than a normal request. */
        const val DELETE_TIMEOUT_MS = 60_000L
    }
}
