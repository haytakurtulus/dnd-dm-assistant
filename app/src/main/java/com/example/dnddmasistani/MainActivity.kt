package com.example.dnddmasistani

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.dnddmasistani.navigation.AppNavHost
import com.example.dnddmasistani.ui.theme.DnDDMAsistaniTheme

/** Uygulamanın tek Activity'si. Tüm ekranlar Compose ile AppNavHost içinde çizilir. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DnDDMAsistaniTheme {
                AppNavHost()
            }
        }
    }
}
