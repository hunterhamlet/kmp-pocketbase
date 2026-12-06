package com.hamon.kmp_pocketbase.api.module

import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import kotlinx.serialization.json.JsonObject

@InternalPocketBaseApi
interface PocketBaseModuleContext {
    val baseUrl: String
    val collectionName: String
    val collectionUrl: String
    val http: PocketBaseHttp
    val realtime: PocketBaseRealtime

    suspend fun saveAuth(
        token: String,
        record: RecordModel<*>,
    )
}

@InternalPocketBaseApi
interface PocketBaseHttp {
    suspend fun getJson(url: String): JsonObject

    suspend fun postJson(
        url: String,
        payload: JsonObject,
        loggedPayload: JsonObject = payload,
    ): JsonObject
}

@InternalPocketBaseApi
data class RealtimeTopicMessage(
    val clientId: String,
    val data: String,
)

@InternalPocketBaseApi
interface PocketBaseRealtime {
    suspend fun awaitMessage(
        topic: String,
        onConnected: suspend (clientId: String) -> Unit,
    ): RealtimeTopicMessage
}
