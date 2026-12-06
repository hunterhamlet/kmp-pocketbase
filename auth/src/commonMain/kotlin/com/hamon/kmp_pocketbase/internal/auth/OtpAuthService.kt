package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.auth.OtpAuth
import com.hamon.kmp_pocketbase.api.auth.OtpRequest
import com.hamon.kmp_pocketbase.api.module.PocketBaseModuleContext
import com.hamon.kmp_pocketbase.api.module.decodeRecord
import com.hamon.kmp_pocketbase.api.module.pocketBaseCall
import com.hamon.kmp_pocketbase.api.module.pocketBaseResultOf
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal class OtpAuthService(
    private val context: PocketBaseModuleContext,
) : OtpAuth {
    override suspend fun requestOtp(email: String): OtpRequest =
        pocketBaseCall {
            val payload = buildJsonObject { put("email", email) }
            val json = context.http.postJson("${context.collectionUrl}/request-otp", payload)
            val otpId = json["otpId"]?.jsonPrimitive?.content ?: error("missing otpId in request-otp response")
            OtpRequest(otpId = otpId)
        }

    override suspend fun tryRequestOtp(email: String): PocketBaseResult<OtpRequest> =
        pocketBaseResultOf {
            requestOtp(email)
        }

    override suspend fun <T> authWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): AuthResponse<T> =
        pocketBaseCall {
            val payload =
                buildJsonObject {
                    put("otpId", otpId)
                    put("password", password)
                }
            val loggedPayload =
                buildJsonObject {
                    put("otpId", otpId)
                    put("password", REDACTED)
                }
            val json = context.http.postJson("${context.collectionUrl}/auth-with-otp", payload, loggedPayload)
            val token = json["token"]?.jsonPrimitive?.content ?: error("missing token in auth-with-otp response")
            val record =
                json["record"]?.jsonObject?.decodeRecord(serializer)
                    ?: error("missing record in auth-with-otp response")
            context.saveAuth(token, record)
            AuthResponse(token = token, record = record)
        }

    override suspend fun <T> tryAuthWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): PocketBaseResult<AuthResponse<T>> = pocketBaseResultOf { authWithOtp(otpId, password, serializer) }

    private companion object {
        const val REDACTED = "***"
    }
}
