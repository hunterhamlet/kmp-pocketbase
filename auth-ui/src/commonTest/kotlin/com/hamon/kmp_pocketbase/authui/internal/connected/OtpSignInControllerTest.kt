package com.hamon.kmp_pocketbase.authui.internal.connected

import com.hamon.kmp_pocketbase.authui.api.OtpLength
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class OtpSignInControllerTest {
    private val auth = FakeOtpAuth()
    private var success: AuthResponse<TestUser>? = null
    private val errors = mutableListOf<PocketBaseException>()

    private fun TestScope.controller(length: OtpLength = OtpLength.Six) =
        OtpSignInController(
            auth = { auth },
            serializer = TestUser.serializer(),
            scope = backgroundScope,
            length = length,
            onSuccess = { success = it },
            onError = { errors += it },
            resendCooldown = 30.seconds,
        )

    private fun TestScope.codeStep(): OtpSignInController<TestUser> =
        controller().apply {
            onEmailChange("a@b.com")
            sendCode()
            runCurrent()
        }

    @Test
    fun invalidEmailDoesNotRequestCode() =
        runTest {
            val controller = controller()
            controller.onEmailChange("not-an-email")
            controller.sendCode()
            runCurrent()
            assertTrue(controller.isEmailInvalid)
            assertTrue(auth.requestedEmails.isEmpty())
        }

    @Test
    fun sendCodeMovesToCodeStepAndStartsCooldown() =
        runTest {
            val controller = codeStep()
            assertEquals(listOf("a@b.com"), auth.requestedEmails)
            assertEquals(OtpSignInStep.EnterCode("a@b.com", "otp1"), controller.step)
            assertEquals(30, controller.resendSecondsLeft)
            assertFalse(controller.isLoading)
        }

    @Test
    fun emailIsTrimmed() =
        runTest {
            val controller = controller()
            controller.onEmailChange("  a@b.com ")
            assertEquals("a@b.com", controller.email)
        }

    @Test
    fun requestFailureShowsApiMessageAndStaysOnEmail() =
        runTest {
            auth.requestResult = { apiError(429, "Too many requests.") }
            val controller = codeStep()
            assertIs<OtpSignInStep.EnterEmail>(controller.step)
            assertEquals("Too many requests.", controller.errorMessage)
            assertEquals(429, errors.single().status)
        }

    @Test
    fun completeCodeVerifiesAndCallsOnSuccess() =
        runTest {
            val controller = codeStep()
            controller.onCodeChange("123456")
            controller.verify("123456")
            runCurrent()
            assertEquals(listOf("otp1" to "123456"), auth.verifiedCodes)
            assertEquals("token", success?.token)
            assertTrue(errors.isEmpty())
        }

    @Test
    fun incompleteCodeIsNotVerified() =
        runTest {
            val controller = codeStep()
            controller.verify("123")
            runCurrent()
            assertTrue(auth.verifiedCodes.isEmpty())
        }

    @Test
    fun wrongCodeClearsInputAndShowsError() =
        runTest {
            auth.verifyResult = { apiError(400, "Invalid or expired OTP") }
            val controller = codeStep()
            controller.onCodeChange("000000")
            controller.verify("000000")
            runCurrent()
            assertEquals("", controller.code)
            assertTrue(controller.isCodeError)
            assertEquals("Invalid or expired OTP", controller.errorMessage)
            assertNull(success)
        }

    @Test
    fun typingAfterErrorClearsIt() =
        runTest {
            auth.verifyResult = { apiError(400, "Invalid or expired OTP") }
            val controller = codeStep()
            controller.verify("000000")
            runCurrent()
            controller.onCodeChange("1")
            assertFalse(controller.isCodeError)
            assertNull(controller.errorMessage)
        }

    @Test
    fun resendIsBlockedDuringCooldownAndAllowedAfter() =
        runTest {
            val controller = codeStep()
            controller.resend()
            runCurrent()
            assertEquals(1, auth.requestedEmails.size)
            advanceTimeBy(31.seconds)
            assertEquals(0, controller.resendSecondsLeft)
            controller.resend()
            runCurrent()
            assertEquals(2, auth.requestedEmails.size)
            assertEquals(OtpSignInStep.EnterCode("a@b.com", "otp2"), controller.step)
        }

    @Test
    fun cooldownCountsDownEverySecond() =
        runTest {
            val controller = codeStep()
            advanceTimeBy(10.seconds)
            runCurrent()
            assertEquals(20, controller.resendSecondsLeft)
        }

    @Test
    fun changeEmailReturnsToEmailStepAndResetsCooldown() =
        runTest {
            val controller = codeStep()
            controller.onCodeChange("12")
            controller.changeEmail()
            assertIs<OtpSignInStep.EnterEmail>(controller.step)
            assertEquals("", controller.code)
            assertEquals(0, controller.resendSecondsLeft)
            assertEquals("a@b.com", controller.email)
        }

    @Test
    fun toggleMaskedFlipsVisibility() =
        runTest {
            val controller = controller()
            assertFalse(controller.masked)
            controller.toggleMasked()
            assertTrue(controller.masked)
            controller.toggleMasked()
            assertFalse(controller.masked)
        }

    @Test
    fun emailValidation() {
        assertTrue(isValidEmail("a@b.com"))
        assertTrue(isValidEmail("first.last@sub.domain.io"))
        assertFalse(isValidEmail("a@b"))
        assertFalse(isValidEmail("@b.com"))
        assertFalse(isValidEmail("a@.com"))
        assertFalse(isValidEmail("a b@c.com"))
        assertFalse(isValidEmail("a@b.com."))
        assertFalse(isValidEmail(""))
    }
}
