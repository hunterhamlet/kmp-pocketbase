package com.hamon.kmp_pocketbase.authui.internal.connected

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hamon.kmp_pocketbase.api.auth.OtpAuth
import com.hamon.kmp_pocketbase.authui.api.OtpLength
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal val DEFAULT_OTP_RESEND_COOLDOWN: Duration = 30.seconds

internal sealed interface OtpSignInStep {
    data object EnterEmail : OtpSignInStep

    data class EnterCode(
        val email: String,
        val otpId: String,
    ) : OtpSignInStep
}

@Suppress("TooManyFunctions")
internal class OtpSignInController<T>(
    private val auth: () -> OtpAuth,
    private val serializer: KSerializer<T>,
    private val scope: CoroutineScope,
    private val length: OtpLength,
    private val onSuccess: (AuthResponse<T>) -> Unit,
    private val onError: (PocketBaseException) -> Unit,
    private val resendCooldown: Duration = DEFAULT_OTP_RESEND_COOLDOWN,
) {
    var step: OtpSignInStep by mutableStateOf(OtpSignInStep.EnterEmail)
        private set
    var email by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage: String? by mutableStateOf(null)
        private set
    var isCodeError by mutableStateOf(false)
        private set
    var isEmailInvalid by mutableStateOf(false)
        private set
    var resendSecondsLeft by mutableIntStateOf(0)
        private set
    var masked by mutableStateOf(false)
        private set

    private var cooldownJob: Job? = null

    fun onEmailChange(value: String) {
        email = value.trim()
        isEmailInvalid = false
        errorMessage = null
    }

    fun sendCode() {
        if (isLoading) return
        if (!isValidEmail(email)) {
            isEmailInvalid = true
            return
        }
        requestCode(email)
    }

    fun onCodeChange(value: String) {
        code = value
        isCodeError = false
        errorMessage = null
    }

    fun verify(completeCode: String) {
        val current = step as? OtpSignInStep.EnterCode ?: return
        if (isLoading || completeCode.length != length.digits) return
        isLoading = true
        scope.launch {
            val result =
                try {
                    auth().tryAuthWithOtp(current.otpId, completeCode, serializer)
                } finally {
                    isLoading = false
                }
            when (result) {
                is PocketBaseResult.Success -> onSuccess(result.data)
                is PocketBaseResult.Failure -> {
                    val error = result.asPocketBaseException()
                    code = ""
                    isCodeError = true
                    errorMessage = error.message
                    onError(error)
                }
            }
        }
    }

    fun resend() {
        val current = step as? OtpSignInStep.EnterCode ?: return
        if (resendSecondsLeft > 0) return
        requestCode(current.email)
    }

    fun changeEmail() {
        cooldownJob?.cancel()
        resendSecondsLeft = 0
        step = OtpSignInStep.EnterEmail
        code = ""
        isCodeError = false
        errorMessage = null
    }

    fun toggleMasked() {
        masked = !masked
    }

    private fun requestCode(targetEmail: String) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        scope.launch {
            val result =
                try {
                    auth().tryRequestOtp(targetEmail)
                } finally {
                    isLoading = false
                }
            when (result) {
                is PocketBaseResult.Success -> {
                    step = OtpSignInStep.EnterCode(targetEmail, result.data.otpId)
                    code = ""
                    isCodeError = false
                    startCooldown()
                }
                is PocketBaseResult.Failure -> {
                    val error = result.asPocketBaseException()
                    errorMessage = error.message
                    onError(error)
                }
            }
        }
    }

    private fun startCooldown() {
        cooldownJob?.cancel()
        resendSecondsLeft = resendCooldown.inWholeSeconds.toInt()
        cooldownJob =
            scope.launch {
                while (resendSecondsLeft > 0) {
                    delay(1.seconds)
                    resendSecondsLeft -= 1
                }
            }
    }
}

internal fun isValidEmail(value: String): Boolean {
    val at = value.indexOf('@')
    return at > 0 && value.indexOf('.', startIndex = at) > at + 1 && !value.endsWith(".") && ' ' !in value
}
