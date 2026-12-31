package com.brisatv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.brisatv.app.shared.design.BrisaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as BrisaApp).container
        setContent {
            BrisaTheme { AppRoot(container) }
        }
    }
}
