package com.hamon.kmp_pocketbase.api.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthMethods(
    val password: PasswordAuthMethod = PasswordAuthMethod(),
    val oauth2: OAuth2AuthMethod = OAuth2AuthMethod(),
    val otp: OtpAuthMethod = OtpAuthMethod(),
    val mfa: MfaAuthMethod = MfaAuthMethod(),
)

@Serializable
data class PasswordAuthMethod(
    val enabled: Boolean = false,
    val identityFields: List<String> = emptyList(),
)

@Serializable
data class OAuth2AuthMethod(
    val enabled: Boolean = false,
    val providers: List<OAuth2ProviderInfo> = emptyList(),
)

@Serializable
data class OAuth2ProviderInfo(
    val name: String,
    val displayName: String = "",
    val state: String = "",
    @SerialName("authURL") val authUrl: String = "",
    val codeVerifier: String = "",
    val codeChallenge: String = "",
    val codeChallengeMethod: String = "",
)

@Serializable
data class OtpAuthMethod(
    val enabled: Boolean = false,
    val duration: Long = 0,
)

@Serializable
data class MfaAuthMethod(
    val enabled: Boolean = false,
    val duration: Long = 0,
)
