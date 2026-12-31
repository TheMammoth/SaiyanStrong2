package com.zudon.app.domain.usecase

import com.zudon.app.domain.util.userText
import org.junit.Assert.assertEquals
import org.junit.Test

/** What Settings says when GitHub doesn't answer with a release. */
class CheckForUpdateTest {

    private fun textOf(code: Int, remaining: String? = null, retryAfter: String? = null) =
        updateCheckError(code, remaining, retryAfter).userText(USUAL)

    @Test
    fun `the limit of GitHub is reached`() {
        val tooMany = "Too many checks from this network. Try again in about an hour."
        assertEquals(tooMany, textOf(403, remaining = "0"))
        assertEquals(tooMany, textOf(429, remaining = "0"))
        assertEquals(tooMany, textOf(429, retryAfter = "60"))
        assertEquals(tooMany, textOf(403, remaining = "12", retryAfter = "60"))
    }

    @Test
    fun `other errors keep the usual text`() {
        assertEquals(USUAL, textOf(403, remaining = "12"))
        assertEquals(USUAL, textOf(403))
        assertEquals(USUAL, textOf(404, remaining = "0"))
        assertEquals(USUAL, textOf(500, retryAfter = "60"))
    }

    private companion object {
        const val USUAL = "Couldn't check for updates. Try again later."
    }
}
