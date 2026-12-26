package com.saiyanstrong.data.remote

import com.saiyanstrong.domain.util.NO_INTERNET_TEXT
import com.saiyanstrong.domain.util.OwnMessageException
import com.saiyanstrong.domain.util.userText
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.request.HttpRequestBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TOKEN = "eyJhbGciOi.secret"
private const val FAILED = "Backup failed. Try again."

class CloudCallTest {
    private fun errorOf(thrown: Throwable): Throwable = runBlocking { cloudCall<Unit> { throw thrown }.exceptionOrNull()!! }

    private val errorsWithToken = listOf(
        IllegalStateException("Headers: [Authorization=[Bearer $TOKEN]]"),
        RuntimeException("outside", IllegalStateException("Bearer $TOKEN")),
        HttpRequestException("Bearer $TOKEN", HttpRequestBuilder()),
        UnknownHostException("Bearer $TOKEN")
    )

    @Test
    fun `the token is in no text, no message and no stack trace`() = errorsWithToken.forEach { thrown ->
        val error = errorOf(thrown)
        assertFalse(TOKEN in error.userText(FAILED))
        assertFalse(TOKEN in error.stackTraceToString())
        assertNull(error.cause)
    }

    @Test
    fun `an error that didn't come through cloudCall isn't shown either`() =
        assertEquals(FAILED, IllegalStateException("Bearer $TOKEN").userText(FAILED))

    @Test
    fun `no internet is told apart from other errors`() {
        listOf(HttpRequestException("", HttpRequestBuilder()), UnknownHostException(), SocketTimeoutException(), RuntimeException(UnknownHostException()))
            .forEach { assertEquals(NO_INTERNET_TEXT, errorOf(it).userText(FAILED)) }
        listOf(IllegalStateException("401"), IOException("No space left on device"))
            .forEach { assertEquals(FAILED, errorOf(it).userText(FAILED)) }
    }

    @Test
    fun `our own message stays`() =
        assertEquals("Update the app first.", errorOf(OwnMessageException("Update the app first.")).userText(FAILED))

    @Test
    fun `a call that works gives its value`() = assertEquals(5, runBlocking { cloudCall { 5 } }.getOrThrow())
}
