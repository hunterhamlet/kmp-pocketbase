package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.OAuth2Launcher
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.OAuth2ProviderInfo
import com.hamon.kmp_pocketbase.api.auth.authWithOAuth2
import com.hamon.kmp_pocketbase.api.auth.authWithOAuth2Code
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOAuth2
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOAuth2Code
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.internal.http.PocketBaseRequests
import com.hamon.kmp_pocketbase.internal.http.PocketBaseResponses
import com.hamon.kmp_pocketbase.internal.realtime.OAuth2Redirect
import com.hamon.kmp_pocketbase.internal.realtime.OAuth2RedirectListener
import com.hamon.kmp_pocketbase.network.pocketbase.AuthStore
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLog
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogLevel
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogger
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.storage.InMemoryTokenStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@Serializable
private data class OAuth2TestUser(
    val email: String? = null,
)

private class FakeLauncher(
    private val dismissImmediately: Boolean = false,
) : OAuth2Launcher {
    var openedUrl: String? = null
    var closeCount = 0

    override suspend fun open(url: String) {
        openedUrl = url
    }

    override suspend fun awaitDismissed() {
        if (!dismissImmediately) awaitCancellation()
    }

    override fun close() {
        closeCount++
    }
}

private class FakeRedirectListener(
    private val clientId: String = "client1",
    private val redirect: ((String) -> OAuth2Redirect)? = null,
) : OAuth2RedirectListener {
    override suspend fun awaitRedirect(onReady: suspend (clientId: String) -> Unit): OAuth2Redirect {
        onReady(clientId)
        return redirect?.invoke(clientId) ?: awaitCancellation()
    }
}

class OAuth2AuthServiceTest {
    private val baseUrl = "https://test.pocketbase.io"
    private val collectionUrl = "$baseUrl/api/collections/users"
    private val googleAuthUrl =
        "https://accounts.google.com/o/oauth2/auth?client_id=abc&response_type=code&state=pbstate&redirect_uri="

    private val authMethodsJson =
        """
        {"password":{"enabled":true,"identityFields":["email"]},
         "oauth2":{"enabled":true,"providers":[{"name":"google","displayName":"Google","state":"pbstate",
           "authURL":"$googleAuthUrl","codeVerifier":"verifier123","codeChallenge":"challenge","codeChallengeMethod":"S256"}]},
         "otp":{"enabled":true,"duration":180},"mfa":{"enabled":false}}
        """.trimIndent()

    private val authResponseJson =
        """
        {"token":"oauth-token",
         "record":{"id":"u1","collectionId":"_pb_users_auth_","collectionName":"users","email":"a@b.com"},
         "meta":{"isNew":true,"id":"g-1","name":"Ana","email":"a@b.com","avatarURL":"https://img/a.png",
           "accessToken":"access","refreshToken":"refresh","expiry":"2026-12-05 10:00:00.000Z","rawUser":{"sub":"g-1"}}}
        """.trimIndent()

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun MockRequestHandleScope.routes(
        request: HttpRequestData,
        authMethods: String = authMethodsJson,
        exchange: MockRequestHandleScope.() -> HttpResponseData = {
            respond(authResponseJson, HttpStatusCode.OK, jsonHeaders())
        },
    ): HttpResponseData =
        when (request.url.encodedPath) {
            "/api/collections/users/auth-methods" -> respond(authMethods, HttpStatusCode.OK, jsonHeaders())
            "/api/collections/users/auth-with-oauth2" -> exchange()
            else -> respond("", HttpStatusCode.NotFound)
        }

    private fun service(
        engine: MockEngine,
        listener: OAuth2RedirectListener = FakeRedirectListener(),
        authStore: AuthStore = AuthStore(InMemoryTokenStorage()),
        logger: PocketBaseLogger = PocketBaseLogger {},
        logLevel: PocketBaseLogLevel = PocketBaseLogLevel.NONE,
    ): OAuth2AuthService {
        val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
        val responses = PocketBaseResponses(PocketBaseLog(logLevel, logger), "users") { authStore.token }
        return OAuth2AuthService(
            requests = PocketBaseRequests(client, responses),
            redirectListener = listener,
            baseUrl = baseUrl,
            collectionUrl = collectionUrl,
            authStore = authStore,
        )
    }

    private fun successListener() =
        FakeRedirectListener { clientId -> OAuth2Redirect(clientId, clientId, "code123", "") }

    private suspend fun HttpRequestData.jsonBody(): JsonObject =
        Json.parseToJsonElement(body.toByteArray().decodeToString()).jsonObject

    @Test
    fun listAuthMethodsParsesProvidersAndMethods() =
        runTest {
            val methods = service(MockEngine { routes(it) }).listAuthMethods()
            assertTrue(methods.password.enabled)
            assertEquals(listOf("email"), methods.password.identityFields)
            assertTrue(methods.oauth2.enabled)
            val google = methods.oauth2.providers.single()
            assertEquals("google", google.name)
            assertEquals("Google", google.displayName)
            assertEquals(googleAuthUrl, google.authUrl)
            assertEquals("verifier123", google.codeVerifier)
            assertEquals(180, methods.otp.duration)
            assertFalse(methods.mfa.enabled)
        }

    @Test
    fun tryListAuthMethodsReturnsFailureOnServerError() =
        runTest {
            val engine =
                MockEngine { respond("""{"message":"boom"}""", HttpStatusCode.InternalServerError, jsonHeaders()) }
            val exception = assertIs<PocketBaseException>(service(engine).tryListAuthMethods().exceptionOrNull())
            assertEquals(500, exception.status)
        }

    @Test
    fun buildAuthUrlReplacesStateAndAddsRedirectAndScopes() {
        val info = OAuth2ProviderInfo(name = "google", authUrl = googleAuthUrl)
        val url = Url(service(MockEngine { respond("") }).buildAuthUrl(info, "client1", listOf("email", "profile")))
        assertEquals("accounts.google.com", url.host)
        assertEquals("abc", url.parameters["client_id"])
        assertEquals("client1", url.parameters["state"])
        assertEquals("$baseUrl/api/oauth2-redirect", url.parameters["redirect_uri"])
        assertEquals("email profile", url.parameters["scope"])
    }

    @Test
    fun buildAuthUrlOmitsScopeWhenEmpty() {
        val info = OAuth2ProviderInfo(name = "google", authUrl = googleAuthUrl)
        val url = Url(service(MockEngine { respond("") }).buildAuthUrl(info, "client1", emptyList()))
        assertNull(url.parameters["scope"])
    }

    @Test
    fun authWithOAuth2CompletesFlowAndSavesToken() =
        runTest {
            var exchangeBody: JsonObject? = null
            val engine =
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("auth-with-oauth2")) exchangeBody = request.jsonBody()
                    routes(request)
                }
            val launcher = FakeLauncher()
            val authStore = AuthStore(InMemoryTokenStorage())
            val result =
                service(engine, successListener(), authStore)
                    .authWithOAuth2<OAuth2TestUser>(
                        OAuth2Provider.GOOGLE,
                        launcher,
                        createData = buildJsonObject { put("name", "Ana") },
                    )

            assertEquals("client1", Url(launcher.openedUrl!!).parameters["state"])
            assertEquals(1, launcher.closeCount)
            val body = exchangeBody!!
            assertEquals("google", body["provider"]?.jsonPrimitive?.content)
            assertEquals("code123", body["code"]?.jsonPrimitive?.content)
            assertEquals("verifier123", body["codeVerifier"]?.jsonPrimitive?.content)
            assertEquals("$baseUrl/api/oauth2-redirect", body["redirectURL"]?.jsonPrimitive?.content)
            assertEquals(
                "Ana",
                body["createData"]
                    ?.jsonObject
                    ?.get("name")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals("oauth-token", result.token)
            assertEquals("a@b.com", result.record.fields.email)
            assertTrue(result.meta.isNew)
            assertEquals("https://img/a.png", result.meta.avatarUrl)
            assertEquals("access", result.meta.accessToken)
            assertEquals("oauth-token", authStore.token)
        }

    @Test
    fun authWithOAuth2ThrowsCancelledWhenUserDismisses() =
        runTest {
            val launcher = FakeLauncher(dismissImmediately = true)
            val authStore = AuthStore(InMemoryTokenStorage())
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(MockEngine { routes(it) }, FakeRedirectListener(), authStore)
                        .authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher)
                }
            assertTrue(exception.isCancelled)
            assertEquals(0, exception.status)
            assertEquals(1, launcher.closeCount)
            assertNull(authStore.token)
        }

    @Test
    fun authWithOAuth2TimesOut() =
        runTest {
            val launcher = FakeLauncher()
            val result =
                service(MockEngine { routes(it) })
                    .tryAuthWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher, timeout = 30.seconds)
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertFalse(exception.isCancelled)
            assertTrue(exception.message.contains("timed out"))
            assertEquals(1, launcher.closeCount)
        }

    @Test
    fun authWithOAuth2FailsOnRedirectError() =
        runTest {
            val listener = FakeRedirectListener { clientId -> OAuth2Redirect(clientId, clientId, "", "access_denied") }
            val launcher = FakeLauncher()
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(
                        MockEngine { routes(it) },
                        listener,
                    ).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher)
                }
            assertTrue(exception.message.contains("access_denied"))
            assertEquals(1, launcher.closeCount)
        }

    @Test
    fun authWithOAuth2FailsWhenStateDoesNotMatch() =
        runTest {
            val listener = FakeRedirectListener { clientId -> OAuth2Redirect(clientId, "other", "code123", "") }
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(
                        MockEngine { routes(it) },
                        listener,
                    ).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, FakeLauncher())
                }
            assertTrue(exception.message.contains("state"))
        }

    @Test
    fun authWithOAuth2FailsWhenProviderNotEnabledWithoutOpeningLauncher() =
        runTest {
            val launcher = FakeLauncher()
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(MockEngine { routes(it) }, successListener())
                        .authWithOAuth2<OAuth2TestUser>(OAuth2Provider.APPLE, launcher)
                }
            assertTrue(exception.message.contains("apple"))
            assertNull(launcher.openedUrl)
        }

    @Test
    fun authWithOAuth2FailsWhenOAuth2Disabled() =
        runTest {
            val disabled = authMethodsJson.replace(""""oauth2":{"enabled":true""", """"oauth2":{"enabled":false""")
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(MockEngine { routes(it, authMethods = disabled) }, successListener())
                        .authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, FakeLauncher())
                }
            assertTrue(exception.message.contains("not enabled"))
        }

    @Test
    fun authWithOAuth2PropagatesApiErrorFromCodeExchange() =
        runTest {
            val engine =
                MockEngine { request ->
                    routes(request) {
                        respond(
                            """{"status":400,"message":"Failed to authenticate.","data":{}}""",
                            HttpStatusCode.BadRequest,
                            jsonHeaders(),
                        )
                    }
                }
            val launcher = FakeLauncher()
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(engine, successListener()).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher)
                }
            assertEquals(400, exception.status)
            assertEquals("Failed to authenticate.", exception.message)
            assertEquals(1, launcher.closeCount)
        }

    @Test
    fun authWithOAuth2CodeExchangesCodeAndDefaultsMetaWhenMissing() =
        runTest {
            val engine =
                MockEngine { request ->
                    routes(request) {
                        respond("""{"token":"t","record":{"id":"u1"}}""", HttpStatusCode.OK, jsonHeaders())
                    }
                }
            val result =
                service(
                    engine,
                ).authWithOAuth2Code<OAuth2TestUser>(OAuth2Provider("github"), "code", "verifier", "myapp://cb")
            assertEquals("t", result.token)
            assertFalse(result.meta.isNew)
        }

    @Test
    fun tryAuthWithOAuth2CodeReturnsSuccess() =
        runTest {
            val result =
                service(MockEngine { routes(it) })
                    .tryAuthWithOAuth2Code<OAuth2TestUser>(
                        OAuth2Provider.GOOGLE,
                        "code",
                        "verifier",
                        "$baseUrl/api/oauth2-redirect",
                    )
            assertIs<PocketBaseResult.Success<*>>(result)
        }

    @Test
    fun authWithOAuth2CodeRedactsCodeInLogs() =
        runTest {
            val logged = mutableListOf<String>()
            service(MockEngine { routes(it) }, logger = { logged += it }, logLevel = PocketBaseLogLevel.BASIC)
                .authWithOAuth2Code<OAuth2TestUser>(
                    OAuth2Provider.GOOGLE,
                    "secret-code",
                    "secret-verifier",
                    "$baseUrl/cb",
                )
            val output = logged.joinToString("\n")
            assertFalse(output.contains("secret-code"))
            assertFalse(output.contains("secret-verifier"))
        }
}
