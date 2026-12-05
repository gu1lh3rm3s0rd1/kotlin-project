package com.example.rotina.ui.detalhe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetalheUiState {
    data object Carregando : DetalheUiState
    data object NaoEncontrado : DetalheUiState
    data object Erro : DetalheUiState
    data class Conteudo(val habito: Habito) : DetalheUiState
}

class DetalheHabitoViewModel(
    private val repository: HabitoRepository,
    habitoId: Int
) : ViewModel() {

    // Transforma o Flow do banco em um StateFlow de estados da tela.
    // Quando o hábito muda no banco (ex.: marcado como feito), a tela atualiza sozinha.
    val uiState: StateFlow<DetalheUiState> = repository.buscarHabito(habitoId)
        .map { habito ->
            if (habito == null) DetalheUiState.NaoEncontrado else DetalheUiState.Conteudo(habito)
        }
        .catch { emit(DetalheUiState.Erro) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DetalheUiState.Carregando
        )

    /** Mensagem rápida de erro (mostrada num Snackbar). null = nada para mostrar. */
    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    /**
     * Vira true quando a exclusão termina no banco. A tela observa e só então volta.
     * Se a tela voltasse antes, o ViewModel seria destruído e a exclusão poderia ser cancelada.
     */
    private val _excluido = MutableStateFlow(false)
    val excluido: StateFlow<Boolean> = _excluido.asStateFlow()

    private var excluindo = false

    fun alternarFeitoHoje() {
        val estado = uiState.value
        if (estado is DetalheUiState.Conteudo) {
            viewModelScope.launch {
                try {
                    repository.alternarFeitoHoje(estado.habito)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _mensagem.value = "Não foi possível atualizar o hábito. Tente novamente."
                }
            }
        }
    }

    fun excluir() {
        val estado = uiState.value
        // "excluindo" evita duas exclusões ao mesmo tempo (toque duplo)
        if (estado !is DetalheUiState.Conteudo || excluindo) return
        excluindo = true

        viewModelScope.launch {
            try {
                repository.excluir(estado.habito)
                _excluido.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensagem.value = "Não foi possível excluir o hábito. Tente novamente."
            } finally {
                excluindo = false
            }
        }
    }

    fun aoMensagemExibida() {
        _mensagem.value = null
    }
}
