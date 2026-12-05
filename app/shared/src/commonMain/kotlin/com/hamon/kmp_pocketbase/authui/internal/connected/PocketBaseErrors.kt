package com.hamon.kmp_pocketbase.authui.internal.connected

import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult

internal fun PocketBaseResult.Failure.asPocketBaseException(): PocketBaseException =
    exception as? PocketBaseException
        ?: PocketBaseException(status = 0, message = exception.message ?: "Unknown error", cause = exception)
