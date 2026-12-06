package com.hamon.kmp_pocketbase.authui.api

actual val isApplePlatform: Boolean =
    System.getProperty("os.name").orEmpty().startsWith("Mac", ignoreCase = true)
