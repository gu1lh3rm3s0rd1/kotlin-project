package com.example.rotina.ui.detalhe

import com.example.rotina.MainDispatcherRule
import com.example.rotina.data.FakeHabitoDao
import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetalheHabitoViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeHabitoDao()
    private val repository = HabitoRepository(dao)

    @Test
    fun idInexistente_mostraNaoEncontrado() = runTest {
        val viewModel = DetalheHabitoViewModel(repository, habitoId = 99)
        // O estado só é calculado enquanto alguém observa (como a tela faz)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertEquals(DetalheUiState.NaoEncontrado, viewModel.uiState.value)
    }

    @Test
    fun marcarFeito_atualizaATelaEOBanco() = runTest {
        repository.salvar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        val viewModel = DetalheHabitoViewModel(repository, habitoId = dao.salvos.first().id)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.alternarFeitoHoje()

        val estado = viewModel.uiState.value as DetalheUiState.Conteudo
        assertTrue(estado.habito.estaFeitoHoje())
        assertTrue(dao.salvos.first().estaFeitoHoje())
    }

    @Test
    fun excluir_removeDoBancoESoDepoisAvisaParaVoltar() = runTest {
        repository.salvar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        val viewModel = DetalheHabitoViewModel(repository, habitoId = dao.salvos.first().id)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertFalse(viewModel.excluido.value)

        viewModel.excluir()

        // A tela só volta quando "excluido" vira true, e nesse momento o hábito já saiu do banco
        assertTrue(viewModel.excluido.value)
        assertTrue(dao.salvos.isEmpty())
    }

    @Test
    fun falhaAoExcluir_mostraMensagemEFicaNaTela() = runTest {
        repository.salvar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        val viewModel = DetalheHabitoViewModel(repository, habitoId = dao.salvos.first().id)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        dao.falharAoGravar = true

        viewModel.excluir()

        assertFalse(viewModel.excluido.value) // não volta para a lista
        assertNotNull(viewModel.mensagem.value)
        assertEquals(1, dao.salvos.size) // nada foi apagado

        // Depois que o problema passa, dá para tentar de novo
        dao.falharAoGravar = false
        viewModel.excluir()
        assertTrue(viewModel.excluido.value)
    }

    @Test
    fun falhaAoMarcar_mostraMensagem() = runTest {
        repository.salvar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        val viewModel = DetalheHabitoViewModel(repository, habitoId = dao.salvos.first().id)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        dao.falharAoGravar = true

        viewModel.alternarFeitoHoje()

        assertNotNull(viewModel.mensagem.value)
        assertFalse(dao.salvos.first().estaFeitoHoje())
    }

    @Test
    fun falhaAoBuscar_mostraEstadoDeErro() = runTest {
        dao.falharAoBuscar = true
        val viewModel = DetalheHabitoViewModel(repository, habitoId = 1)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertEquals(DetalheUiState.Erro, viewModel.uiState.value)
    }
}
