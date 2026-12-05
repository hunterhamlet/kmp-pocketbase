package com.hamon.kmp_pocketbase.internal.http

import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class PocketBaseErrorsTest {
    @Test
    fun toPocketBaseExceptionReturnsSameInstance() {
        val original = PocketBaseException(404, "Not found")
        assertSame(original, original.toPocketBaseException())
    }

    @Test
    fun toPocketBaseExceptionFindsNestedPocketBaseException() {
        val original = PocketBaseException(403, "Forbidden")
        val wrapped = IllegalStateException("outer", IllegalStateException("inner", original))
        assertSame(original, wrapped.toPocketBaseException())
    }

    @Test
    fun toPocketBaseExceptionWrapsOtherErrorsWithStatusZero() {
        val result = IllegalArgumentException("boom").toPocketBaseException()
        assertEquals(0, result.status)
        assertEquals("boom", result.message)
    }
}
