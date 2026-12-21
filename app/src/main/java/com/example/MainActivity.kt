package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.IntentCompat
import com.example.navigation.KrasPdfAppRoot
import com.example.presentation.workspace.WorkspaceViewModel
import com.example.ui.theme.KrasPdfTheme

class MainActivity : ComponentActivity() {

    private var incomingPdfUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        val appContainer = (application as KrasPdfApplication).appContainer

        setContent {
            val workspaceViewModel: WorkspaceViewModel = viewModel(
                factory = WorkspaceViewModel.factory(
                    repository = appContainer.documentRepository,
                    preferencesRepository = appContainer.preferencesRepository
                )
            )
            val uiState by workspaceViewModel.uiState.collectAsStateWithLifecycle()

            KrasPdfTheme(
                themePreference = uiState.preferences.theme,
                languagePreference = uiState.preferences.language
            ) {
                KrasPdfAppRoot(
                    appContainer = appContainer,
                    incomingPdfUri = incomingPdfUri,
                    onIncomingUriHandled = { incomingPdfUri = null },
                    workspaceViewModel = workspaceViewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    incomingPdfUri = uri
                }
            }
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                if (streamUri != null) {
                    incomingPdfUri = streamUri
                }
            }
        }
    }
}
