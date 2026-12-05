package com.hamon.kmp_pocketbase.authui.internal.launcher

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakeLauncher : BaseAuthUiLauncher() {
    val shownUrls = mutableListOf<String>()
    var hideCount = 0
    lateinit var lastSession: LaunchSession

    override suspend fun show(
        url: String,
        session: LaunchSession,
    ) {
        shownUrls += url
        lastSession = session
    }

    override fun hide() {
        hideCount++
    }
}

class LaunchSessionTest {
    @Test
    fun userDismissalCompletesAwait() =
        runTest {
            val session = LaunchSession()
            val waiting = async { session.awaitUserDismissal() }
            session.onUserDismissed()
            waiting.await()
            assertTrue(session.isClosed)
        }

    @Test
    fun dismissalAfterAppCloseIsIgnored() =
        runTest {
            val session = LaunchSession()
            assertTrue(session.markClosedByApp())
            session.onUserDismissed()
            val waiting = async { session.awaitUserDismissal() }
            yield()
            assertFalse(waiting.isCompleted)
            waiting.cancel()
        }

    @Test
    fun appCloseIsReportedOnlyOnce() {
        val session = LaunchSession()
        assertTrue(session.markClosedByApp())
        assertFalse(session.markClosedByApp())
    }

    @Test
    fun appCloseAfterUserDismissalIsIgnored() {
        val session = LaunchSession()
        session.onUserDismissed()
        assertFalse(session.markClosedByApp())
    }

    @Test
    fun launcherHidesOnlyOnFirstClose() =
        runTest {
            val launcher = FakeLauncher()
            launcher.open("https://a")
            launcher.close()
            launcher.close()
            assertEquals(1, launcher.hideCount)
        }

    @Test
    fun launcherDoesNotHideWhenUserAlreadyDismissed() =
        runTest {
            val launcher = FakeLauncher()
            launcher.open("https://a")
            launcher.lastSession.onUserDismissed()
            launcher.awaitDismissed()
            launcher.close()
            assertEquals(0, launcher.hideCount)
        }

    @Test
    fun reopeningStartsFreshSession() =
        runTest {
            val launcher = FakeLauncher()
            launcher.open("https://a")
            launcher.close()
            launcher.open("https://b")
            launcher.close()
            assertEquals(listOf("https://a", "https://b"), launcher.shownUrls)
            assertEquals(2, launcher.hideCount)
        }
}
