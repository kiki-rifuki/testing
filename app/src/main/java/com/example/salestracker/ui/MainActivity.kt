package com.example.salestracker.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SellerTrackTheme {
                App(viewModel)
            }
        }
    }
}

@Composable
fun App(viewModel: AppViewModel) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(viewModel, onNavigate = { nav.navigate(it) })
        }
        composable("names") {
            SavedNamesScreen(viewModel, onBack = { nav.popBackStack() })
        }
        composable("import") {
            ImportScreen(viewModel, onBack = { nav.popBackStack() })
        }
        composable("summary") {
            SummaryScreen(viewModel, onBack = { nav.popBackStack() })
        }
        composable("backup") {
            BackupScreen(viewModel, onBack = { nav.popBackStack() })
        }
    }
}
