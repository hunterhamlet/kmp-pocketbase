package com.hamon.kmp_pocketbase.api.auth

import com.hamon.kmp_pocketbase.network.pocketbase.Generated
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.serializer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

val DEFAULT_OAUTH2_TIMEOUT: Duration = 5.minutes

interface OAuth2Auth {
    suspend fun listAuthMethods(): AuthMethods

    suspend fun tryListAuthMethods(): PocketBaseResult<AuthMethods>

    suspend fun <T> authWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String> = emptyList(),
        createData: JsonObject? = null,
        timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T>

    suspend fun <T> tryAuthWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String> = emptyList(),
        createData: JsonObject? = null,
        timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>>

    suspend fun <T> authWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject? = null,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T>

    suspend fun <T> tryAuthWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject? = null,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>>
}

@Generated
suspend inline fun <reified T> OAuth2Auth.authWithOAuth2(
    provider: OAuth2Provider,
    launcher: OAuth2Launcher,
    scopes: List<String> = emptyList(),
    createData: JsonObject? = null,
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
): OAuth2AuthResponse<T> = authWithOAuth2(provider, launcher, scopes, createData, timeout, serializer())

@Generated
suspend inline fun <reified T> OAuth2Auth.tryAuthWithOAuth2(
    provider: OAuth2Provider,
    launcher: OAuth2Launcher,
    scopes: List<String> = emptyList(),
    createData: JsonObject? = null,
    timeout: Duration = DEFAULT_OAUTH2_TIMEOUT,
): PocketBaseResult<OAuth2AuthResponse<T>> =
    tryAuthWithOAuth2(provider, launcher, scopes, createData, timeout, serializer())

@Generated
suspend inline fun <reified T> OAuth2Auth.authWithOAuth2Code(
    provider: OAuth2Provider,
    code: String,
    codeVerifier: String,
    redirectUrl: String,
    createData: JsonObject? = null,
): OAuth2AuthResponse<T> = authWithOAuth2Code(provider, code, codeVerifier, redirectUrl, createData, serializer())

@Generated
suspend inline fun <reified T> OAuth2Auth.tryAuthWithOAuth2Code(
    provider: OAuth2Provider,
    code: String,
    codeVerifier: String,
    redirectUrl: String,
    createData: JsonObject? = null,
): PocketBaseResult<OAuth2AuthResponse<T>> =
    tryAuthWithOAuth2Code(provider, code, codeVerifier, redirectUrl, createData, serializer())
