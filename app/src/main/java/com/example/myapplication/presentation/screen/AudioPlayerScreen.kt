package com.example.myapplication.presentation.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myapplication.presentation.viewmodel.AudioPlayerViewModel
import com.example.myapplication.service.MediaSessionManager
import com.example.myapplication.di.MediaSessionManagerEntryPoint
import dagger.hilt.android.EntryPointAccessors
import androidx.compose.ui.platform.LocalContext
import com.example.myapplication.domain.constants.AppConstants

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    onNavigateToSettings: () -> Unit = {},
    onNavigateToNotes: () -> Unit = {},
    onNavigateToTTSDebug: () -> Unit = {},
    onNavigateToTTSDiagnostic: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AudioPlayerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    
    // Setup MediaSession integration
    LaunchedEffect(viewModel) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            MediaSessionManagerEntryPoint::class.java
        )
        val mediaSessionManager = entryPoint.mediaSessionManager()
        
        // Connect ViewModel to MediaSession
        mediaSessionManager.connectViewModel(viewModel)
        
        // Set up playback callbacks
        mediaSessionManager.setPlaybackCallbacks(
            onPlay = { viewModel.play() },
            onPause = { viewModel.pause() },
            onPrevious = { viewModel.onPreviousClicked() },
            onNext = { viewModel.onNextClicked() },
            onSeekTo = { position -> viewModel.onSeekTo(position) }
        )
    }
    
    val snackbarHostState = remember { SnackbarHostState() }
    
    // Show error snackbar
    uiState.error?.let { error ->
        LaunchedEffect(error) {
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Long
            )
            viewModel.onErrorDismissed()
        }
    }
    
    // Show success message snackbar
    if (uiState.showSuccessMessage) {
        uiState.successMessage?.let { message ->
            LaunchedEffect(message) {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short
                )
                viewModel.onSuccessMessageDismissed()
                // Clear all AI state after showing success message
                kotlinx.coroutines.delay(AppConstants.UI.SUCCESS_MESSAGE_DELAY_MS) // Wait a bit before clearing
                viewModel.clearAIState()
            }
        }
    }
    
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Audio Player") },
                actions = {
                    IconButton(onClick = onNavigateToNotes) {
                        Icon(
                            imageVector = Icons.Default.Note,
                            contentDescription = "AI Learning Notes"
                        )
                    }
                    IconButton(onClick = onNavigateToTTSDebug) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "TTS Debug"
                        )
                    }
                    IconButton(onClick = onNavigateToTTSDiagnostic) {
                        Icon(
                            imageVector = Icons.Default.MedicalServices,
                            contentDescription = "TTS Diagnostic"
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
        // Audio file info section
        AudioFileInfoSection(
            currentAudioFile = uiState.playbackState.currentAudioFile,
            onSelectFileClick = viewModel::onShowFilePicker,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // Progress section
        AudioProgressSection(
            playbackState = uiState.playbackState,
            onSeekTo = viewModel::onSeekTo,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // Control buttons
        AudioControlButtons(
            isPlaying = uiState.playbackState.isPlaying,
            isLoading = uiState.isLoading || uiState.playbackState.isLoading,
            onPlayPauseClick = viewModel::onPlayPauseClicked,
            onPreviousClick = viewModel::onPreviousClicked,
            onNextClick = viewModel::onNextClicked,
            onAIButtonClick = viewModel::onAIButtonClicked,
            isAIProcessing = uiState.isAIProcessing,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Playback speed button
        PlaybackSpeedButton(
            currentSpeed = uiState.playbackState.playbackSpeed,
            onSpeedChange = viewModel::onPlaybackSpeedChanged,
            modifier = Modifier.fillMaxWidth()
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // TTS Test button
        TTSTestButton(
            onTestTTS = viewModel::onTestTTS,
            modifier = Modifier.fillMaxWidth()
        )
        
        // AI Processing Status
        uiState.aiProcessingStatus?.let { status ->
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        }
    }
    
    // Show file picker dialog
    if (uiState.showFilePicker) {
        AudioFilePickerDialog(
            audioFiles = uiState.availableAudioFiles,
            onFileSelected = viewModel::onAudioFileSelected,
            onDismiss = viewModel::onHideFilePicker
        )
    }
}

@Composable
fun AudioFileInfoSection(
    currentAudioFile: com.example.myapplication.domain.model.AudioFile?,
    onSelectFileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (currentAudioFile != null) {
                Text(
                    text = currentAudioFile.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Duration: ${formatDuration(currentAudioFile.duration)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Text(
                    text = "Size: ${formatFileSize(currentAudioFile.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "No audio file selected",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedButton(
                onClick = onSelectFileClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Audio File")
            }
        }
    }
}

@Composable
fun AudioProgressSection(
    playbackState: com.example.myapplication.domain.model.PlaybackState,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Time labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(playbackState.currentPosition),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDuration(playbackState.duration),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Progress slider
        Slider(
            value = playbackState.progress,
            onValueChange = { progress ->
                val newPosition = (progress * playbackState.duration).toLong()
                onSeekTo(newPosition)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = playbackState.duration > 0
        )
    }
}

@Composable
fun AudioControlButtons(
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onAIButtonClick: () -> Unit,
    isAIProcessing: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Main control buttons row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Previous button
            FilledIconButton(
                onClick = onPreviousClick,
                modifier = Modifier.size(56.dp),
                enabled = !isLoading && !isAIProcessing
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous (10s back at 0.5x speed)",
                    modifier = Modifier.size(24.dp)
                )
            }
            
            // Play/Pause button (larger)
            FilledIconButton(
                onClick = onPlayPauseClick,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape),
                enabled = !isLoading && !isAIProcessing
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            
            // Next button
            FilledIconButton(
                onClick = onNextClick,
                modifier = Modifier.size(56.dp),
                enabled = !isLoading && !isAIProcessing
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next (10s forward)",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // AI Learning button
        OutlinedButton(
            onClick = {
                android.util.Log.d("AI_DEBUG", "AI Button UI clicked - enabled: ${!isLoading && !isAIProcessing && isPlaying}")
                android.util.Log.d("AI_DEBUG", "isLoading: $isLoading, isAIProcessing: $isAIProcessing, isPlaying: $isPlaying")
                onAIButtonClick()
            },
            enabled = !isLoading && !isAIProcessing && isPlaying,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isAIProcessing) 
                    MaterialTheme.colorScheme.primaryContainer 
                else 
                    Color.Transparent
            )
        ) {
            if (isAIProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Processing...",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI Explain",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun PlaybackSpeedButton(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    
    OutlinedButton(
        onClick = {
            val currentIndex = speedOptions.indexOf(currentSpeed)
            val nextIndex = (currentIndex + 1) % speedOptions.size
            onSpeedChange(speedOptions[nextIndex])
        },
        modifier = modifier.padding(horizontal = 32.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Speed,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Speed: ${currentSpeed}x",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun formatDuration(milliseconds: Long): String {
    val seconds = (milliseconds / 1000) % 60
    val minutes = (milliseconds / (1000 * 60)) % 60
    val hours = (milliseconds / (1000 * 60 * 60))
    
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

private fun formatFileSize(bytes: Long): String {
    val kb = bytes / AppConstants.FileSize.BYTES_PER_KB
    val mb = kb / AppConstants.FileSize.BYTES_PER_KB
    
    return when {
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.1f KB", kb)
        else -> "$bytes B"
    }
}

@Composable
fun TTSTestButton(
    onTestTTS: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onTestTTS,
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Icon(
            imageVector = Icons.Default.VolumeUp,
            contentDescription = "Test TTS",
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Test TTS",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}