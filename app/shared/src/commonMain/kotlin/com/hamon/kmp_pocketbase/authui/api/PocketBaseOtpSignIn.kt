package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.api.auth.otp
import com.hamon.kmp_pocketbase.authui.internal.connected.OtpSignInController
import com.hamon.kmp_pocketbase.authui.internal.connected.OtpSignInStep
import com.hamon.kmp_pocketbase.common.error.PocketBaseException
import com.hamon.kmp_pocketbase.network.pocketbase.PocketBase
import com.hamon.kmp_pocketbase.network.pocketbase.dto.AuthResponse
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

data class OtpSignInTexts(
    val emailLabel: String = "Email",
    val invalidEmail: String = "Enter a valid email",
    val sendCode: String = "Send code",
    val codeSentTo: String = "Enter the code we sent to",
    val resendCode: String = "Resend code",
    val resendIn: String = "Resend in",
    val changeEmail: String = "Change email",
    val showCode: String = "Show",
    val hideCode: String = "Hide",
)

@Composable
fun <T> PocketBaseOtpSignIn(
    pocketBase: PocketBase,
    serializer: KSerializer<T>,
    onSuccess: (AuthResponse<T>) -> Unit,
    onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    length: OtpLength = OtpLength.Eight,
    collection: String = "users",
    texts: OtpSignInTexts = OtpSignInTexts(),
) {
    val scope = rememberCoroutineScope()
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)
    val controller =
        remember(pocketBase, collection, serializer, length) {
            OtpSignInController(
                auth = { pocketBase.collection(collection).otp },
                serializer = serializer,
                scope = scope,
                length = length,
                onSuccess = { currentOnSuccess(it) },
                onError = { currentOnError(it) },
            )
        }
    OtpSignInContent(controller, length, texts, modifier)
}

@Composable
inline fun <reified T> PocketBaseOtpSignIn(
    pocketBase: PocketBase,
    noinline onSuccess: (AuthResponse<T>) -> Unit,
    noinline onError: (PocketBaseException) -> Unit,
    modifier: Modifier = Modifier,
    length: OtpLength = OtpLength.Eight,
    collection: String = "users",
    texts: OtpSignInTexts = OtpSignInTexts(),
) = PocketBaseOtpSignIn(pocketBase, serializer<T>(), onSuccess, onError, modifier, length, collection, texts)

@Composable
internal fun OtpSignInContent(
    controller: OtpSignInController<*>,
    length: OtpLength,
    texts: OtpSignInTexts,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        when (val step = controller.step) {
            OtpSignInStep.EnterEmail -> EmailStep(controller, texts)
            is OtpSignInStep.EnterCode -> CodeStep(controller, step, length, texts)
        }
    }
}

@Composable
private fun EmailStep(
    controller: OtpSignInController<*>,
    texts: OtpSignInTexts,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = controller.email,
            onValueChange = controller::onEmailChange,
            label = { Text(texts.emailLabel) },
            isError = controller.isEmailInvalid,
            supportingText = if (controller.isEmailInvalid) ({ Text(texts.invalidEmail) }) else null,
            singleLine = true,
            enabled = !controller.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { controller.sendCode() }),
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress },
        )
        Button(
            onClick = controller::sendCode,
            enabled = !controller.isLoading,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (controller.isLoading) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                Text(texts.sendCode)
            }
        }
        OtpErrorMessage(controller.errorMessage)
    }
}

@Composable
private fun CodeStep(
    controller: OtpSignInController<*>,
    step: OtpSignInStep.EnterCode,
    length: OtpLength,
    texts: OtpSignInTexts,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("${texts.codeSentTo} ${step.email}", style = MaterialTheme.typography.bodyMedium)
        OtpCodeInput(
            code = controller.code,
            onCodeChange = controller::onCodeChange,
            onComplete = controller::verify,
            length = length,
            isError = controller.isCodeError,
            enabled = !controller.isLoading,
            masked = controller.masked,
        )
        OtpErrorMessage(controller.errorMessage)
        if (controller.isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = controller::toggleMasked) {
                Text(if (controller.masked) texts.showCode else texts.hideCode)
            }
            TextButton(
                onClick = controller::resend,
                enabled = controller.resendSecondsLeft == 0 && !controller.isLoading,
            ) {
                Text(
                    if (controller.resendSecondsLeft > 0) {
                        "${texts.resendIn} ${controller.resendSecondsLeft}s"
                    } else {
                        texts.resendCode
                    },
                )
            }
        }
        TextButton(onClick = controller::changeEmail, enabled = !controller.isLoading) {
            Text(texts.changeEmail)
        }
    }
}

@Composable
private fun OtpErrorMessage(message: String?) {
    if (message != null) {
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}
