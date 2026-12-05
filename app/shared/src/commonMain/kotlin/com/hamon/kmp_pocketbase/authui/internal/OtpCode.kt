package com.hamon.kmp_pocketbase.authui.internal

internal fun sanitizeOtpInput(
    raw: String,
    length: Int,
): String = raw.filter { it.isDigit() }.take(length)

internal fun isOtpComplete(
    code: String,
    length: Int,
): Boolean = code.length == length && code.all { it.isDigit() }

internal fun shouldNotifyOtpComplete(
    previous: String,
    current: String,
    length: Int,
): Boolean = current != previous && isOtpComplete(current, length)
