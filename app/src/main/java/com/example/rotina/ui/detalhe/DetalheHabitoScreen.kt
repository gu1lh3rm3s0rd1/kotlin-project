package com.example.rotina.ui.detalhe

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.rotina.data.Habito
import com.example.rotina.ui.componentes.AvatarHabito
import com.example.rotina.ui.componentes.EstadoCarregando
import com.example.rotina.ui.componentes.EstadoMensagem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalheHabitoScreen(
    viewModel: DetalheHabitoViewModel,
    aoVoltar: () -> Unit,
    aoEditar: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensagem by viewModel.mensagem.collectAsStateWithLifecycle()
    val excluido by viewModel.excluido.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(mensagem) {
        mensagem?.let {
            snackbar.showSnackbar(it)
            viewModel.aoMensagemExibida()
        }
    }

    // Só volta para a lista depois que o ViewModel confirma que o hábito foi apagado do banco
    LaunchedEffect(excluido) {
        if (excluido) aoVoltar()
    }

    // rememberSaveable mantém o diálogo aberto mesmo se a tela girar
    var mostrarDialogoExcluir by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalhes do hábito") },
                navigationIcon = {
                    IconButton(onClick = aoVoltar) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (uiState is DetalheUiState.Conteudo) {
                        IconButton(onClick = aoEditar) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar hábito")
                        }
                        IconButton(onClick = { mostrarDialogoExcluir = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Excluir hábito")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { paddingInterno ->
        val modifier = Modifier.padding(paddingInterno)

        when (val estado = uiState) {
            is DetalheUiState.Carregando -> EstadoCarregando(modifier)

            is DetalheUiState.Erro -> EstadoMensagem(
                icone = Icons.Rounded.Warning,
                titulo = "Algo deu errado",
                mensagem = "Não foi possível carregar o hábito.",
                textoBotao = "Voltar para a lista",
                aoClicarBotao = aoVoltar,
                modifier = modifier
            )

            is DetalheUiState.NaoEncontrado -> EstadoMensagem(
                icone = Icons.Rounded.Search,
                titulo = "Hábito não encontrado",
                mensagem = "Este hábito pode ter sido excluído.",
                textoBotao = "Voltar para a lista",
                aoClicarBotao = aoVoltar,
                modifier = modifier
            )

            is DetalheUiState.Conteudo -> ConteudoDetalhe(
                habito = estado.habito,
                aoMarcarFeito = { viewModel.alternarFeitoHoje() },
                modifier = modifier
            )
        }
    }

    if (mostrarDialogoExcluir) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoExcluir = false },
            title = { Text("Excluir hábito?") },
            text = { Text("Essa ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    mostrarDialogoExcluir = false
                    viewModel.excluir()
                }) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoExcluir = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun ConteudoDetalhe(
    habito: Habito,
    aoMarcarFeito: () -> Unit,
    modifier: Modifier = Modifier
) {
    val feito = habito.estaFeitoHoje()

    // verticalScroll evita que o conteúdo seja cortado com fonte grande ou tela pequena
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cabeçalho: inicial + nome + descrição
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarHabito(nome = habito.nome, feito = feito, tamanho = 64.dp)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(text = habito.nome, style = MaterialTheme.typography.headlineSmall)
                // `descricao` é opcional: só mostra quando existe
                if (!habito.descricao.isNullOrBlank()) {
                    Text(
                        text = habito.descricao,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        CartaoStatus(feito = feito)
        CartaoMeta(metaSemanal = habito.metaSemanal)

        if (feito) {
            OutlinedButton(
                onClick = aoMarcarFeito,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text("Desmarcar feito hoje")
            }
        } else {
            Button(
                onClick = aoMarcarFeito,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Marcar como feito hoje")
            }
        }
    }
}

/** Mostra se o hábito já foi feito hoje, com cor de destaque quando feito. */
@Composable
private fun CartaoStatus(feito: Boolean) {
    val corFundo by animateColorAsState(
        targetValue = if (feito) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "corStatus"
    )
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = corFundo),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (feito) Icons.Rounded.CheckCircle else Icons.Rounded.DateRange,
                contentDescription = null,
                tint = if (feito) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = if (feito) "Feito hoje" else "Pendente hoje",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (feito) "Você já cumpriu este hábito hoje." else "Marque quando concluir o hábito.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Meta semanal em texto e em 7 bolinhas (uma por dia da semana), com N destacadas. */
@Composable
private fun CartaoMeta(metaSemanal: Int) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = "Meta: ${metaSemanal}x por semana", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            // A descrição já está no texto acima, então as bolinhas são só decorativas para o TalkBack
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clearAndSetSemantics { }
            ) {
                repeat(7) { dia ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                if (dia < metaSemanal) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
        }
    }
}
