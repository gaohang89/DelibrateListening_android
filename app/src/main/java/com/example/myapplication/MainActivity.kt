package com.example.myapplication

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.myapplication.navigation.AppNavigation
import com.example.myapplication.service.MediaSessionManager
import com.example.myapplication.service.VolumeKeyHandler
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.utils.PermissionHandler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    @Inject
    lateinit var permissionHandler: PermissionHandler
    
    @Inject
    lateinit var mediaSessionManager: MediaSessionManager
    
    @Inject
    lateinit var volumeKeyHandler: VolumeKeyHandler
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Setup permission launcher
        permissionHandler.setupPermissionLauncher(this)
        
        // Initialize MediaSession service
        mediaSessionManager.bindToService()
        lifecycle.addObserver(mediaSessionManager)
        lifecycle.addObserver(volumeKeyHandler)
        
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AppNavigation(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
    
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Handle volume key presses only for Bluetooth headset functionality
        // Phone volume keys will work normally when no Bluetooth audio is connected
        if (volumeKeyHandler.handleVolumeKeyPress(keyCode)) {
            return true // Event consumed by Bluetooth headset handler
        }
        return super.onKeyDown(keyCode, event) // Let system handle phone volume keys
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MyApplicationTheme {
        Greeting("Android")
    }
}