package com.hamon.kmp_pocketbase.authui.internal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import com.hamon.kmp_pocketbase.authui.internal.launcher.BaseAuthUiLauncher
import com.hamon.kmp_pocketbase.authui.internal.launcher.LaunchSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SHEET_HEIGHT_RATIO = 0.85f

internal class CustomTabOAuth2Launcher(
    private val activity: Activity,
) : BaseAuthUiLauncher() {
    var resultLauncher: ActivityResultLauncher<Intent>? = null
    private var activeSession: LaunchSession? = null
    private var hostPausedSinceOpen = false

    override suspend fun show(
        url: String,
        session: LaunchSession,
    ) = withContext(Dispatchers.Main) {
        val launcher = checkNotNull(resultLauncher) { "OAuth2 launcher is not attached to the composition" }
        val sheetHeight = (activity.resources.displayMetrics.heightPixels * SHEET_HEIGHT_RATIO).toInt()
        val intent =
            CustomTabsIntent
                .Builder()
                .setInitialActivityHeightPx(sheetHeight)
                .build()
                .intent
                .apply { data = Uri.parse(url) }
        activeSession = session
        hostPausedSinceOpen = false
        launcher.launch(intent)
    }

    override fun hide() {
        if (!hostPausedSinceOpen) return
        activity.startActivity(
            Intent(activity, activity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
    }

    fun onTabResult() {
        activeSession?.onUserDismissed()
    }

    fun onHostLifecycleEvent(event: Lifecycle.Event) {
        val session = activeSession ?: return
        when (event) {
            Lifecycle.Event.ON_PAUSE -> hostPausedSinceOpen = true
            Lifecycle.Event.ON_RESUME -> if (hostPausedSinceOpen) session.onUserDismissed()
            else -> Unit
        }
    }
}

@Composable
internal fun rememberCustomTabOAuth2Launcher(): AuthUiOAuth2Launcher {
    val activity = LocalContext.current.findActivity()
    val launcher = remember(activity) { CustomTabOAuth2Launcher(activity) }
    val resultLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            launcher.onTabResult()
        }
    SideEffect { launcher.resultLauncher = resultLauncher }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, launcher) {
        val observer = LifecycleEventObserver { _, event -> launcher.onHostLifecycleEvent(event) }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return launcher
}

private tailrec fun Context.findActivity(): Activity =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> error("OAuth2 launcher requires an Activity context")
    }
