package com.hamon.kmp_pocketbase.api.module

import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.RecordModel
import com.hamon.kmp_pocketbase.network.pocketbase.dto.toRecordModel
import com.hamon.kmp_pocketbase.network.pocketbase.safeSuspend
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import com.hamon.kmp_pocketbase.internal.http.pocketBaseCall as internalPocketBaseCall

@InternalPocketBaseApi
suspend fun <T> pocketBaseCall(block: suspend () -> T): T = internalPocketBaseCall { block() }

@InternalPocketBaseApi
suspend fun <T> pocketBaseResultOf(block: suspend () -> T): PocketBaseResult<T> = safeSuspend(block)

@InternalPocketBaseApi
fun <T> JsonObject.decodeRecord(serializer: KSerializer<T>): RecordModel<T> = toRecordModel(serializer)
