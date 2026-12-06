package com.hamon.kmp_pocketbase.authui.internal.connected

import com.hamon.kmp_pocketbase.api.auth.AuthMethods
import com.hamon.kmp_pocketbase.api.auth.OAuth2Auth
import com.hamon.kmp_pocketbase.api.auth.OAuth2AuthResponse
import com.hamon.kmp_pocketbase.api.auth.OAuth2Launcher
import com.hamon.kmp_pocketbase.api.auth.OAuth2Meta
import com.hamon.kmp_pocketbase.api.auth.OAuth2Provider
import com.hamon.kmp_pocketbase.api.auth.OtpAuth
import com.hamon.kmp_pocketbase.api.auth.OtpRequest
import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration

@Serializable
internal data class TestUser(
    val email: String = "",
)

internal fun testRecord() = RecordModel(id = "u1", fields = TestUser("a@b.com"))

@Suppress("UNCHECKED_CAST")
internal fun <T> testAuthResponse(): AuthResponse<T> =
    AuthResponse(token = "token", record = testRecord() as RecordModel<T>)

internal class FakeAuthUiLauncher : AuthUiOAuth2Launcher {
    var prepareCount = 0

    override fun prepare() {
        prepareCount++
    }

    override suspend fun open(url: String) = Unit

    override suspend fun awaitDismissed() = Unit

    override fun close() = Unit
}

internal class FakeOAuth2Auth : OAuth2Auth {
    val gate = CompletableDeferred<PocketBaseResult<OAuth2AuthResponse<*>>>()
    var calls = 0
    var lastProvider: OAuth2Provider? = null
    var lastScopes: List<String> = emptyList()

    override suspend fun listAuthMethods(): AuthMethods = AuthMethods()

    override suspend fun tryListAuthMethods(): PocketBaseResult<AuthMethods> = PocketBaseResult.Success(AuthMethods())

    override suspend fun <T> authWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String>,
        createData: JsonObject?,
        timeout: Duration,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T> = error("not used")

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T> tryAuthWithOAuth2(
        provider: OAuth2Provider,
        launcher: OAuth2Launcher,
        scopes: List<String>,
        createData: JsonObject?,
        timeout: Duration,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>> {
        calls++
        lastProvider = provider
        lastScopes = scopes
        return gate.await() as PocketBaseResult<OAuth2AuthResponse<T>>
    }

    override suspend fun <T> authWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject?,
        serializer: KSerializer<T>,
    ): OAuth2AuthResponse<T> = error("not used")

    override suspend fun <T> tryAuthWithOAuth2Code(
        provider: OAuth2Provider,
        code: String,
        codeVerifier: String,
        redirectUrl: String,
        createData: JsonObject?,
        serializer: KSerializer<T>,
    ): PocketBaseResult<OAuth2AuthResponse<T>> = error("not used")
}

internal fun oauth2Success(): PocketBaseResult<OAuth2AuthResponse<*>> =
    PocketBaseResult.Success(
        OAuth2AuthResponse(token = "token", record = testRecord(), meta = OAuth2Meta(isNew = true)),
    )

internal class FakeOtpAuth : OtpAuth {
    val requestedEmails = mutableListOf<String>()
    val verifiedCodes = mutableListOf<Pair<String, String>>()
    var otpIdSequence = 0
    var requestResult: () -> PocketBaseResult<OtpRequest> = {
        PocketBaseResult.Success(OtpRequest("otp${++otpIdSequence}"))
    }
    var verifyResult: () -> PocketBaseResult<AuthResponse<*>> = {
        PocketBaseResult.Success(
            testAuthResponse<TestUser>(),
        )
    }

    override suspend fun requestOtp(email: String): OtpRequest = error("not used")

    override suspend fun tryRequestOtp(email: String): PocketBaseResult<OtpRequest> {
        requestedEmails += email
        return requestResult()
    }

    override suspend fun <T> authWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): AuthResponse<T> = error("not used")

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T> tryAuthWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): PocketBaseResult<AuthResponse<T>> {
        verifiedCodes += otpId to password
        return verifyResult() as PocketBaseResult<AuthResponse<T>>
    }
}

internal fun apiError(
    status: Int,
    message: String,
    isCancelled: Boolean = false,
): PocketBaseResult.Failure = PocketBaseResult.Failure(PocketBaseException(status, message, isCancelled = isCancelled))
