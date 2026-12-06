package com.hamon.kmp_pocketbase.internal.http

import com.hamon.kmp_pocketbase.api.module.InternalPocketBaseApi
import com.hamon.kmp_pocketbase.api.module.PocketBaseHttp
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject

@OptIn(InternalPocketBaseApi::class)
internal class PocketBaseRequests(
    private val client: HttpClient,
    private val responses: PocketBaseResponses,
) : PocketBaseHttp {
    override suspend fun getJson(url: String): JsonObject =
        pocketBaseCall {
            responses.readJson(client.get(url))
        }

    override suspend fun postJson(
        url: String,
        payload: JsonObject,
        loggedPayload: JsonObject,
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
