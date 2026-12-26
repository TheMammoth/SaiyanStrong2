package com.saiyanstrong.util

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.util.OwnMessageException
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject

data class GoogleSignInTokens(val idToken: String, val rawNonce: String)

/** Google doesn't tell "no internet" apart in a safe way, so the text names it. */
const val SIGN_IN_FAILED_TEXT = "Sign-in failed. Check your internet and try again."

class GoogleSignInHelper @Inject constructor() {

    /** A failure has only our own text, never one of Google. */
    suspend fun signIn(context: Context): Result<GoogleSignInTokens> = runCatching { tokens(context) }.recoverCatching { error ->
        throw OwnMessageException(
            when (error) {
                is OwnMessageException -> error.text
                is GetCredentialCancellationException -> "Sign-in cancelled."
                is NoCredentialException -> "Google found no account to sign in with."
                else -> SIGN_IN_FAILED_TEXT
            }
        )
    }

    private suspend fun tokens(context: Context): GoogleSignInTokens {
        // A build without local.properties has no client id.
        if (BuildConfig.SUPABASE_GOOGLE_WEB_CLIENT_ID.isBlank()) throw OwnMessageException("Sign-in isn't available in this version.")
        val rawNonce = UUID.randomUUID().toString()
        val hashedNonce = sha256(rawNonce)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.SUPABASE_GOOGLE_WEB_CLIENT_ID)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credential = CredentialManager.create(context)
            .getCredential(context, request)
            .credential

        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type returned by Credential Manager"
        }
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)

        return GoogleSignInTokens(idToken = googleIdTokenCredential.idToken, rawNonce = rawNonce)
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
