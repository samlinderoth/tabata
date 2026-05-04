package com.samuel.tabata

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.samuel.tabata.ui.SessionScreen
import com.samuel.tabata.ui.SetupScreen
import com.samuel.tabata.ui.TabataTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op: notification is helpful but not required */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        maybeRequestNotificationPermission()

        setContent {
            TabataTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val phase by TimerStateHolder.phase.collectAsState()
                    when (val current = phase) {
                        TimerPhase.Idle -> SetupScreen(
                            onStart = { rounds, work, rest ->
                                startSession(rounds, work, rest)
                            }
                        )
                        else -> SessionScreen(
                            phase = current,
                            onStop = { stopSession() },
                        )
                    }
                }
            }
        }
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun startSession(rounds: Int, workSec: Int, restSec: Int) {
        val intent = Intent(this, TimerService::class.java)
            .setAction(TimerService.ACTION_START)
            .putExtra(TimerService.EXTRA_ROUNDS, rounds)
            .putExtra(TimerService.EXTRA_WORK, workSec)
            .putExtra(TimerService.EXTRA_REST, restSec)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopSession() {
        val intent = Intent(this, TimerService::class.java)
            .setAction(TimerService.ACTION_STOP)
        startService(intent)
        // Reset UI immediately — if the service already exited naturally
        // after the finish melody, the intent above is a no-op and we still
        // want the user to land back on the setup screen.
        TimerStateHolder.update(TimerPhase.Idle)
    }
}
