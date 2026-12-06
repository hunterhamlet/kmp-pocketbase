package com.hamon.kmp_pocketbase.api.auth

interface OAuth2Launcher {
    suspend fun open(url: String)

    suspend fun awaitDismissed()

    fun close()
}
