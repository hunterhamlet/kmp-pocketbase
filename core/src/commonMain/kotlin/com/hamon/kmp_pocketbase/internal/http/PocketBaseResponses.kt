package com.hamon.kmp_pocketbase.internal.http

import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLog
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseLogLevel
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import kotlinx.serialization.json.JsonObject

internal class PocketBaseResponses(
    private val log: PocketBaseLog,
    private val collectionName: String,
    private val tokenProvider: () -> String?,
) {
    suspend fun readJson(
        response: HttpResponse,
        requestBody: String? = null,
    ): JsonObject {
        val text = read(response, requestBody)
        return text.toJsonObjectOrNull() ?: error("Invalid JSON response from ${response.call.request.url}")
    }

    suspend fun readEmpty(response: HttpResponse) {
        read(response, requestBody = null)
    }

    private suspend fun read(
        response: HttpResponse,
        requestBody: String?,
    ): String {
        val text = response.bodyAsText()
        logResponse(response, requestBody, text)
        response.throwIfError(text)
        return text
    }

    private fun logResponse(
        response: HttpResponse,
        requestBody: String?,
        responseBody: String,
    ) {
        if (!log.isEnabled()) return
        log.log(
            url =
                response.call.request.url
                    .toString(),
            collection = collectionName,
            token = tokenProvider(),
            requestHeaders =
                response.call.request.headers
                    .toLogMap(),
            requestBody = requestBody,
            status = "${response.status.value} ${response.status.description}",
            responseHeaders = response.headers.toLogMap(),
            responseBody = responseBody.ifEmpty { "(empty)" },
        )
    }

    private fun Headers.toLogMap(): Map<String, String>? =
        if (log.level >= PocketBaseLogLevel.HEADERS) {
            entries().associate { entry -> entry.key to entry.value.joinToString(", ") }
        } else {
            null
        }
}
