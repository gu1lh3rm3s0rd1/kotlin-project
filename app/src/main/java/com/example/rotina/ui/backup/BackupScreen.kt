package com.example.rotina.ui.backup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.rotina.data.backup.ItemPrevia
import com.example.rotina.data.backup.PreviaBackup
import com.example.rotina.ui.componentes.AvatarHabito
import com.example.rotina.ui.componentes.CartaoSecao
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Tipos aceitos no seletor. Alguns gerenciadores de arquivo não reconhecem .json e usam os genéricos. */
private val TIPOS_DE_ARQUIVO = arrayOf("application/json", "text/plain", "application/octet-stream")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    viewModel: BackupViewModel,
    aoVoltar: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val totalHabitos by viewModel.totalHabitos.collectAsStateWithLifecycle()

    // Seletores de arquivo do Android (Storage Access Framework): o usuário escolhe onde salvar
    // ou qual arquivo abrir, e o app recebe só o endereço (Uri) daquele arquivo.
    val seletorParaExportar = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportar(uri.toString()) } // null = usuário cancelou

    val seletorParaImportar = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importar(uri.toString()) }

    val estado = uiState
    val emPrevia = estado is BackupUiState.Previa

    // Na prévia, o "voltar" do Android fecha a prévia em vez de sair da tela
    BackHandler(enabled = emPrevia) { viewModel.voltarAoInicio() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (emPrevia) "Conferir backup" else "Backup dos hábitos") },
                navigationIcon = {
                    IconButton(onClick = { if (emPrevia) viewModel.voltarAoInicio() else aoVoltar() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        bottomBar = {
            if (estado is BackupUiState.Previa) {
                BarraDeRestauracao(
                    previa = estado.previa,
                    aoAdicionar = viewModel::restaurarAdicionando,
                    aoSubstituir = viewModel::pedirSubstituicao,
                    aoCancelar = viewModel::voltarAoInicio
                )
            }
        }
    ) { paddingInterno ->
        val modifier = Modifier.padding(paddingInterno)

        if (estado is BackupUiState.Previa) {
            ConteudoPrevia(previa = estado.previa, modifier = modifier)
        } else {
            ConteudoInicial(
                estado = estado,
                totalHabitos = totalHabitos,
                aoExportar = { seletorParaExportar.launch("constancia-backup-${LocalDate.now()}.json") },
                aoImportar = { seletorParaImportar.launch(TIPOS_DE_ARQUIVO) },
                aoFecharAviso = viewModel::voltarAoInicio,
                modifier = modifier
            )
        }
    }

    if (estado is BackupUiState.Previa && estado.confirmandoSubstituicao) {
        DialogoSubstituir(
            previa = estado.previa,
            aoConfirmar = viewModel::confirmarSubstituicao,
            aoCancelar = viewModel::cancelarSubstituicao
        )
    }
}

/** Tela inicial: cartões de exportar e importar, com o aviso da última operação em cima. */
@Composable
private fun ConteudoInicial(
    estado: BackupUiState,
    totalHabitos: Int,
    aoExportar: () -> Unit,
    aoImportar: () -> Unit,
    aoFecharAviso: () -> Unit,
    modifier: Modifier = Modifier
) {
    val processando = estado is BackupUiState.Processando

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (estado) {
            is BackupUiState.Processando -> CartaoProcessando(estado.mensagem)
            is BackupUiState.Sucesso -> CartaoAviso(
                icone = Icons.Rounded.CheckCircle,
                mensagem = estado.mensagem,
                corFundo = MaterialTheme.colorScheme.primaryContainer,
                corConteudo = MaterialTheme.colorScheme.onPrimaryContainer,
                aoFechar = aoFecharAviso
            )
            is BackupUiState.Erro -> CartaoAviso(
                icone = Icons.Rounded.Warning,
                mensagem = estado.mensagem,
                corFundo = MaterialTheme.colorScheme.errorContainer,
                corConteudo = MaterialTheme.colorScheme.onErrorContainer,
                aoFechar = aoFecharAviso
            )
            is BackupUiState.ArquivoVazio -> CartaoAviso(
                icone = Icons.Rounded.Info,
                mensagem = "Este backup não tem nenhum hábito para restaurar.",
                corFundo = MaterialTheme.colorScheme.secondaryContainer,
                corConteudo = MaterialTheme.colorScheme.onSecondaryContainer,
                aoFechar = aoFecharAviso
            )
            else -> Unit
        }

        CartaoSecao(icone = Icons.Rounded.Share, titulo = "Exportar") {
            Text(
                text = "Salva todos os seus hábitos em um arquivo .json. Guarde o arquivo para " +
                    "restaurar depois ou levar seus hábitos para outro celular.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = aoExportar,
                enabled = totalHabitos > 0 && !processando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (totalHabitos > 0) "Exportar ${plural(totalHabitos, "hábito", "hábitos")}"
                    else "Não há hábitos para exportar"
                )
            }
        }

        CartaoSecao(icone = Icons.Rounded.Refresh, titulo = "Importar") {
            Text(
                text = "Escolha um arquivo de backup. Você vai conferir os hábitos antes de " +
                    "confirmar: nada é alterado até lá.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = aoImportar,
                enabled = !processando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Escolher arquivo de backup")
            }
        }
    }
}

@Composable
private fun CartaoProcessando(mensagem: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = mensagem, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Aviso de sucesso, erro ou arquivo vazio, com botão para fechar. */
@Composable
private fun CartaoAviso(
    icone: ImageVector,
    mensagem: String,
    corFundo: Color,
    corConteudo: Color,
    aoFechar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = corFundo, contentColor = corConteudo)
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(imageVector = icone, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Text(text = mensagem, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
            TextButton(onClick = aoFechar, modifier = Modifier.align(Alignment.End)) {
                Text("OK", color = corConteudo)
            }
        }
    }
}

/** Prévia: resumo do arquivo e a lista de hábitos (LazyColumn), cada um marcado como novo ou existente. */
@Composable
private fun ConteudoPrevia(previa: PreviaBackup, modifier: Modifier = Modifier) {
    val repetidos = previa.itens.size - previa.quantidadeNovos
    val data = previa.geradoEm.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "resumo") {
            CartaoSecao(icone = Icons.Rounded.Info, titulo = "Backup de $data") {
                Text(
                    text = "${plural(previa.itens.size, "hábito", "hábitos")} no arquivo: " +
                        "${plural(previa.quantidadeNovos, "novo", "novos")} e " +
                        "${plural(repetidos, "já existe", "já existem")} no celular.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Nada foi alterado ainda. Escolha abaixo como restaurar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // Os hábitos do arquivo ainda não têm id (o Room gera ao gravar), então a chave é a posição
        itemsIndexed(previa.itens, key = { indice, _ -> indice }) { _, item ->
            ItemPreviaBackup(item)
        }
    }
}

@Composable
private fun ItemPreviaBackup(item: ItemPrevia) {
    val habito = item.habito
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarHabito(nome = habito.nome, feito = false, tamanho = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habito.nome,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    // descricao é opcional: só aparece depois da meta quando existe
                    text = listOfNotNull("Meta: ${habito.metaSemanal}x por semana", habito.descricao)
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            EtiquetaPrevia(jaExiste = item.jaExiste)
        }
    }
}

/** Etiqueta "Novo" (destaque) ou "Já existe" (neutra). */
@Composable
private fun EtiquetaPrevia(jaExiste: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (jaExiste) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primary,
        contentColor = if (jaExiste) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
    ) {
        Text(
            text = if (jaExiste) "Já existe" else "Novo",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/** Botões fixos no rodapé da prévia. "Adicionar" é a opção principal (segura). */
@Composable
private fun BarraDeRestauracao(
    previa: PreviaBackup,
    aoAdicionar: () -> Unit,
    aoSubstituir: () -> Unit,
    aoCancelar: () -> Unit
) {
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = aoAdicionar,
                enabled = previa.quantidadeNovos > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (previa.quantidadeNovos > 0) {
                        "Adicionar ${plural(previa.quantidadeNovos, "hábito novo", "hábitos novos")}"
                    } else {
                        "Nenhum hábito novo para adicionar"
                    }
                )
            }
            OutlinedButton(
                onClick = aoSubstituir,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Substituir tudo")
            }
            TextButton(onClick = aoCancelar, modifier = Modifier.fillMaxWidth()) {
                Text("Cancelar")
            }
        }
    }
}

@Composable
private fun DialogoSubstituir(
    previa: PreviaBackup,
    aoConfirmar: () -> Unit,
    aoCancelar: () -> Unit
) {
    val doBackup = plural(previa.itens.size, "hábito do backup", "hábitos do backup")
    val texto = if (previa.totalAtuais > 0) {
        plural(
            previa.totalAtuais,
            "hábito atual será apagado e trocado por",
            "hábitos atuais serão apagados e trocados por"
        ) + " $doBackup. Essa ação não pode ser desfeita."
    } else {
        "Você ainda não tem hábitos. Serão gravados $doBackup."
    }

    AlertDialog(
        onDismissRequest = aoCancelar,
        icon = { Icon(Icons.Rounded.Warning, contentDescription = null) },
        title = { Text("Substituir todos os hábitos?") },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = aoConfirmar) {
                Text("Substituir", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = aoCancelar) { Text("Cancelar") }
        }
    )
}
