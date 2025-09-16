package com.example.myapplication.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.session.MediaButtonReceiver
import com.example.myapplication.MainActivity
import com.example.myapplication.R
import com.example.myapplication.domain.model.AudioFile
import com.example.myapplication.domain.repository.AudioPlayerRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AudioPlayerService : Service() {

    @Inject
    lateinit var audioPlayerRepository: AudioPlayerRepository
    
    @Inject
    lateinit var volumeKeyHandler: VolumeKeyHandler

    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var notificationManager: NotificationManager
    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private val binder = AudioPlayerBinder()
    
    var sessionToken: MediaSessionCompat.Token? = null
        private set

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "audio_player_channel"
        private const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()
        
        // Initialize notification manager first
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        
        // Create notification channel
        createNotificationChannel()
        
        // Initialize MediaSession
        try {
            mediaSession = MediaSessionCompat(this, "AudioPlayerService").apply {
                setCallback(MediaSessionCallback())
                isActive = true
            }
            
            sessionToken = mediaSession.sessionToken
        } catch (e: Exception) {
            android.util.Log.e("AudioPlayerService", "Failed to initialize MediaSession", e)
            // Create a dummy session token to prevent crashes
            sessionToken = null
        }
        
        // Observe playback state changes
        observePlaybackState()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return if (intent?.action == "BIND_AUDIO_SERVICE") {
            binder
        } else {
            null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        if (::mediaSession.isInitialized) {
            mediaSession.release()
        }
    }



    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Audio Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Audio player controls"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun observePlaybackState() {
        serviceScope.launch {
            audioPlayerRepository.playbackState.collectLatest { playbackState ->
                currentPlaybackState = playbackState
                updateMediaSessionMetadata(playbackState.currentAudioFile)
                updateMediaSessionPlaybackState(playbackState.isPlaying, playbackState.currentPosition)
                updateNotification(playbackState.currentAudioFile, playbackState.isPlaying)
            }
        }
    }

    private fun updateMediaSessionMetadata(audioFile: AudioFile?) {
        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, audioFile?.title ?: "Unknown")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "Audio Player")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, audioFile?.duration ?: 0L)
            .build()
        
        mediaSession.setMetadata(metadata)
    }

    private fun updateMediaSessionPlaybackState(isPlaying: Boolean, position: Long) {
        val state = if (isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SEEK_TO
            )
            .setState(state, position, 1.0f)
            .build()
        
        mediaSession.setPlaybackState(playbackState)
    }

    private fun updateNotification(audioFile: AudioFile?, isPlaying: Boolean) {
        val notification = createNotification(audioFile, isPlaying)
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun createNotification(audioFile: AudioFile?, isPlaying: Boolean): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (isPlaying) {
            NotificationCompat.Action(
                R.drawable.ic_pause_24,
                "Pause",
                MediaButtonReceiver.buildMediaButtonPendingIntent(
                    this,
                    PlaybackStateCompat.ACTION_PAUSE
                )
            )
        } else {
            NotificationCompat.Action(
                R.drawable.ic_play_arrow_24,
                "Play",
                MediaButtonReceiver.buildMediaButtonPendingIntent(
                    this,
                    PlaybackStateCompat.ACTION_PLAY
                )
            )
        }

        val skipPreviousAction = NotificationCompat.Action(
            R.drawable.ic_skip_previous_24,
            "Previous",
            MediaButtonReceiver.buildMediaButtonPendingIntent(
                this,
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            )
        )

        val skipNextAction = NotificationCompat.Action(
            R.drawable.ic_skip_next_24,
            "Next",
            MediaButtonReceiver.buildMediaButtonPendingIntent(
                this,
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT
            )
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(audioFile?.title ?: "Audio Player")
            .setContentText("Audio Player")
            .setSmallIcon(R.drawable.ic_music_note_24)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(
                MediaButtonReceiver.buildMediaButtonPendingIntent(
                    this,
                    PlaybackStateCompat.ACTION_STOP
                )
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .addAction(skipPreviousAction)
            .addAction(playPauseAction)
            .addAction(skipNextAction)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
                    .setShowCancelButton(true)
                    .setCancelButtonIntent(
                        MediaButtonReceiver.buildMediaButtonPendingIntent(
                            this,
                            PlaybackStateCompat.ACTION_STOP
                        )
                    )
            )
            .build()
    }

    private inner class MediaSessionCallback : MediaSessionCompat.Callback() {
        override fun onPlay() {
            android.util.Log.d("MediaSessionCallback", "onPlay called, callback available: ${this@AudioPlayerService.onPlay != null}")
            // Handle through volume key handler for click detection
            volumeKeyHandler.handleMediaButtonPress()
        }

        override fun onPause() {
            android.util.Log.d("MediaSessionCallback", "onPause called, callback available: ${this@AudioPlayerService.onPause != null}")
            this@AudioPlayerService.onPause?.invoke() ?: run {
                android.util.Log.w("MediaSessionCallback", "onPause callback is null")
            }
        }

        override fun onStop() {
            android.util.Log.d("MediaSessionCallback", "onStop called")
            serviceScope.launch {
                audioPlayerRepository.stop()
                stopSelf()
            }
        }

        override fun onSkipToNext() {
            android.util.Log.d("MediaSessionCallback", "onSkipToNext called - triggering AI button instead of next")
            this@AudioPlayerService.onAIButton?.invoke() ?: run {
                android.util.Log.w("MediaSessionCallback", "onAIButton callback is null")
            }
        }

        override fun onSkipToPrevious() {
            android.util.Log.d("MediaSessionCallback", "onSkipToPrevious called, callback available: ${this@AudioPlayerService.onPrevious != null}")
            this@AudioPlayerService.onPrevious?.invoke() ?: run {
                android.util.Log.w("MediaSessionCallback", "onPrevious callback is null")
            }
        }

        override fun onSeekTo(pos: Long) {
            android.util.Log.d("MediaSessionCallback", "onSeekTo called with position: $pos, callback available: ${this@AudioPlayerService.onSeekTo != null}")
            this@AudioPlayerService.onSeekTo?.invoke(pos) ?: run {
                android.util.Log.w("MediaSessionCallback", "onSeekTo callback is null")
            }
        }
    }

    inner class AudioPlayerBinder : Binder() {
        fun getService(): AudioPlayerService = this@AudioPlayerService
    }

    private var currentPlaybackState: com.example.myapplication.domain.model.PlaybackState? = null
    
    fun getCurrentAudioFile(): AudioFile? {
        return currentPlaybackState?.currentAudioFile
    }

    fun isPlaying(): Boolean {
        return currentPlaybackState?.isPlaying ?: false
    }

    fun getCurrentPosition(): Long {
        return currentPlaybackState?.currentPosition ?: 0L
    }

    fun getDuration(): Long {
        return currentPlaybackState?.duration ?: 0L
    }
    
    fun updatePlaybackState(
        isPlaying: Boolean,
        position: Long,
        duration: Long,
        currentFile: AudioFile?
    ) {
        val state = if (isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SEEK_TO
            )
            .setState(state, position, 1.0f)
            .build()
            
        mediaSession.setPlaybackState(playbackState)
        
        currentFile?.let { file ->
            val metadata = MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, file.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "Audio Player")
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration)
                .build()
            mediaSession.setMetadata(metadata)
        }
        
        updateNotification(currentFile, isPlaying)
    }
    
    fun setPlaybackCallbacks(
        onPlay: () -> Unit,
        onPause: () -> Unit,
        onPrevious: () -> Unit,
        onNext: () -> Unit,
        onSeekTo: (Long) -> Unit,
        onAIButton: (() -> Unit)? = null
    ) {
        android.util.Log.d("AudioPlayerService", "setPlaybackCallbacks called")
        this.onPlay = onPlay
        this.onPause = onPause
        this.onPrevious = onPrevious
        this.onNext = onNext
        this.onSeekTo = onSeekTo
        this.onAIButton = onAIButton
        
        // Setup volume key handler callbacks
        volumeKeyHandler.setClickCallbacks(
            onSingleClick = {
                // Single click: toggle play/pause
                if (isPlaying()) {
                    onPause()
                } else {
                    onPlay()
                }
            },
            onDoubleClick = {
                // Double click: trigger AI button (changed from wind forward)
                android.util.Log.d("VolumeKeyHandler", "Double click detected - triggering AI button")
                onAIButton?.invoke()
            },
            onTripleClick = {
                // Triple click: skip to next (wind forward)
                android.util.Log.d("VolumeKeyHandler", "Triple click detected - triggering next/wind forward")
                onNext()
            }
        )
    }
    
    private var onPlay: (() -> Unit)? = null
    private var onPause: (() -> Unit)? = null
    private var onPrevious: (() -> Unit)? = null
    private var onNext: (() -> Unit)? = null
    private var onSeekTo: ((Long) -> Unit)? = null
    private var onAIButton: (() -> Unit)? = null
}