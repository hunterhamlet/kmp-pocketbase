package com.hamon.kmp_pocketbase.authui.internal.connected

import com.hamon.kmp_pocketbase.api.auth.OAuth2AuthResponse
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class OAuth2SignInControllerTest {
    private val auth = FakeOAuth2Auth()
    private val launcher = FakeAuthUiLauncher()
    private var success: OAuth2AuthResponse<TestUser>? = null
    private var error: PocketBaseException? = null

    private fun TestScope.controller() =
        OAuth2SignInController({ auth }, OAuth2Provider.GOOGLE, TestUser.serializer(), this)

    private fun OAuth2SignInController<TestUser>.start() =
        signIn(launcher, listOf("email"), 5.minutes, { success = it }, { error = it })

    @Test
    fun signInPreparesLauncherAndShowsLoading() =
        runTest {
            val controller = controller()
            controller.start()
            runCurrent()
            assertEquals(1, launcher.prepareCount)
            assertTrue(controller.isLoading)
            assertEquals(OAuth2Provider.GOOGLE, auth.lastProvider)
            assertEquals(listOf("email"), auth.lastScopes)
            auth.gate.complete(oauth2Success())
        }

    @Test
    fun successCallsOnSuccessAndStopsLoading() =
        runTest {
            val controller = controller()
            controller.start()
            auth.gate.complete(oauth2Success())
            runCurrent()
            assertFalse(controller.isLoading)
            assertEquals("token", success?.token)
            assertTrue(success?.meta?.isNew == true)
            assertNull(error)
        }

    @Test
    fun failureCallsOnErrorWithApiMessage() =
        runTest {
            val controller = controller()
            controller.start()
            auth.gate.complete(apiError(400, "Failed to authenticate."))
            runCurrent()
            assertFalse(controller.isLoading)
            assertEquals("Failed to authenticate.", error?.message)
            assertNull(success)
        }

    @Test
    fun cancellationIsReportedAsCancelledError() =
        runTest {
            val controller = controller()
            controller.start()
            auth.gate.complete(apiError(0, "OAuth2 cancelled by user", isCancelled = true))
            runCurrent()
            assertTrue(error?.isCancelled == true)
        }

    @Test
    fun secondClickWhileLoadingIsIgnored() =
        runTest {
            val controller = controller()
            controller.start()
            runCurrent()
            controller.start()
            runCurrent()
            assertEquals(1, auth.calls)
            assertEquals(1, launcher.prepareCount)
            auth.gate.complete(oauth2Success())
        }
}
