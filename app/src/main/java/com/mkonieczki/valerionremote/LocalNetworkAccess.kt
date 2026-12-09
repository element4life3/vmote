package com.mkonieczki.valerionremote

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Android 17 (API 37) and up let an app that targets 37 onto the local network only with the
 * ACCESS_LOCAL_NETWORK permission. Everything VMote does is on the local network, and without the
 * permission a connect just times out, so LocalNetworkGate asks before anything else is shown and
 * the view model's first connect waits for [granted] (AndroidProjectorPlatform).
 */
object LocalNetworkAccess {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val ANDROID_17 = 37

    /** Whether VMote may use the local network. True on phones that don't ask. */
    val granted = MutableStateFlow(true)

    /** Older Android doesn't know the permission (and would report it as refused). */
    fun asked(deviceSdk: Int, targetSdk: Int): Boolean = deviceSdk >= ANDROID_17 && targetSdk >= ANDROID_17

    /** Reads the permission again: at launch, after Android's dialog, and on coming back from Settings. */
    fun refresh(context: Context) {
        granted.value = !asked(Build.VERSION.SDK_INT, context.applicationInfo.targetSdkVersion) ||
            ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED
    }
}

/** What LocalNetworkGate's main key does. */
enum class GateStep { Ask, AskAgain, OpenSettings }

/**
 * Before any refusal: ask. After one, ask again while Android would still show its dialog, and
 * send the user to Settings once it wouldn't (the other one stays on offer as the smaller button:
 * Android also reports "wouldn't" when its dialog was only dismissed).
 */
fun gateStep(refused: Boolean, canAskAgain: Boolean): GateStep = when {
    !refused -> GateStep.Ask
    canAskAgain -> GateStep.AskAgain
    else -> GateStep.OpenSettings
}
