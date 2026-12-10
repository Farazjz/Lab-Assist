package com.farazjz.labassist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farazjz.labassist.ui.EditorScreen
import com.farazjz.labassist.ui.HomeScreen
import com.farazjz.labassist.ui.RunScreen
import com.farazjz.labassist.ui.theme.LabAssistTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LabAssistTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val appVm: AppViewModel = viewModel()
                    when (val s = appVm.screen.value) {
                        Screen.Home -> HomeScreen(appVm)
                        is Screen.Editor -> EditorScreen(appVm, s.protocolId)
                        is Screen.Run -> RunScreen(appVm, s.protocolId)
                    }
                }
            }
        }
    }
}
