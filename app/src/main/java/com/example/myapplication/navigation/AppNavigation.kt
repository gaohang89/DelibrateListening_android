package com.example.myapplication.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.presentation.screen.AudioPlayerScreen
import com.example.myapplication.presentation.screen.ConfigurationScreen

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
    }
}

sealed class Screen(val route: String) {
    object AudioPlayer : Screen("audio_player")
    object Configuration : Screen("configuration")
}