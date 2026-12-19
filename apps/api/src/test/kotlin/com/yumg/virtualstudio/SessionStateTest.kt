package com.yumg.virtualstudio

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionStateTest {
    @Test fun `session state machine rejects skipping settlement`() {
        assertTrue(SessionState.QUEUED.canTransitionTo(SessionState.CONNECTING))
        assertFalse(SessionState.QUEUED.canTransitionTo(SessionState.GENERATING))
        assertTrue(SessionState.STOPPING.canTransitionTo(SessionState.SETTLING))
    }
}
