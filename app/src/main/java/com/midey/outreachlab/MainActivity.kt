package com.midey.outreachlab

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import com.midey.outreachlab.ui.OutreachLabRoot
import com.midey.outreachlab.ui.OutreachViewModel
import com.midey.outreachlab.ui.theme.OutreachLabTheme

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val vm = ViewModelProvider(this)[OutreachViewModel::class.java]

        setContent {
            val state by vm.state.collectAsState()
            OutreachLabTheme(
                themeMode = state.appearance.themeMode,
                materialYouEnabled = state.appearance.materialYouEnabled,
                presetIndex = state.appearance.presetIndex,
                customPrimaryHex = state.appearance.customPrimaryHex,
                customActionHex = state.appearance.customActionHex
            ) {
                OutreachLabRoot(vm = vm)
            }
        }
    }
}
