package com.yichajian.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF00695C),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFB2DFDB),
                    onPrimaryContainer = Color(0xFF00251A),
                    secondary = Color(0xFF4A635F),
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFCCE8E2),
                    onSecondaryContainer = Color(0xFF05201C),
                    tertiary = Color(0xFF7A5900),
                    onTertiary = Color.White,
                    tertiaryContainer = Color(0xFFFFDF9E),
                    onTertiaryContainer = Color(0xFF261A00),
                    background = Color(0xFFF6F3EC),
                    onBackground = Color(0xFF1A1C1B),
                    surface = Color(0xFFFFFBF7),
                    onSurface = Color(0xFF1A1C1B),
                    surfaceVariant = Color(0xFFE3EEEB),
                    onSurfaceVariant = Color(0xFF41524E),
                    outline = Color(0xFF9BACAA),
                    errorContainer = Color(0xFFFFDAD6),
                    onErrorContainer = Color(0xFF410002),
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    JpDictScreen()
                }
            }
        }
    }
}
