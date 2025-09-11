package com.example.myapplication.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PermissionHandler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    companion object {
        private val AUDIO_FILE_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        
        private val RECORD_AUDIO_PERMISSIONS = arrayOf(Manifest.permission.RECORD_AUDIO)
    }
    
    private var permissionLauncher: ActivityResultLauncher<Array<String>>? = null
    private var onPermissionResult: ((Boolean) -> Unit)? = null
    
    fun setupPermissionLauncher(activity: ComponentActivity) {
        permissionLauncher = activity.registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val allGranted = permissions.values.all { it }
            onPermissionResult?.invoke(allGranted)
            onPermissionResult = null
        }
    }
    
    fun hasAudioPermissions(): Boolean {
        return AUDIO_FILE_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    
    fun requestAudioPermissions(onResult: (Boolean) -> Unit) {
        if (hasAudioPermissions()) {
            onResult(true)
            return
        }
        
        onPermissionResult = onResult
        permissionLauncher?.launch(AUDIO_FILE_PERMISSIONS)
    }
    
    fun requestRecordAudioPermission(onResult: (Boolean) -> Unit) {
        if (hasRecordAudioPermission()) {
            onResult(true)
            return
        }
        
        onPermissionResult = onResult
        permissionLauncher?.launch(RECORD_AUDIO_PERMISSIONS)
    }
    
    fun getRequiredPermissions(): Array<String> {
        return AUDIO_FILE_PERMISSIONS
    }
    
    fun shouldShowRationale(activity: ComponentActivity): Boolean {
        return AUDIO_FILE_PERMISSIONS.any { permission ->
            activity.shouldShowRequestPermissionRationale(permission)
        }
    }
    
    fun shouldShowRecordAudioRationale(activity: ComponentActivity): Boolean {
        return activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
    }
}