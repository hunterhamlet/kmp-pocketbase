package com.hamon.kmp_pocketbase.internal.module

import com.hamon.kmp_pocketbase.api.module.InternalPocketBaseApi
import com.hamon.kmp_pocketbase.api.module.PocketBaseHttp
import com.hamon.kmp_pocketbase.api.module.PocketBaseModuleContext
import com.hamon.kmp_pocketbase.api.module.PocketBaseRealtime
import com.hamon.kmp_pocketbase.network.pocketbase.AuthStore
import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel

@OptIn(InternalPocketBaseApi::class)
internal class RecordServiceModuleContext(
    override val baseUrl: String,
    override val collectionName: String,
    override val http: PocketBaseHttp,
    override val realtime: PocketBaseRealtime,
    private val authStore: AuthStore,
) : PocketBaseModuleContext {
    override val collectionUrl: String get() = "$baseUrl/api/collections/$collectionName"

    override suspend fun saveAuth(
        token: String,
        record: RecordModel<*>,
    ) {
        authStore.save(token, record)
    }
}
