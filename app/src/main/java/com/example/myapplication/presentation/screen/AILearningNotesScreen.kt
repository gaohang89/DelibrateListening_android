package com.example.myapplication.presentation.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myapplication.domain.model.AILearningNote
import com.example.myapplication.presentation.viewmodel.AILearningNotesViewModel
import com.example.myapplication.presentation.viewmodel.AILearningNotesUiState
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AILearningNotesScreen(
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AILearningNotesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    LaunchedEffect(Unit) {
        viewModel.loadNotes()
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Learning Notes") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshNotes() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.notes.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { viewModel.toggleShowFavoritesOnly() }
                ) {
                    Icon(
                        imageVector = if (uiState.showFavoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (uiState.showFavoritesOnly) "Show All" else "Show Favorites"
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Search and Filter Section
            SearchAndFilterSection(
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = viewModel::updateSearchQuery,
                selectedTag = uiState.selectedTag,
                availableTags = uiState.availableTags,
                onTagSelected = viewModel::selectTag,
                onClearFilters = viewModel::clearFilters
            )
            
            // Content
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.error != null -> {
                    ErrorSection(
                        error = uiState.error!!, // Safe to use !! here due to the null check above
                        onRetry = { viewModel.loadNotes() },
                        onDismiss = { viewModel.clearError() }
                    )
                }
                uiState.filteredNotes.isEmpty() -> {
                    EmptyNotesSection(
                        showFavoritesOnly = uiState.showFavoritesOnly,
                        hasSearchQuery = uiState.searchQuery.isNotBlank(),
                        hasTagFilter = uiState.selectedTag != null
                    )
                }
                else -> {
                    NotesListSection(
                        notes = uiState.filteredNotes,
                        onNoteClick = viewModel::selectNote,
                        onToggleFavorite = viewModel::toggleNoteFavorite,
                        onDeleteNote = viewModel::deleteNote,
                        onPlayAudio = viewModel::playNoteAudio,
                        onReplayFromTimestamp = viewModel::replayFromTimestamp,
                        uiState = uiState
                    )
                }
            }
        }
    }
    
    // Note Detail Dialog
    uiState.selectedNote?.let { note ->
        NoteDetailDialog(
            note = note,
            onDismiss = { viewModel.clearSelectedNote() },
            onToggleFavorite = { viewModel.toggleNoteFavorite(note.id) },
            onDelete = { 
                viewModel.deleteNote(note.id)
                viewModel.clearSelectedNote()
            },
            onPlayAudio = { viewModel.playNoteAudio(note.id) },
            onReplayFromTimestamp = { viewModel.replayFromTimestamp(note.id) },
            uiState = uiState
        )
    }
}

@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedTag: String?,
    availableTags: List<String>,
    onTagSelected: (String?) -> Unit,
    onClearFilters: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                label = { Text("Search notes...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            if (availableTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                
                // Tag Filter
                Text(
                    text = "Filter by tag:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedTag == null,
                            onClick = { onTagSelected(null) },
                            label = { Text("All") }
                        )
                    }
                    
                    items(availableTags) { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { onTagSelected(if (selectedTag == tag) null else tag) },
                            label = { Text(tag) }
                        )
                    }
                }
            }
            
            // Clear Filters Button
            if (searchQuery.isNotEmpty() || selectedTag != null) {
                Spacer(modifier = Modifier.height(12.dp))
                
                TextButton(
                    onClick = onClearFilters,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        Icons.Default.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear Filters")
                }
            }
        }
    }
}

@Composable
private fun NotesListSection(
    notes: List<AILearningNote>,
    onNoteClick: (AILearningNote) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onPlayAudio: (String) -> Unit,
    onReplayFromTimestamp: (String) -> Unit,
    uiState: AILearningNotesUiState
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(
                note = note,
                onClick = { onNoteClick(note) },
                onToggleFavorite = { onToggleFavorite(note.id) },
                onDelete = { onDeleteNote(note.id) },
                onPlayAudio = { onPlayAudio(note.id) },
                onReplayFromTimestamp = { onReplayFromTimestamp(note.id) },
                uiState = uiState
            )
        }
    }
}

@Composable
private fun NoteCard(
    note: AILearningNote,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onPlayAudio: () -> Unit,
    onReplayFromTimestamp: () -> Unit,
    uiState: AILearningNotesUiState
) {
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.audioFileName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                
                Row {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (note.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (note.isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (note.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    
                    IconButton(onClick = onPlayAudio) {
                        Icon(
                            imageVector = if (uiState.isPlayingAudio && uiState.playingNoteId == note.id) {
                                Icons.Default.Pause
                            } else {
                                Icons.Default.PlayArrow
                            },
                            contentDescription = if (uiState.isPlayingAudio && uiState.playingNoteId == note.id) {
                                "Pause audio"
                            } else {
                                "Play audio response"
                            }
                        )
                    }
                    
                    // Timestamp replay button
                    IconButton(
                        onClick = onReplayFromTimestamp
                    ) {
                        Icon(
                            imageVector = if (uiState.isReplayingAudio && uiState.replayingNoteId == note.id) {
                                Icons.Default.Pause
                            } else {
                                Icons.Default.Replay
                            },
                            contentDescription = if (uiState.isReplayingAudio && uiState.replayingNoteId == note.id) {
                                "Pause replay"
                            } else {
                                "Replay from Timestamp"
                            },
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete note",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Timestamp
            Text(
                text = note.createdAt.format(DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' HH:mm")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Display audio timestamp
            Text(
                text = "Audio Timestamp: ${formatAudioTimestamp(note.audioTimestamp)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Original Text Preview
            Text(
                text = "Original: ${note.originalText}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // AI Explanation Preview
            Text(
                text = "Translation: ${note.translationResponse}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary
            )
            
            // Tags
            if (note.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(note.tags) { tag ->
                        AssistChip(
                            onClick = { },
                            label = {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.height(24.dp)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Click to view full note
            TextButton(
                onClick = onClick,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("View Details")
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotesSection(
    showFavoritesOnly: Boolean,
    hasSearchQuery: Boolean,
    hasTagFilter: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = when {
                    showFavoritesOnly -> Icons.Default.StarBorder
                    hasSearchQuery || hasTagFilter -> Icons.Default.SearchOff
                    else -> Icons.Default.Note
                },
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = when {
                    showFavoritesOnly -> "No favorite notes yet"
                    hasSearchQuery || hasTagFilter -> "No notes match your filters"
                    else -> "No AI learning notes yet"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = when {
                    showFavoritesOnly -> "Mark notes as favorites to see them here"
                    hasSearchQuery || hasTagFilter -> "Try adjusting your search or filters"
                    else -> "Use the AI button while playing audio to create learning notes"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorSection(
    error: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    text = "Error",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss")
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Button(onClick = onRetry) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
private fun NoteDetailDialog(
    note: AILearningNote,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onPlayAudio: () -> Unit,
    onReplayFromTimestamp: () -> Unit,
    uiState: AILearningNotesUiState
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.audioFileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (note.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (note.isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (note.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            LazyColumn {
                item {
                    // Timestamp
                    Text(
                        text = note.createdAt.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' HH:mm:ss")),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    // Audio Timestamp
                    Text(
                        text = "Audio Timestamp: ${formatAudioTimestamp(note.audioTimestamp)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Original Text
                    Text(
                        text = "Original Text:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = note.originalText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // AI Translation
                    Text(
                        text = "Translation:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = note.translationResponse,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    // AI Explanation (if available)
                    if (note.explanationResponse != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = "Explanation:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        Text(
                            text = note.explanationResponse,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    
                    // Tags
                    if (note.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = "Tags:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(note.tags) { tag ->
                                AssistChip(
                                    onClick = { },
                                    label = { Text(tag) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onPlayAudio) {
                    Icon(
                        imageVector = if (uiState.isPlayingAudio && uiState.playingNoteId == note.id) {
                            Icons.Default.Pause
                        } else {
                            Icons.Default.PlayArrow
                        },
                        contentDescription = if (uiState.isPlayingAudio && uiState.playingNoteId == note.id) {
                            "Pause audio"
                        } else {
                            "Play audio"
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (uiState.isPlayingAudio && uiState.playingNoteId == note.id) {
                            "Pause"
                        } else {
                            "Play Audio"
                        }
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                TextButton(onClick = onReplayFromTimestamp) {
                    Icon(
                        imageVector = if (uiState.isReplayingAudio && uiState.replayingNoteId == note.id) {
                            Icons.Default.Pause
                        } else {
                            Icons.Default.Replay
                        },
                        contentDescription = if (uiState.isReplayingAudio && uiState.replayingNoteId == note.id) {
                            "Pause replay"
                        } else {
                            "Replay from timestamp"
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (uiState.isReplayingAudio && uiState.replayingNoteId == note.id) {
                            "Pause"
                        } else {
                            "Replay"
                        }
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Button(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Delete")
            }
        }
    )
}

private fun formatAudioTimestamp(timestampMs: Long): String {
    val totalSeconds = timestampMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}