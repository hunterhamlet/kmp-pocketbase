package com.hamon.kmp_pocketbase.api.auth

import com.hamon.kmp_pocketbase.network.pocketbase.Generated
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

interface OtpAuth {
    suspend fun requestOtp(email: String): OtpRequest

    suspend fun tryRequestOtp(email: String): PocketBaseResult<OtpRequest>

    suspend fun <T> authWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): AuthResponse<T>

    suspend fun <T> tryAuthWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): PocketBaseResult<AuthResponse<T>>
}

@Generated
suspend inline fun <reified T> OtpAuth.authWithOtp(
    otpId: String,
    password: String,
): AuthResponse<T> = authWithOtp(otpId, password, serializer())

@Generated
suspend inline fun <reified T> OtpAuth.tryAuthWithOtp(
    otpId: String,
    password: String,
): PocketBaseResult<AuthResponse<T>> = tryAuthWithOtp(otpId, password, serializer())
