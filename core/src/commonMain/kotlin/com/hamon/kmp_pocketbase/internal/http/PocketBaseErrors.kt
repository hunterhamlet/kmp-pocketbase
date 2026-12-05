package com.hamon.kmp_pocketbase.internal.http

import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.pocketBaseJson
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal const val NO_RESPONSE_STATUS = 0

@Suppress("TooGenericExceptionCaught")
internal suspend inline fun <T> pocketBaseCall(block: () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw e.toPocketBaseException()
    }

internal fun Throwable.toPocketBaseException(): PocketBaseException =
    generateSequence(this) { it.cause }.filterIsInstance<PocketBaseException>().firstOrNull()
        ?: PocketBaseException(
            status = NO_RESPONSE_STATUS,
            message = message ?: this::class.simpleName ?: "Unknown error",
            cause = this,
        )

internal suspend fun HttpResponse.throwIfError() {
    if (!status.isSuccess()) throwIfError(bodyAsText())
}

internal fun HttpResponse.throwIfError(body: String) {
    if (status.isSuccess()) return
    val json = body.toJsonObjectOrNull()
    throw PocketBaseException(
        status = status.value,
        message = json?.get("message")?.jsonPrimitive?.contentOrNull ?: body.ifBlank { status.description },
        data = json?.get("data") as? JsonObject,
    )
}

internal fun String.toJsonObjectOrNull(): JsonObject? =
    runCatching { pocketBaseJson.parseToJsonElement(this).jsonObject }.getOrNull()
