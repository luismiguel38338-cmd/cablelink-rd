package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.CableLinkRoot
import com.example.ui.theme.CableLinkTheme
import com.example.ui.viewmodel.MainViewModel

/**
 * Actividad principal de CABLELINK RD (LM Produce).
 * Configura modo Edge-to-Edge, mantiene la pantalla activa al transferir
 * y solicita POST_NOTIFICATIONS en Android 13+ para notificaciones de servicio.
 */
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            val transferState by mainViewModel.transferState.collectAsStateWithLifecycle()
            val screenShareState by mainViewModel.screenShareState.collectAsStateWithLifecycle()

            val notifLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* Las notificaciones de servicio continúan funcionando según permiso */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            // Mantener pantalla encendida durante transferencia o pantalla compartida si el usuario lo activó
            val keepAwake = settings.keepScreenOn &&
                (transferState.isActive || screenShareState.isSharingLocalScreen || screenShareState.isViewingRemoteScreen)
            LaunchedEffect(keepAwake) {
                if (keepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            CableLinkTheme {
                CableLinkRoot(viewModel = mainViewModel)
            }
        }
    }

    private val updateResumeLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    override fun onResume() {
        super.onResume()
        mainViewModel.resumeImmediateUpdateIfInProgress(this, updateResumeLauncher)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        mainViewModel.refreshUsbHardware()
    }
}
