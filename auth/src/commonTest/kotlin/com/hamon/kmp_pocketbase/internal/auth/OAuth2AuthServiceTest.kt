package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.OAuth2Launcher
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.OAuth2ProviderInfo
import com.hamon.kmp_pocketbase.api.auth.authWithOAuth2
import com.hamon.kmp_pocketbase.api.auth.authWithOAuth2Code
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOAuth2
import com.hamon.kmp_pocketbase.api.auth.tryAuthWithOAuth2Code
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import io.ktor.http.Url
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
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

    private val context =
        FakeModuleContext().apply {
            http.respond("/auth-methods", authMethodsJson)
            http.respond("/auth-with-oauth2", authResponseJson)
        }

    private val redirectUrl get() = "${context.baseUrl}/api/oauth2-redirect"

    private fun service(listener: OAuth2RedirectListener = FakeRedirectListener()) =
        OAuth2AuthService(context, listener)

    private fun successListener() =
        FakeRedirectListener { clientId -> OAuth2Redirect(clientId, clientId, "code123", "") }

    @Test
    fun listAuthMethodsParsesProvidersAndMethods() =
        runTest {
            val methods = service().listAuthMethods()
            assertEquals("${context.collectionUrl}/auth-methods", context.http.gets.single())
            assertTrue(methods.password.enabled)
            assertEquals(listOf("email"), methods.password.identityFields)
            val google = methods.oauth2.providers.single()
            assertEquals("Google", google.displayName)
            assertEquals(googleAuthUrl, google.authUrl)
            assertEquals("verifier123", google.codeVerifier)
            assertEquals(180, methods.otp.duration)
            assertFalse(methods.mfa.enabled)
        }

    @Test
    fun tryListAuthMethodsReturnsFailureOnApiError() =
        runTest {
            context.http.fail("/auth-methods", 500, "boom")
            val exception = assertIs<PocketBaseException>(service().tryListAuthMethods().exceptionOrNull())
            assertEquals(500, exception.status)
        }

    @Test
    fun buildAuthUrlReplacesStateAndAddsRedirectAndScopes() {
        val info = OAuth2ProviderInfo(name = "google", authUrl = googleAuthUrl)
        val url = Url(service().buildAuthUrl(info, "client1", listOf("email", "profile")))
        assertEquals("accounts.google.com", url.host)
        assertEquals("abc", url.parameters["client_id"])
        assertEquals("client1", url.parameters["state"])
        assertEquals(redirectUrl, url.parameters["redirect_uri"])
        assertEquals("email profile", url.parameters["scope"])
    }

    @Test
    fun buildAuthUrlOmitsScopeWhenEmpty() {
        val info = OAuth2ProviderInfo(name = "google", authUrl = googleAuthUrl)
        assertNull(Url(service().buildAuthUrl(info, "client1", emptyList())).parameters["scope"])
    }

    @Test
    fun authWithOAuth2CompletesFlowAndSavesSession() =
        runTest {
            val launcher = FakeLauncher()
            val result =
                service(successListener()).authWithOAuth2<OAuth2TestUser>(
                    OAuth2Provider.GOOGLE,
                    launcher,
                    createData = buildJsonObject { put("name", "Ana") },
                )
            assertEquals("client1", Url(launcher.openedUrl!!).parameters["state"])
            assertEquals(1, launcher.closeCount)
            val body =
                context.http.posts
                    .single()
                    .payload
            assertEquals("google", body["provider"]?.jsonPrimitive?.content)
            assertEquals("code123", body["code"]?.jsonPrimitive?.content)
            assertEquals("verifier123", body["codeVerifier"]?.jsonPrimitive?.content)
            assertEquals(redirectUrl, body["redirectURL"]?.jsonPrimitive?.content)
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
            assertEquals("oauth-token", context.savedToken)
        }

    @Test
    fun authWithOAuth2ThrowsCancelledWhenUserDismisses() =
        runTest {
            val launcher = FakeLauncher(dismissImmediately = true)
            val exception =
                assertFailsWith<PocketBaseException> {
                    service().authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher)
                }
            assertTrue(exception.isCancelled)
            assertEquals(1, launcher.closeCount)
            assertNull(context.savedToken)
        }

    @Test
    fun authWithOAuth2TimesOut() =
        runTest {
            val launcher = FakeLauncher()
            val result =
                service().tryAuthWithOAuth2<OAuth2TestUser>(
                    OAuth2Provider.GOOGLE,
                    launcher,
                    timeout = 30.seconds,
                )
            val exception = assertIs<PocketBaseException>(result.exceptionOrNull())
            assertFalse(exception.isCancelled)
            assertTrue(exception.message.contains("timed out"))
            assertEquals(1, launcher.closeCount)
        }

    @Test
    fun authWithOAuth2FailsOnRedirectError() =
        runTest {
            val listener = FakeRedirectListener { clientId -> OAuth2Redirect(clientId, clientId, "", "access_denied") }
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(listener).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, FakeLauncher())
                }
            assertTrue(exception.message.contains("access_denied"))
        }

    @Test
    fun authWithOAuth2FailsWhenStateDoesNotMatch() =
        runTest {
            val listener = FakeRedirectListener { clientId -> OAuth2Redirect(clientId, "other", "code123", "") }
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(listener).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, FakeLauncher())
                }
            assertTrue(exception.message.contains("state"))
        }

    @Test
    fun authWithOAuth2FailsWhenProviderNotEnabledWithoutOpeningLauncher() =
        runTest {
            val launcher = FakeLauncher()
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(successListener()).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.APPLE, launcher)
                }
            assertTrue(exception.message.contains("apple"))
            assertNull(launcher.openedUrl)
        }

    @Test
    fun authWithOAuth2FailsWhenOAuth2Disabled() =
        runTest {
            context.http.respond(
                "/auth-methods",
                authMethodsJson.replace(""""oauth2":{"enabled":true""", """"oauth2":{"enabled":false"""),
            )
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(successListener()).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, FakeLauncher())
                }
            assertTrue(exception.message.contains("not enabled"))
        }

    @Test
    fun authWithOAuth2PropagatesApiErrorFromCodeExchange() =
        runTest {
            context.http.fail("/auth-with-oauth2", 400, "Failed to authenticate.")
            val launcher = FakeLauncher()
            val exception =
                assertFailsWith<PocketBaseException> {
                    service(successListener()).authWithOAuth2<OAuth2TestUser>(OAuth2Provider.GOOGLE, launcher)
                }
            assertEquals(400, exception.status)
            assertEquals("Failed to authenticate.", exception.message)
            assertEquals(1, launcher.closeCount)
        }

    @Test
    fun authWithOAuth2CodeDefaultsMetaWhenMissing() =
        runTest {
            context.http.respond("/auth-with-oauth2", """{"token":"t","record":{"id":"u1"}}""")
            val result =
                service().authWithOAuth2Code<OAuth2TestUser>(
                    OAuth2Provider("github"),
                    "code",
                    "verifier",
                    "myapp://cb",
                )
            assertEquals("t", result.token)
            assertFalse(result.meta.isNew)
        }

    @Test
    fun tryAuthWithOAuth2CodeReturnsSuccess() =
        runTest {
            val result =
                service().tryAuthWithOAuth2Code<OAuth2TestUser>(
                    OAuth2Provider.GOOGLE,
                    "code",
                    "verifier",
                    redirectUrl,
                )
            assertIs<PocketBaseResult.Success<*>>(result)
        }

    @Test
    fun authWithOAuth2CodeRedactsCodeInLoggedPayload() =
        runTest {
            service().authWithOAuth2Code<OAuth2TestUser>(
                OAuth2Provider.GOOGLE,
                "secret-code",
                "secret-verifier",
                redirectUrl,
            )
            val logged =
                context.http.posts
                    .single()
                    .loggedPayload
            assertEquals("***", logged["code"]?.jsonPrimitive?.content)
            assertEquals("***", logged["codeVerifier"]?.jsonPrimitive?.content)
        }

    @Test
    fun realtimeListenerParsesOAuth2Message() =
        runTest {
            val realtime = FakeRealtime(clientId = "c1", data = """{"state":"c1","code":"abc"}""")
            var ready: String? = null
            val redirect = RealtimeOAuth2RedirectListener(realtime).awaitRedirect { ready = it }
            assertEquals("@oauth2", realtime.topic)
            assertEquals("c1", ready)
            assertEquals(OAuth2Redirect("c1", "c1", "abc", ""), redirect)
        }
}
