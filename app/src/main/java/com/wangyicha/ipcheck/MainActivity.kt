package com.wangyicha.ipcheck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.wangyicha.ipcheck.ui.WangYiChaRoot
import com.wangyicha.ipcheck.ui.theme.WangYiChaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WangYiChaTheme {
                WangYiChaRoot(viewModel)
            }
        }
    }
}
