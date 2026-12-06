package com.hamon.kmp_pocketbase.authui.internal.launcher

import kotlinx.coroutines.CompletableDeferred

internal class LaunchSession {
    private val userDismissed = CompletableDeferred<Unit>()
    private val closedByApp = CompletableDeferred<Unit>()

    val isClosed: Boolean get() = userDismissed.isCompleted || closedByApp.isCompleted

    fun onUserDismissed() {
        if (!closedByApp.isCompleted) userDismissed.complete(Unit)
    }

    fun markClosedByApp(): Boolean = !userDismissed.isCompleted && closedByApp.complete(Unit)

    suspend fun awaitUserDismissal() {
        userDismissed.await()
    }
}
