package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.ui.screens.MitraAiScreen
import com.example.ui.theme.MitraAiTheme
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase & App Check with launch Intent BEFORE setContent or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge dark system bars
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // STEP 3: Render Compose UI
        setContent {
            MitraAiTheme {
                val chatViewModel: ChatViewModel = viewModel()
                MitraAiScreen(viewModel = chatViewModel)
            }
        }
    }
}
