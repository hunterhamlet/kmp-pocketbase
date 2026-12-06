package com.hamon.kmp_pocketbase.api.auth

import com.hamon.kmp_pocketbase.internal.auth.OAuth2AuthService
import com.hamon.kmp_pocketbase.internal.auth.OtpAuthService
import com.hamon.kmp_pocketbase.internal.auth.RealtimeOAuth2RedirectListener
import com.hamon.kmp_pocketbase.network.pocketbase.RecordService

val RecordService.otp: OtpAuth
    get() = OtpAuthService(moduleContext)

val RecordService.oauth2: OAuth2Auth
    get() = OAuth2AuthService(moduleContext, RealtimeOAuth2RedirectListener(moduleContext.realtime))
