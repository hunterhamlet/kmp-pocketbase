package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.authWithOtp
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOtp
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.AuthStore
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLog
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogLevel
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogger
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.RecordService
import com.hamon.kmp_pocketbase.network.pocketbase.realtime.RealtimeService
import com.hamon.kmp_pocketbase.network.pocketbase.storage.InMemoryTokenStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Serializable
private data class OtpTestUser(
    val email: String? = null,
)

class OtpAuthServiceTest {
    private val baseUrl = "https://test.pocketbase.io"
    private val collectionUrl = "$baseUrl/api/collections/users"

    private val recordJson =
        """{"id":"u1","collectionId":"_pb_users_auth_","collectionName":"users","email":"a@b.com"}"""
    private val authResponseJson = """{"token":"otp-token","record":$recordJson}"""

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun errorJson(
        status: Int,
        message: String,
    ) = """{"status":$status,"message":"$message","data":{}}"""

    private fun recordService(
        engine: MockEngine,
        authStore: AuthStore = AuthStore(InMemoryTokenStorage()),
        logLevel: PocketBaseLogLevel = PocketBaseLogLevel.NONE,
        logger: PocketBaseLogger = PocketBaseLogger.Default,
    ): RecordService {
        val client =
            HttpClient(engine) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                install(SSE)
            }
        return RecordService(
            client = client,
            baseUrl = baseUrl,
            collectionName = "users",
            authStore = authStore,
            log = PocketBaseLog(logLevel, logger),
            realtime = RealtimeService(client, baseUrl, authStore),
        )
    }

    @Test
    fun requestOtpPostsEmailAndReturnsOtpId() =
        runTest {
            var method: HttpMethod? = null
            var url: String? = null
            var email: String? = null
            val engine =
                MockEngine { request ->
                    method = request.method
                    url = request.url.toString()
                    email =
                        Json
                            .parseToJsonElement(request.body.toByteArray().decodeToString())
                            .jsonObject["email"]
                            ?.jsonPrimitive
                            ?.content
                    respond("""{"otpId":"otp123"}""", HttpStatusCode.OK, jsonHeaders())
                }
            val result = recordService(engine).otp.requestOtp("a@b.com")
            assertEquals(HttpMethod.Post, method)
            assertEquals("$collectionUrl/request-otp", url)
            assertEquals("a@b.com", email)
            assertEquals("otp123", result.otpId)
        }

    @Test
    fun tryRequestOtpReturnsSuccess() =
        runTest {
            val engine = MockEngine { respond("""{"otpId":"otp123"}""", HttpStatusCode.OK, jsonHeaders()) }
            val result = recordService(engine).otp.tryRequestOtp("a@b.com")
            assertIs<PocketBaseResult.Success<*>>(result)
            assertEquals("otp123", result.getOrNull()?.otpId)
        }

    @Test
    fun tryRequestOtpReturnsFailureWithStatusWhenOtpDisabled() =
        runTest {
            val message = "The collection is not configured to allow OTP authentication."
            val engine = MockEngine { respond(errorJson(403, message), HttpStatusCode.Forbidden, jsonHeaders()) }
            val result = recordService(engine).otp.tryRequestOtp("a@b.com")
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertEquals(403, exception.status)
            assertEquals(message, exception.message)
        }

    @Test
    fun requestOtpThrowsWhenRateLimited() =
        runTest {
            val engine =
                MockEngine {
                    respond(errorJson(429, "Too many requests."), HttpStatusCode.TooManyRequests, jsonHeaders())
                }
            val exception = assertFailsWith<PocketBaseException> { recordService(engine).otp.requestOtp("a@b.com") }
            assertEquals(429, exception.status)
        }

    @Test
    fun requestOtpUsesStatusDescriptionWhenErrorBodyIsEmpty() =
        runTest {
            val engine = MockEngine { respond("", HttpStatusCode.BadGateway) }
            val exception = assertFailsWith<PocketBaseException> { recordService(engine).otp.requestOtp("a@b.com") }
            assertEquals(502, exception.status)
            assertEquals(HttpStatusCode.BadGateway.description, exception.message)
            assertNull(exception.data)
        }

    @Test
    fun requestOtpFailsWhenOtpIdMissing() =
        runTest {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, jsonHeaders()) }
            val exception = assertFailsWith<PocketBaseException> { recordService(engine).otp.requestOtp("a@b.com") }
            assertEquals(0, exception.status)
            assertIs<IllegalStateException>(exception.cause)
        }

    @Test
    fun authWithOtpPostsOtpIdAndPasswordAndSavesToken() =
        runTest {
            var url: String? = null
            var otpId: String? = null
            var password: String? = null
            val engine =
                MockEngine { request ->
                    url = request.url.toString()
                    val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                    otpId = body["otpId"]?.jsonPrimitive?.content
                    password = body["password"]?.jsonPrimitive?.content
                    respond(authResponseJson, HttpStatusCode.OK, jsonHeaders())
                }
            val authStore = AuthStore(InMemoryTokenStorage())
            val result = recordService(engine, authStore).otp.authWithOtp<OtpTestUser>("otp123", "654321")
            assertEquals("$collectionUrl/auth-with-otp", url)
            assertEquals("otp123", otpId)
            assertEquals("654321", password)
            assertEquals("otp-token", result.token)
            assertEquals("u1", result.record.id)
            assertEquals("a@b.com", result.record.fields.email)
            assertEquals("otp-token", authStore.token)
            assertTrue(authStore.isValid)
        }

    @Test
    fun tryAuthWithOtpReturnsFailureAndKeepsAuthStoreEmptyOnInvalidOtp() =
        runTest {
            val engine =
                MockEngine {
                    respond(errorJson(400, "Invalid or expired OTP"), HttpStatusCode.BadRequest, jsonHeaders())
                }
            val authStore = AuthStore(InMemoryTokenStorage())
            val result = recordService(engine, authStore).otp.tryAuthWithOtp<OtpTestUser>("bad", "000000")
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertEquals(400, exception.status)
            assertEquals("Invalid or expired OTP", exception.message)
            assertNull(authStore.token)
        }

    @Test
    fun tryAuthWithOtpReturnsSuccess() =
        runTest {
            val engine = MockEngine { respond(authResponseJson, HttpStatusCode.OK, jsonHeaders()) }
            val result = recordService(engine).otp.tryAuthWithOtp<OtpTestUser>("otp123", "654321")
            assertIs<PocketBaseResult.Success<*>>(result)
            assertEquals("otp-token", result.getOrNull()?.token)
        }

    @Test
    fun authWithOtpFailsWhenRecordMissing() =
        runTest {
            val engine = MockEngine { respond("""{"token":"t"}""", HttpStatusCode.OK, jsonHeaders()) }
            val exception =
                assertFailsWith<PocketBaseException> {
                    recordService(engine).otp.authWithOtp<OtpTestUser>("otp123", "654321")
                }
            assertEquals(0, exception.status)
        }

    @Test
    fun authWithOtpRedactsPasswordInLogs() =
        runTest {
            val logged = mutableListOf<String>()
            val logger = PocketBaseLogger { message -> logged += message }
            val engine = MockEngine { respond(authResponseJson, HttpStatusCode.OK, jsonHeaders()) }
            recordService(engine, logLevel = PocketBaseLogLevel.HEADERS, logger = logger)
                .otp
                .authWithOtp<OtpTestUser>("otp123", "654321")
            val output = logged.joinToString("\n")
            assertTrue(output.contains("otp123"))
            assertFalse(output.contains("654321"))
        }
}
