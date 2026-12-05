package com.example.rotina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.rotina.ui.navegacao.Navegacao
import com.example.rotina.ui.tema.RotinaTema

/** Única Activity do app: todas as telas são Compose, navegadas com Navigation 3. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as RotinaApplication

        setContent {
            RotinaTema {
                Navegacao(repository = app.repository, backupRepository = app.backupRepository)
            }
        }
    }
}
