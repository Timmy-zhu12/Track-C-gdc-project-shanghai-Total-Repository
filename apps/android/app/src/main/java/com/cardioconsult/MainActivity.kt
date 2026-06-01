package com.cardioconsult

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.cardioconsult.service.FileObserverService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { startService(Intent(this, FileObserverService::class.java)) }
        setContent {
            CardioApp()
        }
    }
}
