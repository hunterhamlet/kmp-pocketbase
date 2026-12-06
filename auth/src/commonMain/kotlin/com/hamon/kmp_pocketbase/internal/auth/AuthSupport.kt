package com.hamon.kmp_pocketbase.internal.auth

import kotlinx.serialization.json.Json

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.BINARY)
internal annotation class Generated

internal val authJson = Json { ignoreUnknownKeys = true }

internal const val NO_RESPONSE_STATUS = 0
