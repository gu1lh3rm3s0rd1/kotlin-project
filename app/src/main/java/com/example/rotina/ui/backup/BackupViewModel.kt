package com.example.rotina.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rotina.data.HabitoRepository
import com.example.rotina.data.backup.BackupInvalidoException
import com.example.rotina.data.backup.BackupRepository
import com.example.rotina.data.backup.ModoRestauracao
import com.example.rotina.data.backup.PreviaBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Estados da tela de backup. */
sealed interface BackupUiState {
    /** Nada em andamento: mostra as opções de exportar e importar. */
    data object Ocioso : BackupUiState

    /** Loading: exportando, lendo o arquivo ou restaurando. */
    data class Processando(val mensagem: String) : BackupUiState

    /** Arquivo lido e válido. Nada foi gravado ainda: o usuário escolhe como restaurar. */
    data class Previa(
        val previa: PreviaBackup,
        val confirmandoSubstituicao: Boolean = false
    ) : BackupUiState

    /** O arquivo é válido, mas não tem nenhum hábito. */
    data object ArquivoVazio : BackupUiState

    data class Sucesso(val mensagem: String) : BackupUiState
    data class Erro(val mensagem: String) : BackupUiState
}

/**
 * Controla exportação e importação. Os arquivos chegam como texto (a Uri em String),
 * assim o ViewModel não depende de classes do Android e pode ser testado no computador.
 */
class BackupViewModel(
    private val backupRepository: BackupRepository,
    habitoRepository: HabitoRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState.Ocioso)
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    /** Quantos hábitos existem agora (para habilitar ou não o botão de exportar). */
    val totalHabitos: StateFlow<Int> = habitoRepository.listarHabitos()
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = 0)

    fun exportar(endereco: String) {
        executar(
            mensagemProcessando = "Salvando o backup...",
            mensagemErro = "Não foi possível salvar o arquivo de backup."
        ) {
            val quantidade = backupRepository.exportar(endereco)
            BackupUiState.Sucesso("Backup salvo com ${plural(quantidade, "hábito", "hábitos")}.")
        }
    }

    fun importar(endereco: String) {
        executar(
            mensagemProcessando = "Lendo o backup...",
            mensagemErro = "Não foi possível ler o arquivo."
        ) {
            val previa = backupRepository.lerPrevia(endereco)
            if (previa.itens.isEmpty()) BackupUiState.ArquivoVazio else BackupUiState.Previa(previa)
        }
    }

    /** Opção padrão: adiciona só os hábitos novos e não mexe nos existentes. */
    fun restaurarAdicionando() {
        val estado = _uiState.value as? BackupUiState.Previa ?: return
        val previa = estado.previa
        executar(
            mensagemProcessando = "Restaurando...",
            mensagemErro = "Não foi possível restaurar o backup. Nenhum hábito foi alterado."
        ) {
            val adicionados = backupRepository.restaurar(previa, ModoRestauracao.ADICIONAR)
            val ignorados = previa.itens.size - adicionados
            val mensagem = buildString {
                append(
                    if (adicionados == 0) "Nenhum hábito novo para adicionar."
                    else "${plural(adicionados, "hábito adicionado", "hábitos adicionados")}."
                )
                if (ignorados > 0) {
                    append(" ${plural(ignorados, "já existia e foi mantido", "já existiam e foram mantidos")}.")
                }
            }
            BackupUiState.Sucesso(mensagem)
        }
    }

    /** "Substituir tudo" apaga os hábitos atuais, então primeiro só abre a confirmação. */
    fun pedirSubstituicao() {
        val estado = _uiState.value as? BackupUiState.Previa ?: return
        _uiState.value = estado.copy(confirmandoSubstituicao = true)
    }

    fun cancelarSubstituicao() {
        val estado = _uiState.value as? BackupUiState.Previa ?: return
        _uiState.value = estado.copy(confirmandoSubstituicao = false)
    }

    /** Só grava se a confirmação estiver aberta (o usuário tocou em "Substituir" no diálogo). */
    fun confirmarSubstituicao() {
        val estado = _uiState.value as? BackupUiState.Previa ?: return
        if (!estado.confirmandoSubstituicao) return
        executar(
            mensagemProcessando = "Restaurando...",
            mensagemErro = "Não foi possível restaurar o backup. Nenhum hábito foi alterado."
        ) {
            val quantidade = backupRepository.restaurar(estado.previa, ModoRestauracao.SUBSTITUIR)
            BackupUiState.Sucesso(
                "Hábitos substituídos: ${plural(quantidade, "hábito restaurado", "hábitos restaurados")}."
            )
        }
    }

    /** Fecha a prévia, o aviso de sucesso ou o erro e volta para as opções iniciais. */
    fun voltarAoInicio() {
        if (_uiState.value !is BackupUiState.Processando) {
            _uiState.value = BackupUiState.Ocioso
        }
    }

    /**
     * Roda uma operação mostrando loading e transforma o resultado (ou a falha) no próximo estado.
     * Ignora o pedido se outra operação já estiver em andamento (ex.: toque duplo).
     */
    private fun executar(
        mensagemProcessando: String,
        mensagemErro: String,
        operacao: suspend () -> BackupUiState
    ) {
        if (_uiState.value is BackupUiState.Processando) return
        _uiState.value = BackupUiState.Processando(mensagemProcessando)

        viewModelScope.launch {
            _uiState.value = try {
                operacao()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupInvalidoException) {
                // Mensagem já pensada para o usuário (ex.: "O hábito nº 2 é inválido...")
                BackupUiState.Erro(e.message ?: mensagemErro)
            } catch (e: Exception) {
                // Outros erros (arquivo sem permissão, disco cheio...): mensagem genérica,
                // sem detalhes técnicos nem caminho do arquivo
                BackupUiState.Erro(mensagemErro)
            }
        }
    }
}

/** plural(1, "hábito", "hábitos") = "1 hábito"; plural(3, ...) = "3 hábitos". */
internal fun plural(quantidade: Int, singular: String, plural: String): String =
    "$quantidade ${if (quantidade == 1) singular else plural}"
