package com.hamon.kmp_pocketbase.api.module

@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "This API is meant for kmp-pocketbase modules (auth, auth-ui...). Apps should not use it directly.",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class InternalPocketBaseApi
