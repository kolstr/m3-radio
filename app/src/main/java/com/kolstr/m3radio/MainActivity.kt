package com.kolstr.m3radio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.kolstr.m3radio.ui.M3RadioApp
import com.kolstr.m3radio.ui.RadioViewModel
import com.kolstr.m3radio.ui.theme.M3RadioTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RadioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            M3RadioTheme {
                M3RadioApp(viewModel)
            }
        }
    }
}
