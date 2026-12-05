package com.example.rotina.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.rotina.data.Habito
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Card de um hábito, reutilizado em cada item da lista.
 * Quando o hábito está feito hoje, o card ganha a cor de destaque (animada).
 */
@Composable
fun HabitoCard(
    habito: Habito,
    aoClicar: () -> Unit,
    aoMarcarFeito: () -> Unit,
    modifier: Modifier = Modifier
) {
    val feito = habito.estaFeitoHoje()
    val corFundo by animateColorAsState(
        targetValue = if (feito) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "corFundoCard"
    )

    Card(
        onClick = aoClicar,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = corFundo)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarHabito(nome = habito.nome, feito = feito)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habito.nome,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Meta: ${habito.metaSemanal}x por semana",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BotaoFeitoHoje(
                feito = feito,
                aoClicar = aoMarcarFeito,
                descricao = if (feito) "${habito.nome}: feito hoje" else "${habito.nome}: pendente"
            )
        }
    }
}

/** Círculo com a inicial do hábito. */
@Composable
fun AvatarHabito(
    nome: String,
    feito: Boolean,
    modifier: Modifier = Modifier,
    tamanho: Dp = 44.dp
) {
    val corFundo by animateColorAsState(
        targetValue = if (feito) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        label = "corAvatar"
    )
    val corTexto = if (feito) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    // firstOrNull devolve null para nome vazio: nesse caso mostra "?"
    val inicial = nome.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        modifier = modifier
            .size(tamanho)
            .clip(CircleShape)
            .background(corFundo),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = inicial,
            style = if (tamanho > 48.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = corTexto
        )
    }
}

/**
 * Botão redondo de "feito hoje". A área de toque tem 48dp (mínimo recomendado)
 * e a descrição é lida pelo leitor de tela (TalkBack).
 */
@Composable
fun BotaoFeitoHoje(
    feito: Boolean,
    aoClicar: () -> Unit,
    descricao: String,
    modifier: Modifier = Modifier
) {
    // Pequeno "pulo" do ícone ao marcar
    val escala by animateFloatAsState(targetValue = if (feito) 1f else 0.8f, label = "escalaCheck")

    FilledIconToggleButton(
        checked = feito,
        onCheckedChange = { aoClicar() },
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.outline,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier.semantics { contentDescription = descricao }
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            modifier = Modifier.scale(escala)
        )
    }
}

/** Cartão no topo da lista com a data e o progresso do dia. */
@Composable
fun ResumoDoDia(feitos: Int, total: Int, modifier: Modifier = Modifier) {
    val progresso by animateFloatAsState(
        targetValue = if (total == 0) 0f else feitos.toFloat() / total,
        label = "progressoDoDia"
    )
    val mensagem = when {
        total > 0 && feitos == total -> "Tudo feito hoje. Mandou bem!"
        feitos == 0 -> "Bora começar o dia?"
        else -> "Continue assim, falta pouco."
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = dataDeHojeFormatada(), style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$feitos de $total feitos hoje",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progresso },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f),
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = mensagem, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Ex.: "Sábado, 5 de dezembro". */
private fun dataDeHojeFormatada(): String {
    val formato = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR"))
    return LocalDate.now().format(formato).replaceFirstChar { it.uppercaseChar() }
}

/**
 * Card de uma seção, com ícone, título e conteúdo livre.
 * Mesma ideia do MediaTrackerCard do material da disciplina, no visual do Constância.
 */
@Composable
fun CartaoSecao(
    icone: ImageVector,
    titulo: String,
    modifier: Modifier = Modifier,
    conteudo: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text(text = titulo, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(8.dp))
            conteudo()
        }
    }
}

@Composable
fun EstadoCarregando(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = "Carregando...", style = MaterialTheme.typography.bodyLarge)
    }
}

/** Mensagem centralizada com ícone e botão. Usada para os estados de lista vazia, erro e "não encontrado". */
@Composable
fun EstadoMensagem(
    icone: ImageVector,
    titulo: String,
    mensagem: String,
    textoBotao: String,
    aoClicarBotao: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(48.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = mensagem,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = aoClicarBotao) {
            Text(text = textoBotao)
        }
    }
}
