package com.mkonieczki.valerionremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.mkonieczki.valerionremote.ui.ConnectionUiState
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.ui.DiscoveryScreen
import com.mkonieczki.valerionremote.ui.theme.ValerionRemoteTheme

class MainActivity : ComponentActivity() {
    private val connectionViewModel: ConnectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ValerionRemoteTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val uiState by connectionViewModel.uiState.collectAsState()
                    when (val state = uiState) {
                        is ConnectionUiState.Connected -> Text("Connected to ${state.ipAddress} — tabs come in a later task")
                        else -> DiscoveryScreen(connectionViewModel, uiState)
                    }
                }
            }
        }
    }
}
