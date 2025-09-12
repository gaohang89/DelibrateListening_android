package com.example.myapplication

import android.os.Bundle
import android.util.Log
import android.widget.Toast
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.utils.TTSTroubleshooter
import kotlinx.coroutines.launch

class TTSDiagnosticActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                TTSDiagnosticScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TTSDiagnosticScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var diagnosticReport by remember { mutableStateOf<TTSTroubleshooter.TTSDiagnosticReport?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    
    val troubleshooter = remember { TTSTroubleshooter(context) }
    
    LaunchedEffect(Unit) {
        scope.launch {
            isLoading = true
            error = null
            try {
                diagnosticReport = troubleshooter.performComprehensiveDiagnosis()
            } catch (e: Exception) {
                error = "Diagnosis failed: ${e.message}"
                Log.e("TTSDiagnostic", "Diagnosis failed", e)
            } finally {
                isLoading = false
            }
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TTS Diagnostic Report") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Diagnosing TTS engines...")
                        }
                    }
                }
                
                error != null -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Error",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = error!!,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Button(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                error = null
                                try {
                                    diagnosticReport = troubleshooter.performComprehensiveDiagnosis()
                                } catch (e: Exception) {
                                    error = "Diagnosis failed: ${e.message}"
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry Diagnosis")
                    }
                }
                
                diagnosticReport != null -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Device Info
                        item {
                            DiagnosticCard(
                                title = "Device Information",
                                content = diagnosticReport!!.deviceInfo
                            )
                        }
                        
                        // Default Engine
                        item {
                            DiagnosticCard(
                                title = "Default TTS Engine",
                                content = diagnosticReport!!.defaultEngine ?: "Not set"
                            )
                        }
                        
                        // Working Engines Summary
                        item {
                            val workingCount = diagnosticReport!!.workingEngines.size
                            val totalCount = diagnosticReport!!.availableEngines.size
                            
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (workingCount > 0) 
                                        MaterialTheme.colorScheme.primaryContainer
                                    else 
                                        MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "TTS Status",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (workingCount > 0) {
                                            "✅ $workingCount of $totalCount engines working"
                                        } else {
                                            "❌ No working TTS engines found"
                                        }
                                    )
                                }
                            }
                        }
                        
                        // Available Engines
                        item {
                            Text(
                                text = "Available TTS Engines",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        
                        items(diagnosticReport!!.availableEngines) { engine ->
                            TTSEngineCard(engine = engine)
                        }
                        
                        // Recommendations
                        item {
                            Text(
                                text = "Recommendations",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        
                        items(diagnosticReport!!.recommendations) { recommendation ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            ) {
                                Text(
                                    text = recommendation,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                        
                        // Action Buttons
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { troubleshooter.openTTSSettings() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open TTS Settings")
                                }
                                
                                if (diagnosticReport!!.canInstallGoogleTTS) {
                                    Button(
                                        onClick = { troubleshooter.openPlayStoreForGoogleTTS() },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Install Google TTS")
                                    }
                                }
                                
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isLoading = true
                                            try {
                                                diagnosticReport = troubleshooter.performComprehensiveDiagnosis()
                                            } catch (e: Exception) {
                                                error = "Diagnosis failed: ${e.message}"
                                            } finally {
                                                isLoading = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Refresh Diagnosis")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticCard(
    title: String,
    content: String
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = content)
        }
    }
}

@Composable
fun TTSEngineCard(
    engine: TTSTroubleshooter.TTSEngineInfo
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                engine.initializationStatus == android.speech.tts.TextToSpeech.SUCCESS -> 
                    MaterialTheme.colorScheme.primaryContainer
                !engine.isInstalled -> 
                    MaterialTheme.colorScheme.surfaceVariant
                else -> 
                    MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = engine.displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = engine.packageName,
                fontSize = 12.sp,
                color = Color.Gray
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            Row {
                StatusChip(
                    text = if (engine.isInstalled) "Installed" else "Not Installed",
                    isPositive = engine.isInstalled
                )
                
                if (engine.isInstalled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusChip(
                        text = if (engine.isEnabled) "Enabled" else "Disabled",
                        isPositive = engine.isEnabled
                    )
                }
                
                engine.initializationStatus?.let { status ->
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusChip(
                        text = when (status) {
                            android.speech.tts.TextToSpeech.SUCCESS -> "Working"
                            android.speech.tts.TextToSpeech.ERROR -> "Failed"
                            else -> "Error ($status)"
                        },
                        isPositive = status == android.speech.tts.TextToSpeech.SUCCESS
                    )
                }
            }
            
            engine.errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Error: $error",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun StatusChip(
    text: String,
    isPositive: Boolean
) {
    Surface(
        color = if (isPositive) Color.Green.copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            fontSize = 12.sp,
            color = if (isPositive) Color.Green.copy(alpha = 0.8f) else Color.Red.copy(alpha = 0.8f)
        )
    }
}