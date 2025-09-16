package com.example.myapplication.service

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles volume key and Bluetooth headset button presses
 * Implements double-click detection for AI button functionality
 */
@Singleton
class VolumeKeyHandler @Inject constructor(
    @ApplicationContext private val context: Context
) : DefaultLifecycleObserver {
    
    companion object {
        private const val TAG = "VolumeKeyHandler"
        private const val DOUBLE_CLICK_TIMEOUT = 500L // 500ms for double click detection
    }
    
    private val handler = Handler(Looper.getMainLooper())
    private var lastClickTime = 0L
    private var clickCount = 0
    private var pendingClickRunnable: Runnable? = null
    
    // Callbacks for different actions
    private var onSingleClick: (() -> Unit)? = null
    private var onDoubleClick: (() -> Unit)? = null
    private var onTripleClick: (() -> Unit)? = null
    
    /**
     * Set up callbacks for different click patterns
     * @param onSingleClick Callback for single click (default: play/pause)
     * @param onDoubleClick Callback for double click (AI button functionality)
     * @param onTripleClick Callback for triple click (optional custom action)
     */
    fun setClickCallbacks(
        onSingleClick: (() -> Unit)? = null,
        onDoubleClick: (() -> Unit)? = null,
        onTripleClick: (() -> Unit)? = null
    ) {
        Log.d(TAG, "Setting click callbacks")
        this.onSingleClick = onSingleClick
        this.onDoubleClick = onDoubleClick
        this.onTripleClick = onTripleClick
    }
    
    /**
     * Handle media button press from Bluetooth headset
     * This method should be called from the MediaSession callback
     */
    fun handleMediaButtonPress() {
        val currentTime = System.currentTimeMillis()
        
        Log.d(TAG, "Media button pressed at $currentTime")
        
        // Cancel any pending click action
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        
        // Check if this is within the double-click timeout
        if (currentTime - lastClickTime <= DOUBLE_CLICK_TIMEOUT) {
            clickCount++
        } else {
            clickCount = 1
        }
        
        lastClickTime = currentTime
        
        // Create a new runnable to handle the click after timeout
        pendingClickRunnable = Runnable {
            when (clickCount) {
                1 -> {
                    Log.d(TAG, "Single click detected")
                    onSingleClick?.invoke()
                }
                2 -> {
                    Log.d(TAG, "Double click detected - triggering AI button")
                    onDoubleClick?.invoke()
                }
                3 -> {
                    Log.d(TAG, "Triple click detected")
                    onTripleClick?.invoke()
                }
                else -> {
                    Log.d(TAG, "Multiple clicks detected: $clickCount")
                    // For more than 3 clicks, treat as triple click
                    onTripleClick?.invoke()
                }
            }
            clickCount = 0
        }
        
        // Schedule the action after the timeout
        handler.postDelayed(pendingClickRunnable!!, DOUBLE_CLICK_TIMEOUT)
    }
    
    /**
     * Handle volume key press - DISABLED to preserve normal volume functionality
     * Bluetooth headset media buttons are handled through MediaSession callbacks instead
     * @param keyCode The key code (KEYCODE_VOLUME_UP or KEYCODE_VOLUME_DOWN)
     * @return false to let system handle all volume keys normally
     */
    fun handleVolumeKeyPress(keyCode: Int): Boolean {
        Log.d(TAG, "Volume key pressed: $keyCode - letting system handle normally")
        
        // Always return false to let system handle volume keys normally
        // Bluetooth headset media buttons will be handled through MediaSession callbacks
        return false
    }
    
    /**
     * Check if audio is currently playing through Bluetooth
     */
    private fun isBluetoothAudioConnected(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return audioManager.isBluetoothA2dpOn || audioManager.isBluetoothScoOn
    }
    
    /**
     * Get current audio routing information
     */
    fun getAudioRoutingInfo(): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return buildString {
            append("Bluetooth A2DP: ${audioManager.isBluetoothA2dpOn}, ")
            append("Bluetooth SCO: ${audioManager.isBluetoothScoOn}, ")
            append("Wired Headset: ${audioManager.isWiredHeadsetOn}, ")
            append("Speaker: ${!audioManager.isBluetoothA2dpOn && !audioManager.isWiredHeadsetOn}")
        }
    }
    
    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        pendingClickRunnable?.let { handler.removeCallbacks(it) }
        Log.d(TAG, "VolumeKeyHandler destroyed")
    }
}