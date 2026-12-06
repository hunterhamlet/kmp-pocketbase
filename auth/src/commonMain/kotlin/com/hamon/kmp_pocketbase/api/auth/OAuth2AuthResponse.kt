package com.hamon.kmp_pocketbase.api.auth

import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

data class OAuth2AuthResponse<T>(
    val token: String,
    val record: RecordModel<T>,
    val meta: OAuth2Meta,
)

@Serializable
data class OAuth2Meta(
    val isNew: Boolean = false,
    val id: String = "",
    val name: String = "",
    val username: String = "",
    val email: String = "",
    @SerialName("avatarURL") val avatarUrl: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiry: String = "",
    val rawUser: JsonObject? = null,
)
