package com.example.myapplication.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.presentation.screen.AudioPlayerScreen
import com.example.myapplication.presentation.screen.ConfigurationScreen
import com.example.myapplication.presentation.screen.AILearningNotesScreen
import androidx.compose.ui.platform.LocalContext

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.AudioPlayer.route,
        modifier = modifier
    ) {
        composable(Screen.AudioPlayer.route) {
            AudioPlayerScreen(
                onNavigateToSettings = {
                    navController.navigate(Screen.Configuration.route)
                },
                onNavigateToNotes = {
                    navController.navigate(Screen.AILearningNotes.route)
                },
                onNavigateToTTSDebug = {
                    navController.navigate(Screen.TTSDebug.route)
                },
                onNavigateToTTSDiagnostic = {
                    navController.navigate(Screen.TTSDiagnostic.route)
                },
                modifier = modifier
            )
        }
        
        composable(Screen.Configuration.route) {
            ConfigurationScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                modifier = modifier
            )
        }
        
        composable(Screen.AILearningNotes.route) {
            AILearningNotesScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                modifier = modifier
            )
        }
        
        composable(Screen.TTSDebug.route) {
            val context = LocalContext.current
            // Navigate to the TTSDebugActivity instead of using composable
            LaunchedEffect(Unit) {
                val intent = android.content.Intent(context, com.example.myapplication.ui.debug.TTSDebugActivity::class.java)
                context.startActivity(intent)
                navController.popBackStack()
            }
        }
        
        composable(Screen.TTSDiagnostic.route) {
            val context = LocalContext.current
            // Navigate to the TTSDiagnosticActivity instead of using composable
            LaunchedEffect(Unit) {
                val intent = android.content.Intent(context, com.example.myapplication.TTSDiagnosticActivity::class.java)
                context.startActivity(intent)
                navController.popBackStack()
            }
        }
    }
}

sealed class Screen(val route: String) {
    object AudioPlayer : Screen("audio_player")
    object Configuration : Screen("configuration")
    object AILearningNotes : Screen("ai_learning_notes")
    object TTSDebug : Screen("tts_debug")
    object TTSDiagnostic : Screen("tts_diagnostic")
}