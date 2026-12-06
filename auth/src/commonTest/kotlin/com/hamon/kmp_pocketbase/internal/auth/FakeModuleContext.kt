package com.hamon.kmp_pocketbase.internal.auth

import com.hamon.kmp_pocketbase.api.module.PocketBaseHttp
import com.hamon.kmp_pocketbase.api.module.PocketBaseModuleContext
import com.hamon.kmp_pocketbase.api.module.PocketBaseRealtime
import com.hamon.kmp_pocketbase.api.module.RealtimeTopicMessage
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

internal data class RecordedPost(
    val url: String,
    val payload: JsonObject,
    val loggedPayload: JsonObject,
)

internal class FakeHttp : PocketBaseHttp {
    val responses = mutableMapOf<String, () -> JsonObject>()
    val posts = mutableListOf<RecordedPost>()
    val gets = mutableListOf<String>()

    fun respond(
        path: String,
        json: String,
    ) {
        responses[path] = { Json.parseToJsonElement(json).jsonObject }
    }

    fun fail(
        path: String,
        status: Int,
        message: String,
    ) {
        responses[path] = { throw PocketBaseException(status, message) }
    }

    private fun handle(url: String): JsonObject {
        val path = responses.keys.firstOrNull { url.endsWith(it) } ?: error("unexpected request $url")
        return responses.getValue(path)()
    }

    override suspend fun getJson(url: String): JsonObject {
        gets += url
        return handle(url)
    }

    override suspend fun postJson(
        url: String,
        payload: JsonObject,
        loggedPayload: JsonObject,
    ): JsonObject {
        posts += RecordedPost(url, payload, loggedPayload)
        return handle(url)
    }
}

internal class FakeRealtime(
    private val clientId: String = "client1",
    private val data: String = "{}",
) : PocketBaseRealtime {
    var topic: String? = null

    override suspend fun awaitMessage(
        topic: String,
        onConnected: suspend (clientId: String) -> Unit,
    ): RealtimeTopicMessage {
        this.topic = topic
        onConnected(clientId)
        return RealtimeTopicMessage(clientId, data)
    }
}

internal class FakeModuleContext(
    override val http: FakeHttp = FakeHttp(),
    override val realtime: PocketBaseRealtime = FakeRealtime(),
) : PocketBaseModuleContext {
    override val baseUrl = "https://test.pocketbase.io"
    override val collectionName = "users"
    override val collectionUrl = "$baseUrl/api/collections/users"
    var savedToken: String? = null
    var savedRecord: RecordModel<*>? = null

    override suspend fun saveAuth(
        token: String,
        record: RecordModel<*>,
    ) {
        savedToken = token
        savedRecord = record
    }
}
