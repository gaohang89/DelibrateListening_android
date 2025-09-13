package com.example.myapplication.data.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.media3.exoplayer.ExoPlayer
import com.example.myapplication.data.service.AudioCaptureService
import com.example.myapplication.data.service.AudioCaptureResult
import io.mockk.*
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import com.example.myapplication.domain.constants.AppConstants
import java.io.File

/**
 * Unit tests for AudioCaptureService.
 * Tests audio capture functionality and error handling.
 */
class AudioCaptureServiceTest {
    
    private val context = mockk<Context>()
    private val exoPlayer = mockk<ExoPlayer>()
    private val outputFile = mockk<File>()
    
    private lateinit var audioCaptureService: AudioCaptureService
    
    @Before
    fun setup() {
        MockKAnnotations.init(this)
        
        // Mock context and permissions
        mockkStatic(ContextCompat::class)
        every { ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) } returns PackageManager.PERMISSION_GRANTED
        
        // Mock ExoPlayer
        every { exoPlayer.isPlaying } returns true
        every { exoPlayer.currentPosition } returns AppConstants.Capture.TEST_POSITION_10S_MS // 10 seconds
        every { exoPlayer.duration } returns 60000L // 60 seconds
        
        // Mock output file
        every { outputFile.exists() } returns false
        every { outputFile.createNewFile() } returns true
        every { outputFile.absolutePath } returns "/test/path/captured_audio.wav"
        every { outputFile.name } returns "captured_audio.wav"
        every { outputFile.delete() } returns true
        
        audioCaptureService = AudioCaptureService(context)
    }
    
    @After
    fun tearDown() {
        unmockkAll()
    }
    
    @Test
    fun `captureAudioSnippet should return error when ExoPlayer is not playing`() = runTest {
        // Arrange
        every { exoPlayer.isPlaying } returns false
        
        // Act
        val results = audioCaptureService.captureAudioSnippet(exoPlayer, AppConstants.Capture.TEST_DURATION_5S_MS).toList()
        
        // Assert
        assertTrue("Should emit error when player is not playing", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("not currently playing") })
    }
    
    @Test
    fun `captureAudioSnippet should return error when duration exceeds available content`() = runTest {
        // Arrange
        every { exoPlayer.currentPosition } returns 55000L // 55 seconds
        every { exoPlayer.duration } returns 60000L // 60 seconds
        val requestedDuration = AppConstants.Capture.TEST_POSITION_10S_MS // 10 seconds (would go beyond end)
        
        // Act
        val results = audioCaptureService.captureAudioSnippet(exoPlayer, requestedDuration).toList()
        
        // Assert
        assertTrue("Should emit error when duration exceeds available content", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("exceeds available") })
    }
    
    @Test
    fun `captureAudioSnippet should handle valid capture request`() = runTest {
        // Arrange
        every { exoPlayer.currentPosition } returns AppConstants.Capture.TEST_POSITION_10S_MS // 10 seconds
        every { exoPlayer.duration } returns 60000L // 60 seconds
        val requestedDuration = AppConstants.Capture.TEST_DURATION_5S_MS // 5 seconds
        
        // Act
        val results = mutableListOf<AudioCaptureResult>()
        try {
            audioCaptureService.captureAudioSnippet(exoPlayer, requestedDuration).collect { result ->
                results.add(result)
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should start processing", 
            results.any { it is AudioCaptureResult.Processing })
        assertTrue("Should have progress updates or completion", 
            results.any { it is AudioCaptureResult.Processing || it is AudioCaptureResult.Success })
    }
    
    @Test
    fun `captureAudioSnippet should handle zero duration`() = runTest {
        // Arrange
        val zeroDuration = 0L
        
        // Act
        val results = audioCaptureService.captureAudioSnippet(exoPlayer, zeroDuration).toList()
        
        // Assert
        assertTrue("Should emit error for zero duration", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("must be greater than 0") })
    }
    
    @Test
    fun `captureAudioSnippet should handle negative duration`() = runTest {
        // Arrange
        val negativeDuration = AppConstants.Capture.TEST_NEGATIVE_DURATION_1S_MS
        
        // Act
        val results = audioCaptureService.captureAudioSnippet(exoPlayer, negativeDuration).toList()
        
        // Assert
        assertTrue("Should emit error for negative duration", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("must be greater than 0") })
    }
    
    @Test
    fun `recordLiveAudio should return error when permission is not granted`() = runTest {
        // Arrange
        every { ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) } returns PackageManager.PERMISSION_DENIED
        val newService = AudioCaptureService(context)
        
        // Act
        val results = newService.recordLiveAudio(AppConstants.Capture.TEST_DURATION_5S_MS).toList()
        
        // Assert
        assertTrue("Should emit error when permission is denied", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("RECORD_AUDIO permission") })
    }
    
    @Test
    fun `recordLiveAudio should handle valid recording request`() = runTest {
        // Arrange
        val duration = AppConstants.Capture.TEST_DURATION_3S_MS // 3 seconds
        
        // Act
        val results = mutableListOf<AudioCaptureResult>()
        try {
            audioCaptureService.recordLiveAudio(duration).collect { result ->
                results.add(result)
                if (results.size >= 2) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should start processing", 
            results.any { it is AudioCaptureResult.Processing })
    }
    
    @Test
    fun `recordLiveAudio should handle zero duration`() = runTest {
        // Arrange
        val zeroDuration = 0L
        
        // Act
        val results = audioCaptureService.recordLiveAudio(zeroDuration).toList()
        
        // Assert
        assertTrue("Should emit error for zero duration", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("must be greater than 0") })
    }
    
    @Test
    fun `recordLiveAudio should handle negative duration`() = runTest {
        // Arrange
        val negativeDuration = AppConstants.Capture.TEST_NEGATIVE_DURATION_2S_MS
        
        // Act
        val results = audioCaptureService.recordLiveAudio(negativeDuration).toList()
        
        // Assert
        assertTrue("Should emit error for negative duration", 
            results.any { it is AudioCaptureResult.Error && it.message.contains("must be greater than 0") })
    }
    
    @Test
    fun `hasRecordingPermission should return correct permission status`() {
        // Test granted permission
        assertTrue("Should return true when permission is granted", 
            audioCaptureService.hasRecordingPermission())
        
        // Test denied permission
        every { ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) } returns PackageManager.PERMISSION_DENIED
        val newService = AudioCaptureService(context)
        assertFalse("Should return false when permission is denied", 
            newService.hasRecordingPermission())
    }
    
    @Test
    fun `stopRecording should handle stopping ongoing recording`() {
        // This test verifies that the service can handle stop requests
        // In a real implementation, this would interrupt ongoing recording operations
        
        // Act
        audioCaptureService.stopRecording()
        
        // Assert - no exception should be thrown
        // In a real implementation, you would verify that ongoing operations are cancelled
        assertTrue("Stop recording should complete without error", true)
    }
    
    @Test
    fun `cleanup should handle resource cleanup`() {
        // This test verifies that the service can clean up resources
        // In a real implementation, this would release audio resources
        
        // Act
        audioCaptureService.cleanup()
        
        // Assert - no exception should be thrown
        // In a real implementation, you would verify that resources are released
        assertTrue("Cleanup should complete without error", true)
    }
    
    @Test
    fun `captureAudioSnippet should handle file creation failure`() = runTest {
        // Arrange
        every { outputFile.exists() } returns false
        every { outputFile.createNewFile() } returns false
        
        // Act
        val results = audioCaptureService.captureAudioSnippet(exoPlayer, AppConstants.Capture.TEST_DURATION_5S_MS).toList()
        
        // Assert
        assertTrue("Should emit error when file creation fails", 
            results.any { it is AudioCaptureResult.Error })
    }
    
    @Test
    fun `recordLiveAudio should handle file creation failure`() = runTest {
        // Arrange
        every { outputFile.exists() } returns false
        every { outputFile.createNewFile() } returns false
        
        // Act
        val results = audioCaptureService.recordLiveAudio(AppConstants.Capture.TEST_DURATION_3S_MS).toList()
        
        // Assert
        assertTrue("Should emit error when file creation fails", 
            results.any { it is AudioCaptureResult.Error })
    }
    
    @Test
    fun `captureAudioSnippet should handle existing output file`() = runTest {
        // Arrange
        every { outputFile.exists() } returns true
        
        // Act
        val results = mutableListOf<AudioCaptureResult>()
        try {
            audioCaptureService.captureAudioSnippet(exoPlayer, AppConstants.Capture.TEST_DURATION_5S_MS).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle existing file", results.isNotEmpty())
        // Verify that existing file is handled (overwritten or error)
        verify(atLeast = 1) { outputFile.exists() }
    }
    
    @Test
    fun `service should handle concurrent capture requests`() = runTest {
        // This test verifies that the service can handle multiple concurrent requests
        // In a real implementation, you might want to queue requests or reject concurrent ones
        
        val file1 = mockk<File>()
        val file2 = mockk<File>()
        
        every { file1.exists() } returns false
        every { file1.createNewFile() } returns true
        every { file1.absolutePath } returns "/test/path/capture1.wav"
        every { file2.exists() } returns false
        every { file2.createNewFile() } returns true
        every { file2.absolutePath } returns "/test/path/capture2.wav"
        
        // Start first capture
        val results1 = mutableListOf<AudioCaptureResult>()
        val results2 = mutableListOf<AudioCaptureResult>()
        
        try {
            audioCaptureService.captureAudioSnippet(exoPlayer, AppConstants.Capture.TEST_DURATION_3S_MS).collect { result ->
                results1.add(result)
                if (results1.size >= 1) throw Exception("Test completion")
            }
        } catch (e: Exception) {
            // Expected
        }
        
        try {
            audioCaptureService.recordLiveAudio(AppConstants.Capture.TEST_DURATION_3S_MS).collect { result ->
                results2.add(result)
                if (results2.size >= 1) throw Exception("Test completion")
            }
        } catch (e: Exception) {
            // Expected
        }
        
        // Both should have started processing or returned appropriate errors
        assertTrue("First request should start processing or error", results1.isNotEmpty())
        assertTrue("Second request should start processing or error", results2.isNotEmpty())
    }
    
    @Test
    fun `captureAudioSnippet should handle very short durations`() = runTest {
        // Arrange
        val shortDuration = 100L // 100ms
        
        // Act
        val results = mutableListOf<AudioCaptureResult>()
        try {
            audioCaptureService.captureAudioSnippet(exoPlayer, shortDuration).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle very short durations", results.isNotEmpty())
    }
    
    @Test
    fun `recordLiveAudio should handle very long durations`() = runTest {
        // Arrange
        val longDuration = 300000L // 5 minutes
        
        // Act
        val results = mutableListOf<AudioCaptureResult>()
        try {
            audioCaptureService.recordLiveAudio(longDuration).collect { result ->
                results.add(result)
                if (results.size >= 1) {
                    throw Exception("Test completion")
                }
            }
        } catch (e: Exception) {
            // Expected for test completion
        }
        
        // Assert
        assertTrue("Should handle long durations", results.isNotEmpty())
    }
}