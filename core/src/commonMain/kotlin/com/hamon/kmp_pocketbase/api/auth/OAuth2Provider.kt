package com.hamon.kmp_pocketbase.api.auth

import kotlin.jvm.JvmInline

@JvmInline
value class OAuth2Provider(
    val name: String,
) {
    companion object {
        val GOOGLE = OAuth2Provider("google")
        val APPLE = OAuth2Provider("apple")
    }
}
