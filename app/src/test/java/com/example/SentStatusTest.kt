package com.example

import com.example.model.SentStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SentStatusTest {
    @Test
    fun `only completed sends count toward sent total`() {
        assertTrue(SentStatus.SENT.countsTowardSentTotal())
        assertFalse(SentStatus.REMINDER.countsTowardSentTotal())
        assertFalse(SentStatus.FAILED.countsTowardSentTotal())
        assertFalse(SentStatus.NEVER.countsTowardSentTotal())
    }
}
