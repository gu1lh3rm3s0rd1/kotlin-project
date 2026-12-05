package com.example.rotina.ui.sobre

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import com.example.rotina.BuildConfig
import com.example.rotina.R
import com.example.rotina.ui.componentes.CartaoSecao

/** Ano de desenvolvimento do app (aparece nas informações). */
private const val ANO = 2026
private const val AUTOR = "Guilherme Benjamim Sordi"
private const val RA = "843230"

/** O que o app permite fazer, mostrado como lista na seção "Para que serve". */
private val FUNCOES = listOf(
    "Cadastrar hábitos com uma meta semanal, de 1 a 7 vezes por semana.",
    "Marcar no dia a dia quais hábitos já foram feitos hoje.",
    "Ver o resumo do dia e o andamento de cada hábito.",
    "Guardar uma cópia dos hábitos em um arquivo de backup e restaurá-la quando precisar."
)

/**
 * Tela "Sobre o app": o que é, para que serve e as informações do app.
 * O conteúdo é fixo, então não precisa de ViewModel (não há estado nem operação assíncrona).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SobreScreen(aoVoltar: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sobre o app") },
                navigationIcon = {
                    IconButton(onClick = aoVoltar) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { paddingInterno ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingInterno)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Cabecalho()

            CartaoSecao(icone = Icons.Rounded.Info, titulo = "O que é") {
                Text(
                    text = "O Constância é um app para acompanhar hábitos do dia a dia, como " +
                        "beber água, ler ou meditar. A ideia é ajudar a criar constância: " +
                        "fazer um pouco todos os dias e ver o progresso ao longo da semana.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CartaoSecao(icone = Icons.Rounded.CheckCircle, titulo = "Para que serve") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FUNCOES.forEach { funcao -> ItemDaLista(funcao) }
                }
            }

            CartaoSecao(icone = Icons.Rounded.Person, titulo = "Informações") {
                Column {
                    LinhaDeInformacao("Versão", BuildConfig.VERSION_NAME)
                    HorizontalDivider()
                    LinhaDeInformacao("Ano", ANO.toString())
                    HorizontalDivider()
                    LinhaDeInformacao("Autor", AUTOR)
                    HorizontalDivider()
                    LinhaDeInformacao("RA", RA)
                }
            }
        }
    }
}

/** Ícone do app (o mesmo da tela inicial do Android) com o nome e o slogan. */
@Composable
private fun Cabecalho() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // O ícone do app é adaptativo (fundo + desenho), então as duas camadas são empilhadas aqui
        Box(modifier = Modifier.size(96.dp).clip(CircleShape)) {
            Image(painter = painterResource(R.drawable.ic_launcher_background), contentDescription = null)
            Image(painter = painterResource(R.drawable.ic_launcher_foreground), contentDescription = null)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Constância",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = "Um passo por dia, todos os dias.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ItemDaLista(texto: String) {
    Row {
        Text(text = "•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LinhaDeInformacao(rotulo: String, valor: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rotulo,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = valor, style = MaterialTheme.typography.bodyLarge)
    }
}
