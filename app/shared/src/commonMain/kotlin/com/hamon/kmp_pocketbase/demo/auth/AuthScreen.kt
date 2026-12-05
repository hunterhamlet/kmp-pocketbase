package com.hamon.kmp_pocketbase.demo.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamon.kmp_pocketbase.authui.api.AppleButtonStyle
import com.hamon.kmp_pocketbase.authui.api.AppleButtonText
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonStyle
import com.hamon.kmp_pocketbase.authui.api.GoogleButtonText
import com.hamon.kmp_pocketbase.authui.api.OtpSignInTexts
import com.hamon.kmp_pocketbase.authui.api.PocketBaseAppleSignInButton
import com.hamon.kmp_pocketbase.authui.api.PocketBaseGoogleSignInButton
import com.hamon.kmp_pocketbase.authui.api.PocketBaseOtpSignIn
import com.hamon.kmp_pocketbase.authui.api.isApplePlatform
import com.hamon.kmp_pocketbase.demo.PocketBaseProvider
import com.hamon.kmp_pocketbase.generated.UsersRecord

private val spanishOtpTexts =
    OtpSignInTexts(
        emailLabel = "Correo",
        invalidEmail = "Ingresa un correo válido",
        sendCode = "Enviar código",
        codeSentTo = "Ingresa el código que enviamos a",
        resendCode = "Reenviar código",
        resendIn = "Reenviar en",
        changeEmail = "Cambiar correo",
        showCode = "Mostrar",
        hideCode = "Ocultar",
    )

private val authTabs = listOf("Login", "Register", "Código")

@Composable
internal fun AuthScreen(onAuthenticate: () -> Unit) {
    val pb = PocketBaseProvider.instance
    val vm = viewModel { AuthViewModel(PocketBaseAuthRepository(pb)) }
    var tabIndex by remember { mutableIntStateOf(0) }
    val currentOnAuthenticate by rememberUpdatedState(onAuthenticate)

    LaunchedEffect(vm.uiState) {
        if (vm.uiState is AuthUiState.Success) {
            currentOnAuthenticate()
            vm.resetState()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
    ) {
        Text("KMP PocketBase Demo", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        PocketBaseGoogleSignInButton<UsersRecord>(
            pocketBase = pb,
            onSuccess = { vm.onExternalSignIn() },
            onError = vm::onExternalSignInError,
            style = GoogleButtonStyle(text = GoogleButtonText.Continue),
            modifier = Modifier.fillMaxWidth(),
        )
        if (isApplePlatform) {
            PocketBaseAppleSignInButton<UsersRecord>(
                pocketBase = pb,
                onSuccess = { vm.onExternalSignIn() },
                onError = vm::onExternalSignInError,
                style = AppleButtonStyle(text = AppleButtonText.Continue),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OrDivider()

        PrimaryTabRow(selectedTabIndex = tabIndex) {
            authTabs.forEachIndexed { index, title ->
                Tab(selected = tabIndex == index, onClick = { tabIndex = index }, text = { Text(title) })
            }
        }

        when (tabIndex) {
            0 -> LoginForm(vm)
            1 -> RegisterForm(vm)
            else ->
                PocketBaseOtpSignIn<UsersRecord>(
                    pocketBase = pb,
                    onSuccess = { vm.onExternalSignIn() },
                    onError = {},
                    texts = spanishOtpTexts,
                )
        }

        val state = vm.uiState
        if (state is AuthUiState.Error) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun OrDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text("o", style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LoginForm(vm: AuthViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = vm.email,
            onValueChange = { vm.email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = vm.password,
            onValueChange = { vm.password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        if (vm.uiState is AuthUiState.Loading) {
            CircularProgressIndicator()
        } else {
            Button(onClick = vm::login, modifier = Modifier.fillMaxWidth()) {
                Text("Login")
            }
            TextButton(onClick = vm::refresh) {
                Text("Refresh token")
            }
        }
    }
}

@Composable
private fun RegisterForm(vm: AuthViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = vm.name,
            onValueChange = { vm.name = it },
            label = { Text("Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = vm.email,
            onValueChange = { vm.email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedTextField(
            value = vm.password,
            onValueChange = { vm.password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        if (vm.uiState is AuthUiState.Loading) {
            CircularProgressIndicator()
        } else {
            Button(onClick = vm::register, modifier = Modifier.fillMaxWidth()) {
                Text("Register")
            }
        }
    }
}
