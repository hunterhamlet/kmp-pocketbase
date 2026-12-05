package com.hamon.kmp_pocketbase.network.pocketbase

import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.realtime.RealtimeService
import com.hamon.kmp_pocketbase.network.pocketbase.storage.InMemoryTokenStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Serializable
private data class ErrorTestRecord(
    val title: String? = null,
)

class RecordServiceErrorTest {
    private val baseUrl = "https://test.pocketbase.io"

    private val validationErrorJson =
        """{"status":400,"message":"Failed to create record.","data":{"title":{"code":"validation_required","message":"Missing required value."}}}"""

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun MockRequestHandleScope.respondError(
        status: HttpStatusCode,
        message: String,
    ): HttpResponseData =
        respond("""{"status":${status.value},"message":"$message","data":{}}""", status, jsonHeaders())

    private fun service(
        engine: MockEngine,
        authStore: AuthStore = AuthStore(InMemoryTokenStorage()),
        logLevel: PocketBaseLogLevel = PocketBaseLogLevel.NONE,
    ): RecordService {
        val client =
            HttpClient(engine) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                install(SSE)
            }
        return RecordService(
            client = client,
            baseUrl = baseUrl,
            collectionName = "posts",
            authStore = authStore,
            log = PocketBaseLog(logLevel, PocketBaseLogger {}),
            realtime = RealtimeService(client, baseUrl, authStore),
        )
    }

    @Test
    fun getListThrowsPocketBaseExceptionWithApiMessage() =
        runTest {
            val engine =
                MockEngine { respondError(HttpStatusCode.Forbidden, "Only superusers can perform this action.") }
            val exception = assertFailsWith<PocketBaseException> { service(engine).getList<ErrorTestRecord>() }
            assertEquals(403, exception.status)
            assertEquals("Only superusers can perform this action.", exception.message)
        }

    @Test
    fun getOneThrowsPocketBaseExceptionWhenNotFound() =
        runTest {
            val message = "The requested resource wasn't found."
            val engine = MockEngine { respondError(HttpStatusCode.NotFound, message) }
            val exception = assertFailsWith<PocketBaseException> { service(engine).getOne<ErrorTestRecord>("missing") }
            assertEquals(404, exception.status)
            assertEquals(message, exception.message)
        }

    @Test
    fun createExposesFieldValidationData() =
        runTest {
            val engine = MockEngine { respond(validationErrorJson, HttpStatusCode.BadRequest, jsonHeaders()) }
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(engine).create<ErrorTestRecord>(buildJsonObject {})
                }
            assertEquals(400, exception.status)
            assertEquals("Failed to create record.", exception.message)
            val titleError = assertNotNull(exception.data?.get("title"))
            assertEquals(
                "validation_required",
                titleError.jsonObject["code"]?.jsonPrimitive?.content,
            )
        }

    @Test
    fun tryUpdateReturnsFailureWithPocketBaseException() =
        runTest {
            val engine = MockEngine { respondError(HttpStatusCode.BadRequest, "Failed to update record.") }
            val result = service(engine).tryUpdate<ErrorTestRecord>("r1", buildJsonObject {})
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertEquals(400, exception.status)
            assertEquals("Failed to update record.", exception.message)
        }

    @Test
    fun deleteThrowsWhenRecordNotFound() =
        runTest {
            val engine = MockEngine { respondError(HttpStatusCode.NotFound, "The requested resource wasn't found.") }
            val exception = assertFailsWith<PocketBaseException> { service(engine).delete("missing") }
            assertEquals(404, exception.status)
        }

    @Test
    fun deleteSucceedsOnNoContent() =
        runTest {
            val engine = MockEngine { respond("", HttpStatusCode.NoContent) }
            val result = service(engine).tryDelete("r1")
            assertIs<PocketBaseResult.Success<Unit>>(result)
        }

    @Test
    fun deleteLogsAndSucceedsWhenLoggingEnabled() =
        runTest {
            val engine = MockEngine { respond("", HttpStatusCode.NoContent) }
            val result = service(engine, logLevel = PocketBaseLogLevel.HEADERS).tryDelete("r1")
            assertIs<PocketBaseResult.Success<Unit>>(result)
        }

    @Test
    fun authWithPasswordThrowsWithApiMessageAndKeepsAuthStoreEmpty() =
        runTest {
            val engine = MockEngine { respondError(HttpStatusCode.BadRequest, "Failed to authenticate.") }
            val authStore = AuthStore(InMemoryTokenStorage())
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(engine, authStore).authWithPassword<ErrorTestRecord>("a@b.com", "wrong")
                }
            assertEquals(400, exception.status)
            assertEquals("Failed to authenticate.", exception.message)
            assertNull(authStore.token)
        }

    @Test
    fun tryAuthRefreshReturnsFailureWhenTokenExpired() =
        runTest {
            val engine =
                MockEngine {
                    respondError(
                        HttpStatusCode.Unauthorized,
                        "The request requires valid record authorization token.",
                    )
                }
            val result = service(engine).tryAuthRefresh<ErrorTestRecord>()
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertEquals(401, exception.status)
        }

    @Test
    fun networkFailureIsWrappedWithStatusZero() =
        runTest {
            val engine = MockEngine { throw IllegalStateException("connection refused") }
            val exception = assertFailsWith<PocketBaseException> { service(engine).getList<ErrorTestRecord>() }
            assertEquals(0, exception.status)
            assertEquals("connection refused", exception.message)
            assertIs<IllegalStateException>(exception.cause)
        }

    @Test
    fun errorWithNonJsonBodyUsesRawBodyAsMessage() =
        runTest {
            val engine = MockEngine { respond("Bad Gateway from proxy", HttpStatusCode.BadGateway) }
            val exception = assertFailsWith<PocketBaseException> { service(engine).getOne<ErrorTestRecord>("r1") }
            assertEquals(502, exception.status)
            assertEquals("Bad Gateway from proxy", exception.message)
            assertNull(exception.data)
        }

    @Test
    fun invalidJsonOnSuccessIsWrappedWithStatusZero() =
        runTest {
            val engine = MockEngine { respond("not json", HttpStatusCode.OK) }
            val exception = assertFailsWith<PocketBaseException> { service(engine).getOne<ErrorTestRecord>("r1") }
            assertEquals(0, exception.status)
        }

    @Test
    fun realtimeConnectionFailureEmitsPocketBaseException() =
        runTest {
            val engine = MockEngine { respondError(HttpStatusCode.InternalServerError, "Something went wrong.") }
            val result = service(engine).subscribe<ErrorTestRecord>().first()
            assertIs<PocketBaseException>(result.exceptionOrNull())
        }
}
