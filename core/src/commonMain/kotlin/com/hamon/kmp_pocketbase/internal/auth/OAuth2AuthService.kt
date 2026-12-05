package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.AuthMethods
import com.hamon.kmp_pocketbase.api.auth.OAuth2Auth
import com.hamon.kmp_pocketbase.api.auth.OAuth2AuthResponse
import com.hamon.kmp_pocketbase.api.auth.OAuth2Launcher
import com.hamon.kmp_pocketbase.api.auth.OAuth2Meta
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.OAuth2ProviderInfo
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.internal.http.NO_RESPONSE_STATUS
import com.hamon.kmp_pocketbase.internal.http.PocketBaseRequests
import com.hamon.kmp_pocketbase.internal.http.pocketBaseCall
import com.hamon.kmp_pocketbase.internal.realtime.OAuth2Redirect
import com.hamon.kmp_pocketbase.internal.realtime.OAuth2RedirectListener
import com.hamon.kmp_pocketbase.network.pocketbase.AuthStore
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.toRecordModel
import com.hamon.kmp_pocketbase.network.pocketbase.pocketBaseJson
import com.hamon.kmp_pocketbase.network.pocketbase.safeSuspend
import io.ktor.http.URLBuilder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.Duration

internal class OAuth2AuthService(
    private val requests: PocketBaseRequests,
    private val redirectListener: OAuth2RedirectListener,
    private val baseUrl: String,
    private val collectionUrl: String,
    private val authStore: AuthStore,
) : OAuth2Auth {
    private val redirectUrl get() = "$baseUrl/api/oauth2-redirect"

    override suspend fun listAuthMethods(): AuthMethods =
        pocketBaseCall {
            val json = requests.getJson("$collectionUrl/auth-methods")
            pocketBaseJson.decodeFromJsonElement<AuthMethods>(json)
        }

    override suspend fun tryListAuthMethods(): PocketBaseResult<AuthMethods> = safeSuspend { listAuthMethods() }

    override suspend fun <T> authWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String>,
        createData: JsonObject?,
        timeout: Duration,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T> =
        pocketBaseCall {
            val providerInfo = findProvider(provider)
            val outcome =
                try {
                    withTimeoutOrNull(timeout) { awaitOutcome(providerInfo, launcher, scopes) }
                } finally {
                    launcher.close()
                }
            when (outcome) {
                null -> throw PocketBaseException(NO_RESPONSE_STATUS, "OAuth2 timed out after $timeout")
                OAuth2Outcome.Dismissed ->
                    throw PocketBaseException(NO_RESPONSE_STATUS, "OAuth2 cancelled by user", isCancelled = true)
                is OAuth2Outcome.Redirected -> {
                    val code = outcome.redirect.validCode()
                    authWithOAuth2Code(provider, code, providerInfo.codeVerifier, redirectUrl, createData, serializer)
                }
            }
        }

    override suspend fun <T> tryAuthWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String>,
        createData: JsonObject?,
        timeout: Duration,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>> =
        safeSuspend { authWithOAuth2(provider, launcher, scopes, createData, timeout, serializer) }

    override suspend fun <T> authWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject?,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T> =
        pocketBaseCall {
            val payload = codeExchangePayload(provider, code, codeVerifier, redirectUrl, createData)
            val loggedPayload = codeExchangePayload(provider, REDACTED, REDACTED, redirectUrl, createData)
            val json = requests.postJson("$collectionUrl/auth-with-oauth2", payload, loggedPayload)
            val token = json["token"]?.jsonPrimitive?.content ?: error("missing token in auth-with-oauth2 response")
            val record =
                json["record"]?.jsonObject?.toRecordModel(serializer)
                    ?: error("missing record in auth-with-oauth2 response")
            val meta = json["meta"]?.let { pocketBaseJson.decodeFromJsonElement<OAuth2Meta>(it) } ?: OAuth2Meta()
            authStore.save(token, record)
            OAuth2AuthResponse(token = token, record = record, meta = meta)
        }

    override suspend fun <T> tryAuthWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject?,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>> =
        safeSuspend { authWithOAuth2Code(provider, code, codeVerifier, redirectUrl, createData, serializer) }

    internal fun buildAuthUrl(
        providerInfo: OAuth2ProviderInfo,
        clientId: String,
        scopes: List<String>,
    ): String =
        URLBuilder(providerInfo.authUrl)
            .apply {
                parameters["state"] = clientId
                parameters["redirect_uri"] = redirectUrl
                if (scopes.isNotEmpty()) parameters["scope"] = scopes.joinToString(" ")
            }.buildString()

    private suspend fun findProvider(provider: OAuth2Provider): OAuth2ProviderInfo {
        val oauth2 = listAuthMethods().oauth2
        return oauth2.providers.firstOrNull { it.name == provider.name }.takeIf { oauth2.enabled }
            ?: throw PocketBaseException(NO_RESPONSE_STATUS, "OAuth2 provider \"${provider.name}\" is not enabled")
    }

    private suspend fun awaitOutcome(
        providerInfo: OAuth2ProviderInfo,
        launcher: OAuth2Launcher,
        scopes: List<String>,
    ): OAuth2Outcome =
        coroutineScope {
            val opened = CompletableDeferred<Unit>()
            val redirect =
                async {
                    redirectListener.awaitRedirect { clientId ->
                        launcher.open(buildAuthUrl(providerInfo, clientId, scopes))
                        opened.complete(Unit)
                    }
                }
            val dismissed =
                async {
                    opened.await()
                    launcher.awaitDismissed()
                }
            select {
                redirect.onAwait { OAuth2Outcome.Redirected(it) }
                dismissed.onAwait { OAuth2Outcome.Dismissed }
            }.also { coroutineContext.cancelChildren() }
        }

    private fun OAuth2Redirect.validCode(): String {
        if (state != clientId) throw PocketBaseException(NO_RESPONSE_STATUS, "OAuth2 state parameters don't match")
        if (error.isNotEmpty() || code.isEmpty()) {
            throw PocketBaseException(NO_RESPONSE_STATUS, "OAuth2 redirect error: ${error.ifEmpty { "missing code" }}")
        }
        return code
    }

    private fun codeExchangePayload(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject?,
    ): JsonObject =
        buildJsonObject {
            put("provider", provider.name)
            put("code", code)
            put("codeVerifier", codeVerifier)
            put("redirectURL", redirectUrl)
            createData?.let { put("createData", it) }
        }

    private sealed interface OAuth2Outcome {
        data class Redirected(
            val redirect: OAuth2Redirect,
        ) : OAuth2Outcome

        data object Dismissed : OAuth2Outcome
    }

    private companion object {
        const val REDACTED = "***"
    }
}
