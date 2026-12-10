package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MotoWireDatabase
import com.example.data.HarnessRepository
import com.example.ui.MotoWireApp
import com.example.ui.MotoWireViewModel
import com.example.ui.theme.MotoWireTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      MotoWireTheme {
        val vm: MotoWireViewModel = viewModel(
          factory = viewModelFactory {
            initializer {
              val app = checkNotNull(this[APPLICATION_KEY])
              val dao = MotoWireDatabase.getInstance(app).savedHarnessDao()
              MotoWireViewModel(HarnessRepository(dao))
            }
          }
        )
        MotoWireApp(viewModel = vm)
      }
    }
  }
}
