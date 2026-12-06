package com.hamon.kmp_pocketbase.authui.internal

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.api.auth.OtpAuth
import com.hamon.kmp_pocketbase.api.auth.OtpRequest
import com.hamon.kmp_pocketbase.authui.api.OtpLength
import com.hamon.kmp_pocketbase.authui.api.OtpSignInContent
import com.hamon.kmp_pocketbase.authui.api.OtpSignInTexts
import com.hamon.kmp_pocketbase.authui.internal.connected.OtpSignInController
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBaseResult
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.coroutines.delay
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer

private object PreviewOtpAuth : OtpAuth {
    override suspend fun requestOtp(email: String): OtpRequest = OtpRequest("preview")

    override suspend fun tryRequestOtp(email: String): PocketBaseResult<OtpRequest> =
        PocketBaseResult.Success(OtpRequest("preview"))

    override suspend fun <T> authWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): AuthResponse<T> = throw PocketBaseException(400, "Invalid or expired OTP")

    override suspend fun <T> tryAuthWithOtp(
        otpId: String,
        password: String,
        serializer: KSerializer<T>,
    ): PocketBaseResult<AuthResponse<T>> = PocketBaseResult.Failure(PocketBaseException(400, "Invalid or expired OTP"))
}

private suspend fun OtpSignInController<*>.awaitIdle() {
    while (isLoading) delay(PREVIEW_POLL_MS)
}

private const val PREVIEW_POLL_MS = 10L

@Composable
private fun OtpSignInPreviewFrame(setup: suspend OtpSignInController<String>.() -> Unit) {
    val scope = rememberCoroutineScope()
    val controller =
        remember {
            OtpSignInController(
                auth = { PreviewOtpAuth },
                serializer = String.serializer(),
                scope = scope,
                length = OtpLength.Eight,
                onSuccess = {},
                onError = {},
            )
        }
    LaunchedEffect(controller) { controller.setup() }
    MaterialTheme {
        Surface {
            OtpSignInContent(
                controller = controller,
                length = OtpLength.Eight,
                texts = OtpSignInTexts(),
                modifier = Modifier.width(360.dp).padding(16.dp),
            )
        }
    }
}

@Preview
@Composable
internal fun OtpSignInEmailStepPreview() {
    OtpSignInPreviewFrame { onEmailChange("ana@example.com") }
}

@Preview
@Composable
internal fun OtpSignInInvalidEmailPreview() {
    OtpSignInPreviewFrame {
        onEmailChange("ana@")
        sendCode()
    }
}

@Preview
@Composable
internal fun OtpSignInCodeStepPreview() {
    OtpSignInPreviewFrame {
        onEmailChange("ana@example.com")
        sendCode()
    }
}

@Preview
@Composable
internal fun OtpSignInMaskedCodePreview() {
    OtpSignInPreviewFrame {
        onEmailChange("ana@example.com")
        sendCode()
        awaitIdle()
        toggleMasked()
        onCodeChange("1234")
    }
}

@Preview
@Composable
internal fun OtpSignInWrongCodePreview() {
    OtpSignInPreviewFrame {
        onEmailChange("ana@example.com")
        sendCode()
        awaitIdle()
        verify("00000000")
    }
}
