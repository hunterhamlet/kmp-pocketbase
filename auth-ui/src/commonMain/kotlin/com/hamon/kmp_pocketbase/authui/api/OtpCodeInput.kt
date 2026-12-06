package com.hamon.kmp_pocketbase.authui.api

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.internal.otpCellText
import com.hamon.kmp_pocketbase.authui.internal.sanitizeOtpInput
import com.hamon.kmp_pocketbase.authui.internal.shouldNotifyOtpComplete

enum class OtpLength(
    val digits: Int,
) {
    Eight(8),
    Six(6),
}

@Composable
fun OtpCodeInput(
    code: String,
    onCodeChange: (String) -> Unit,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: OtpLength = OtpLength.Eight,
    isError: Boolean = false,
    enabled: Boolean = true,
    masked: Boolean = false,
) {
    BasicTextField(
        value = TextFieldValue(code, selection = TextRange(code.length)),
        onValueChange = { value ->
            val sanitized = sanitizeOtpInput(value.text, length.digits)
            if (sanitized != code) {
                onCodeChange(sanitized)
                if (shouldNotifyOtpComplete(code, sanitized, length.digits)) onComplete(sanitized)
            }
        },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        modifier = modifier.semantics { contentType = ContentType.SmsOtpCode },
        decorationBox = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                repeat(length.digits) { index ->
                    OtpCell(
                        text = otpCellText(code, index, masked),
                        isFocused = enabled && index == code.length.coerceAtMost(length.digits - 1),
                        isError = isError,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

@Composable
private fun OtpCell(
    text: String,
    isFocused: Boolean,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val borderColor =
        when {
            isError -> colors.error
            isFocused -> colors.primary
            else -> colors.outline
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .height(56.dp)
                .border(if (isFocused || isError) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            color = if (isError) colors.error else colors.onSurface,
        )
    }
}
