package com.zonepulse.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.ui.ZonePulseApp
import com.zonepulse.app.ui.theme.ZonePulseTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var operatorAccountRepository: OperatorAccountRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        operatorAccountRepository.handleAuthRedirect(intent)
        setContent {
            ZonePulseTheme {
                ZonePulseApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        operatorAccountRepository.handleAuthRedirect(intent)
    }
}
