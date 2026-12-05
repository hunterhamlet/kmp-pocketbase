package com.hamon.kmp_pocketbase.common.error

import kotlinx.serialization.json.JsonObject

class PocketBaseException(
    val status: Int,
    override val message: String,
    val data: JsonObject? = null,
    override val cause: Throwable? = null,
    val isCancelled: Boolean = false,
) : Exception(message, cause)
