package com.example.rotina.ui.formulario

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.rotina.data.TAMANHO_MAXIMO_DESCRICAO
import com.example.rotina.data.TAMANHO_MAXIMO_NOME
import com.example.rotina.ui.componentes.EstadoCarregando
import com.example.rotina.ui.componentes.EstadoMensagem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormularioHabitoScreen(
    viewModel: FormularioHabitoViewModel,
    aoVoltar: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(uiState.mensagemErro) {
        uiState.mensagemErro?.let {
            snackbar.showSnackbar(it)
            viewModel.aoMensagemExibida()
        }
    }

    // Quando o ViewModel avisar que salvou, mostra a confirmação e volta para a tela anterior
    LaunchedEffect(uiState.salvo) {
        if (uiState.salvo) {
            Toast.makeText(context, "Hábito salvo!", Toast.LENGTH_SHORT).show()
            aoVoltar()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.editando) "Editar hábito" else "Novo hábito") },
                navigationIcon = {
                    IconButton(onClick = aoVoltar) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // safeDrawing inclui o teclado: assim os campos não ficam escondidos atrás dele
        contentWindowInsets = WindowInsets.safeDrawing
    ) { paddingInterno ->
        if (uiState.carregando) {
            EstadoCarregando(Modifier.padding(paddingInterno))
            return@Scaffold
        }

        if (uiState.erroAoCarregar) {
            EstadoMensagem(
                icone = Icons.Rounded.Warning,
                titulo = "Não foi possível abrir o hábito",
                mensagem = "Ele pode ter sido excluído. Volte e tente novamente.",
                textoBotao = "Voltar",
                aoClicarBotao = aoVoltar,
                modifier = Modifier.padding(paddingInterno)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .padding(paddingInterno)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = uiState.nome,
                onValueChange = viewModel::aoMudarNome,
                label = { Text("Nome *") },
                isError = uiState.erros.nome != null,
                supportingText = {
                    Text(uiState.erros.nome ?: "${uiState.nome.trim().length}/$TAMANHO_MAXIMO_NOME")
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.descricao,
                onValueChange = viewModel::aoMudarDescricao,
                label = { Text("Descrição (opcional)") },
                isError = uiState.erros.descricao != null,
                supportingText = {
                    Text(uiState.erros.descricao ?: "${uiState.descricao.trim().length}/$TAMANHO_MAXIMO_DESCRICAO")
                },
                minLines = 2,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            SeletorMeta(
                // toIntOrNull: texto vazio (hábito novo) vira null = nenhuma opção marcada
                metaSelecionada = uiState.meta.trim().toIntOrNull(),
                erro = uiState.erros.meta,
                aoSelecionar = { meta -> viewModel.aoMudarMeta(meta.toString()) }
            )

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = viewModel::salvar,
                enabled = !uiState.salvando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (uiState.salvando) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Salvar")
                }
            }
        }
    }
}

/**
 * Seletor da meta semanal: 7 círculos (1 a 7 vezes por semana).
 * Funciona como um grupo de "radio buttons": só um pode estar marcado,
 * e o leitor de tela anuncia cada opção como "N vezes por semana".
 */
@Composable
private fun SeletorMeta(
    metaSelecionada: Int?,
    erro: String?,
    aoSelecionar: (Int) -> Unit
) {
    Column {
        Text(text = "Meta semanal *", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
        ) {
            for (opcao in 1..7) {
                val selecionada = opcao == metaSelecionada
                val corFundo by animateColorAsState(
                    targetValue = when {
                        selecionada -> MaterialTheme.colorScheme.primary
                        erro != null -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    label = "corOpcaoMeta"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(corFundo)
                        .selectable(
                            selected = selecionada,
                            onClick = { aoSelecionar(opcao) },
                            role = Role.RadioButton
                        )
                        .semantics { contentDescription = "$opcao vezes por semana" }
                ) {
                    Text(
                        text = "$opcao",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selecionada) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = erro ?: if (metaSelecionada != null) {
                "${metaSelecionada}x por semana"
            } else {
                "Quantas vezes por semana você quer fazer o hábito"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (erro != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
