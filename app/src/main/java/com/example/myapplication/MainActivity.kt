package com.example.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import coil.Coil
import coil.ImageLoader
import com.example.myapplication.ui.components.DataUriFetcher
import com.example.myapplication.ui.navigation.AppNavigation
import com.example.myapplication.ui.theme.DarkBackground
import com.example.myapplication.ui.theme.MyApplicationTheme
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isImageLoaderConfigured.compareAndSet(false, true)) {
            Coil.setImageLoader {
                ImageLoader
                    .Builder(applicationContext)
                    .components {
                        add(DataUriFetcher.Factory())
                    }.build()
            }
        }
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBackground,
                ) {
                    AppNavigation()
                }
            }
        }
    }

    companion object {
        private val isImageLoaderConfigured = AtomicBoolean(false)
    }
}
