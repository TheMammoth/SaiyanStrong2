package com.zudon.app.data.remote

import com.zudon.app.domain.util.CloudException
import com.zudon.app.domain.util.NoInternetException
import com.zudon.app.domain.util.OwnMessageException
import com.zudon.app.domain.util.isNoInternet
import io.github.jan.supabase.exceptions.HttpRequestException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Every call to Supabase goes through this. supabase-kt puts the request headers, with the sign-in token, into its
 * messages, so the real error stops here: it never reaches a screen, a log or the crash report.
 */
internal suspend fun <T> cloudCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: Throwable) {
    currentCoroutineContext().ensureActive()
    Result.failure(e.withoutSecrets())
}

/** A new error without the old one as its cause: a printed cause would show the message again. */
internal fun Throwable.withoutSecrets(): Exception = when {
    this is OwnMessageException -> OwnMessageException(text)
    this is HttpRequestException || isNoInternet() -> NoInternetException()
    else -> CloudException()
}
