package com.iglesia.cancionero

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iglesia.cancionero.ui.navigation.CancioneroRoot
import com.iglesia.cancionero.ui.theme.CancioneroTheme
import com.iglesia.cancionero.ui.viewmodel.CancioneroViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CancioneroApp

        setContent {
            val viewModel: CancioneroViewModel = viewModel(factory = CancioneroViewModel.factory(app))
            val settings by viewModel.settings.collectAsState()

            CancioneroTheme(themeMode = settings.themeMode) {
                CancioneroRoot(viewModel = viewModel)
            }
        }
    }
}
