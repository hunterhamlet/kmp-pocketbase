package com.hamon.kmp_pocketbase.internal.http

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject

internal class PocketBaseRequests(
    private val client: HttpClient,
    private val responses: PocketBaseResponses,
) {
    suspend fun getJson(url: String): JsonObject =
        pocketBaseCall {
            responses.readJson(client.get(url))
        }

    suspend fun postJson(
        url: String,
        payload: JsonObject,
        loggedPayload: JsonObject = payload,
    ): JsonObject =
        pocketBaseCall {
            val response =
                client.post(url) {
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
            responses.readJson(response, loggedPayload.toString())
        }
}
