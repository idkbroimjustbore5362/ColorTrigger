package com.colortrigger

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.colortrigger.service.AutoSwipeAccessibilityService
import com.colortrigger.service.ScreenCaptureService
import com.colortrigger.ui.theme.ColorTriggerTheme
import com.colortrigger.ui.viewmodel.MainViewModel
import com.colortrigger.ui.viewmodel.TriggerState

class MainActivity : ComponentActivity() {
    
    private lateinit var mediaProjectionManager: MediaProjectionManager
    
    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            viewModel.startService(result.resultCode, result.data)
        } else {
            Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
        }
    }
    
    private lateinit var viewModel: MainViewModel
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        mediaProjectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        
        setContent {
            ColorTriggerTheme {
                val vm: MainViewModel = viewModel()
                viewModel = vm
                val state by vm.state.collectAsState()
                
                MainScreen(
                    state = state,
                    onRequestPermissions = ::checkPermissions,
                    onStartTrigger = ::startScreenCapture,
                    onStopTrigger = { vm.stopService() },
                    onSelectDetectionArea = { vm.startSelectingDetectionArea() },
                    onSelectSwipeStart = { vm.startSelectingSwipeStart() }
                )
            }
        }
    }
    
    private fun checkPermissions(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return false
        }
        
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(
                this, 
                "Please enable accessibility service for auto-swipe", 
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return false
        }
        
        return true
    }
    
    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        
        return enabledServices.contains(packageName)
    }
    
    private fun startScreenCapture() {
        if (!checkPermissions()) return
        
        val intent = mediaProjectionManager.createScreenCaptureIntent()
        screenCaptureLauncher.launch(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: TriggerState,
    onRequestPermissions: () -> Boolean,
    onStartTrigger: () -> Unit,
    onStopTrigger: () -> Unit,
    onSelectDetectionArea: () -> Unit,
    onSelectSwipeStart: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Color Trigger - Auto Swipe") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isRunning) 
                        MaterialTheme.colorScheme.primaryContainer 
                    else 
                        MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.isRunning) "● SWIPING ACTIVE" else "○ STOPPED",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (state.isRunning) 
                            MaterialTheme.colorScheme.primary 
                        else 
                            MaterialTheme.colorScheme.onSurface
                    )
                    
                    Text(
                        text = "Detection: ${state.detectionRect?.let { 
                            "${it.width()}x${it.height()} at (${it.left}, ${it.top})" 
                        } ?: "Not set"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    
                    Text(
                        text = "Swipe Start: ${state.swipeStartPoint?.let { 
                            "(${it.x.toInt()}, ${it.y.toInt()})" 
                        } ?: "Not set"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            
            Text(
                text = "Configuration",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
            
            Button(
                onClick = onSelectDetectionArea,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isRunning
            ) {
                Text("1. Select Detection Area")
            }
            
            Button(
                onClick = onSelectSwipeStart,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isRunning
            ) {
                Text("2. Select Swipe Start Point")
            }
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "How it works:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "• Monitors detection area for target colors\n" +
                               "• Swipes from start point TO exact detection location\n" +
                               "• Non-sensitivity dependent: always reaches target",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = onStartTrigger,
                    modifier = Modifier.weight(1f),
                    enabled = !state.isRunning && state.isConfigured,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("START")
                }
                
                Button(
                    onClick = onStopTrigger,
                    modifier = Modifier.weight(1f),
                    enabled = state.isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("STOP")
                }
            }
            
            if (!state.isConfigured) {
                Text(
                    text = "Configure both areas first",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}