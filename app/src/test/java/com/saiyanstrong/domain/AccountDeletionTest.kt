package com.saiyanstrong.domain

import com.saiyanstrong.domain.model.AccountDeletion
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountDeletionTest {
    @Test
    fun `deleted now or before is done`() {
        assertEquals(AccountDeletion.DELETED, AccountDeletion.ofStatus(200))
        assertEquals(AccountDeletion.DELETED, AccountDeletion.ofStatus(410))
    }

    @Test
    fun `a running subscription is told apart`() =
        assertEquals(AccountDeletion.SUBSCRIPTION_RUNNING, AccountDeletion.ofStatus(409))

    @Test
    fun `everything else never signs out, also a function that isn't there`() =
        listOf(401, 403, 404, 429, 500, 503).forEach { assertEquals("$it", AccountDeletion.FAILED, AccountDeletion.ofStatus(it)) }
}
