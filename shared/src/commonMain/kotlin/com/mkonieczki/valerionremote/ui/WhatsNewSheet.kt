package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote

/**
 * The What's new sheet (see WhatsNew.kt): one box per feature, then Not now and Show me, or just
 * Got it when no feature has a place in Settings to show.
 */
@Composable
fun WhatsNewSheet(release: WhatsNewRelease, onDismiss: () -> Unit, onShowMe: () -> Unit) {
    val colors = VMote.colors
    SetupSheet(onDismiss = onDismiss) {
        Text("What's new in VMote ${release.versionName}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        release.features.forEach { feature ->
            RecessedPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LocalPlatformUi.current.whatsNewIcon(feature.icon), contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(feature.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(feature.body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        if (release.showMeSpot != null) {
            SheetKeys(
                dismissLabel = "Not now",
                onDismiss = onDismiss,
                confirmLabel = "Show me",
                confirmEnabled = true,
                onConfirm = onShowMe,
            )
        } else {
            RubberKey(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), tone = KeyTone.Power) {
                Text("Got it", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}
