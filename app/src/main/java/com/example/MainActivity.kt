package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.service.BlockService
import com.example.ui.DashboardScreen
import com.example.ui.LimitSetterScreen
import com.example.ui.MainViewModel
import com.example.ui.theme.MyApplicationTheme

enum class Screen {
    Dashboard,
    LimitSetter
}

class MainActivity : ComponentActivity() {
    
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Start background app tracking and blocker service
        BlockService.startService(this)

        setContent {
            MyApplicationTheme {
                var currentScreen by remember { mutableStateOf(Screen.Dashboard) }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    when (currentScreen) {
                        Screen.Dashboard -> {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToLimitSetter = { currentScreen = Screen.LimitSetter },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        Screen.LimitSetter -> {
                            LimitSetterScreen(
                                viewModel = viewModel,
                                onNavigateBack = { currentScreen = Screen.Dashboard },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }
}
