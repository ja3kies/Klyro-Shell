package com.oryn.terminal

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.oryn.terminal.session.OrynTerminalSessionClient
import com.oryn.terminal.ui.OrynTerminalViewClient
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

class SessionLossNoticeUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model get() = KlyroSessionRuntime.sessions

    /** A retained transcript, with no shell or native file descriptor. */
    private fun attachFinishedTab(): Pair<Long, TerminalSession> {
        check(!model.hasOpenSessions()) { "Session loss fixture requires an empty test process" }
        val context = ui.activity.applicationContext
        val id = model.reserveTabId()
        val client = OrynTerminalSessionClient(context, model.listenerFor(id))
        val session = TerminalSession("/system/bin/sh", "/", arrayOf("sh"), emptyArray(), 100, client)
        TerminalSession::class.java.getDeclaredField("mEmulator").apply {
            isAccessible = true
            set(session, TerminalEmulator(session, 80, 24, 100, client))
        }
        model.attachSession(session, client, OrynTerminalViewClient(context), id)
        model.listenerFor(id).onSessionFinished(session, 0)
        return id to session
    }

    @Test fun lossNoticeSurvivesRecreationAndStaysDismissedAfterAcknowledgement() {
        val (id, _) = ui.runOnIdle { attachFinishedTab() }
        try {
            // Preserve the real saved Activity bundle but drop this test's process-owned
            // tab after saving it, before the next Activity reads the session inventory.
            ui.activityRule.scenario.onActivity { activity ->
                activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                    override fun onDestroy(owner: LifecycleOwner) { model.closeTab(id) }
                })
            }
            ui.activityRule.scenario.recreate()
            fun notice() = ui.onNodeWithText(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE)
            notice().assertIsDisplayed()
            ui.activityRule.scenario.recreate()
            notice().assertIsDisplayed()
            ui.onNodeWithText("Got it").performClick()
            notice().assertDoesNotExist()
            ui.activityRule.scenario.recreate()
            notice().assertDoesNotExist()
            ui.runOnIdle { assertFalse(model.hasOpenSessions()) }
        } finally {
            ui.runOnIdle { model.closeTab(id) }
        }
    }

    @Test fun ordinaryRecreationPreservesTheSameTabWithoutALossNotice() {
        val (id, session) = ui.runOnIdle { attachFinishedTab() }
        try {
            ui.activityRule.scenario.recreate()
            ui.onNodeWithText(KlyroSessionRecovery.PROCESS_DEATH_MESSAGE).assertDoesNotExist()
            ui.runOnIdle { assertSame(session, model.activeSession) }
        } finally {
            ui.runOnIdle { model.closeTab(id) }
        }
    }
}
