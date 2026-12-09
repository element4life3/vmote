package com.mkonieczki.valerionremote.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mkonieczki.valerionremote.GateStep
import com.mkonieczki.valerionremote.LocalNetworkAccess
import com.mkonieczki.valerionremote.gateStep
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.focusRing

/**
 * Shows [content] once VMote may use the local network (see LocalNetworkAccess); until then, one
 * screen that says why and brings up Android's question. Phones that don't ask go straight through.
 */
@Composable
fun LocalNetworkGate(content: @Composable () -> Unit) {
    val granted by LocalNetworkAccess.granted.collectAsState()
    if (granted) {
        content()
        return
    }
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    var canAskAgain by rememberSaveable { mutableStateOf(true) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        LocalNetworkAccess.refresh(context)
        if (!ok) {
            refused = true
            canAskAgain = context.findActivity()
                ?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, LocalNetworkAccess.PERMISSION) } == true
        }
    }
    // Allowed in Settings meanwhile.
    LifecycleResumeEffect(Unit) {
        LocalNetworkAccess.refresh(context)
        onPauseOrDispose {}
    }
    val ask = { launcher.launch(LocalNetworkAccess.PERMISSION) }
    val openSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
    val step = gateStep(refused, canAskAgain)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(modifier = Modifier.widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProjectorGlyph(size = 112.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                if (refused) "VMote needs your network" else "Allow VMote on your network",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                if (refused) {
                    "Without this permission VMote can't find or control your projector. " +
                        "In Settings, open Permissions, then Nearby devices, and choose Allow."
                } else {
                    "VMote finds and controls your projector over your home network. Android will ask you to allow that next."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(28.dp))
            RubberKey(
                onClick = if (step == GateStep.OpenSettings) openSettings else ask,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(16.dp),
                tone = KeyTone.Power,
            ) {
                Text(
                    when (step) {
                        GateStep.Ask -> "Continue"
                        GateStep.AskAgain -> "Ask again"
                        GateStep.OpenSettings -> "Open Settings"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (refused) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = if (step == GateStep.OpenSettings) ask else openSettings,
                    modifier = Modifier.focusRing(CircleShape),
                ) {
                    Text(
                        if (step == GateStep.OpenSettings) "Ask again" else "Open Settings",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
