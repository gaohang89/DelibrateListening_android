package com.example.myapplication.ui.debug

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.myapplication.data.service.AndroidTTSEngine
import com.example.myapplication.util.TTSDebugger
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.myapplication.domain.constants.AppConstants

@AndroidEntryPoint
class TTSDebugActivity : ComponentActivity() {
    
    @Inject
    lateinit var ttsEngine: AndroidTTSEngine
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            TTSDebugScreen(
                ttsEngine = ttsEngine,
                context = this,
                onBack = { finish() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TTSDebugScreen(
    ttsEngine: AndroidTTSEngine,
    context: Context,
    onBack: () -> Unit
) {
    var diagnosticResult by remember { mutableStateOf<TTSDebugger.TTSDiagnosticResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var engineDebugInfo by remember { mutableStateOf<String?>(null) }
    
    val debugger = remember { TTSDebugger(context) }
    
    LaunchedEffect(Unit) {
        // Get initial engine debug info
        engineDebugInfo = ttsEngine.getDebugInfo()
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TTS Debug Console",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Text("Close")
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Control buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    isRunning = true
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                        try {
                            diagnosticResult = debugger.performDiagnostics()
                        } catch (e: Exception) {
                            // Handle error
                        } finally {
                            isRunning = false
                        }
                    }
                },
                enabled = !isRunning,
                modifier = Modifier.weight(1f)
            ) {
                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isRunning) "Running..." else "Run Diagnostics")
            }
            
            Button(
                onClick = {
                    engineDebugInfo = ttsEngine.getDebugInfo()
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary
                )
            ) {
                Text("Refresh Engine Info")
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Results display
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Engine debug info
            engineDebugInfo?.let { info ->
                item {
                    DebugInfoCard(
                        title = "Current Engine Status",
                        content = info,
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
            
            // Diagnostic results
            diagnosticResult?.let { result ->
                item {
                    StatusCard(
                        title = "Diagnostic Status",
                        isSuccess = result.success,
                        subtitle = if (result.success) "All tests passed" else "Issues detected"
                    )
                }
                
                item {
                    DebugInfoCard(
                        title = "Device Information",
                        content = buildString {
                            with(result.deviceInfo) {
                                appendLine("Manufacturer: $manufacturer")
                                appendLine("Model: $model")
                                appendLine("Brand: $brand")
                                appendLine("Device: $device")
                                appendLine("Android: $androidVersion (API $apiLevel)")
                            }
                        },
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                
                item {
                    DebugInfoCard(
                        title = "Diagnostic Results",
                        content = result.messages.joinToString("\n"),
                        backgroundColor = if (result.success) 
                            MaterialTheme.colorScheme.surfaceVariant 
                        else 
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = AppConstants.UI.ALPHA_DISABLED)
                    )
                }
                
                if (result.recommendations.isNotEmpty()) {
                    item {
                        DebugInfoCard(
                            title = "Recommendations",
                            content = result.recommendations.joinToString("\n"),
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = AppConstants.UI.ALPHA_DISABLED)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusCard(
    title: String,
    isSuccess: Boolean,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSuccess) 
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = AppConstants.UI.ALPHA_DISABLED)
            else 
                MaterialTheme.colorScheme.errorContainer.copy(alpha = AppConstants.UI.ALPHA_DISABLED)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSuccess) "✅" else "❌",
                    fontSize = 20.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = AppConstants.UI.ALPHA_SECONDARY)
            )
        }
    }
}

@Composable
fun DebugInfoCard(
    title: String,
    content: String,
    backgroundColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = backgroundColor
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = AppConstants.UI.ALPHA_TERTIARY),
                lineHeight = 16.sp
            )
        }
    }
}