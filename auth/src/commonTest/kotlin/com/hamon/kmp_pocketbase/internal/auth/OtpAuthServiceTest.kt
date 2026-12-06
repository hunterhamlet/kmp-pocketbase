package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.authWithOtp
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOtp
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

@Serializable
private data class OtpTestUser(
    val email: String? = null,
)

class OtpAuthServiceTest {
    private val context = FakeModuleContext()
    private val service = OtpAuthService(context)
    private val authResponseJson =
        """{"token":"otp-token","record":{"id":"u1","collectionId":"_pb_users_auth_","collectionName":"users","email":"a@b.com"}}"""

    @Test
    fun requestOtpPostsEmailAndReturnsOtpId() =
        runTest {
            context.http.respond("/request-otp", """{"otpId":"otp123"}""")
            val result = service.requestOtp("a@b.com")
            val post = context.http.posts.single()
            assertEquals("${context.collectionUrl}/request-otp", post.url)
            assertEquals("a@b.com", post.payload["email"]?.jsonPrimitive?.content)
            assertEquals("otp123", result.otpId)
        }

    @Test
    fun tryRequestOtpReturnsSuccess() =
        runTest {
            context.http.respond("/request-otp", """{"otpId":"otp123"}""")
            assertEquals("otp123", service.tryRequestOtp("a@b.com").getOrNull()?.otpId)
        }

    @Test
    fun tryRequestOtpReturnsFailureWithApiError() =
        runTest {
            val message = "The collection is not configured to allow OTP authentication."
            context.http.fail("/request-otp", 403, message)
            val exception = assertIs<PocketBaseException>(service.tryRequestOtp("a@b.com").exceptionOrNull())
            assertEquals(403, exception.status)
            assertEquals(message, exception.message)
        }

    @Test
    fun requestOtpFailsWithStatusZeroWhenOtpIdMissing() =
        runTest {
            context.http.respond("/request-otp", "{}")
            val exception = assertFailsWith<PocketBaseException> { service.requestOtp("a@b.com") }
            assertEquals(0, exception.status)
        }

    @Test
    fun authWithOtpPostsOtpIdAndPasswordAndSavesSession() =
        runTest {
            context.http.respond("/auth-with-otp", authResponseJson)
            val result = service.authWithOtp<OtpTestUser>("otp123", "654321")
            val post = context.http.posts.single()
            assertEquals("${context.collectionUrl}/auth-with-otp", post.url)
            assertEquals("otp123", post.payload["otpId"]?.jsonPrimitive?.content)
            assertEquals("654321", post.payload["password"]?.jsonPrimitive?.content)
            assertEquals("otp-token", result.token)
            assertEquals("a@b.com", result.record.fields.email)
            assertEquals("otp-token", context.savedToken)
            assertEquals("u1", context.savedRecord?.id)
        }

    @Test
    fun authWithOtpRedactsPasswordInLoggedPayload() =
        runTest {
            context.http.respond("/auth-with-otp", authResponseJson)
            service.authWithOtp<OtpTestUser>("otp123", "654321")
            val logged =
                context.http.posts
                    .single()
                    .loggedPayload
            assertEquals("otp123", logged["otpId"]?.jsonPrimitive?.content)
            assertEquals("***", logged["password"]?.jsonPrimitive?.content)
        }

    @Test
    fun tryAuthWithOtpReturnsFailureAndDoesNotSaveSession() =
        runTest {
            context.http.fail("/auth-with-otp", 400, "Invalid or expired OTP")
            val result = service.tryAuthWithOtp<OtpTestUser>("bad", "000000")
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertEquals(400, exception.status)
            assertNull(context.savedToken)
        }

    @Test
    fun tryAuthWithOtpReturnsSuccess() =
        runTest {
            context.http.respond("/auth-with-otp", authResponseJson)
            assertIs<PocketBaseResult.Success<*>>(service.tryAuthWithOtp<OtpTestUser>("otp123", "654321"))
        }

    @Test
    fun authWithOtpFailsWhenRecordMissing() =
        runTest {
            context.http.respond("/auth-with-otp", """{"token":"t"}""")
            val exception =
                assertFailsWith<PocketBaseException> { service.authWithOtp<OtpTestUser>("otp123", "654321") }
            assertEquals(0, exception.status)
        }
}
