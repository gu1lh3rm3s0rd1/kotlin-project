package com.example.rotina.ui.formulario

import com.example.rotina.MainDispatcherRule
import com.example.rotina.data.FakeHabitoDao
import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoRepository
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FormularioHabitoViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeHabitoDao()
    private val repository = HabitoRepository(dao)

    @Test
    fun salvarComCamposInvalidos_mostraErrosENaoSalva() = runTest {
        val viewModel = FormularioHabitoViewModel(repository, habitoId = null)

        viewModel.salvar()

        val estado = viewModel.uiState.value
        assertNotNull(estado.erros.nome)
        assertNotNull(estado.erros.meta)
        assertFalse(estado.salvo)
        assertTrue(dao.salvos.isEmpty())
    }

    @Test
    fun digitarNoCampo_apagaOErroDele() = runTest {
        val viewModel = FormularioHabitoViewModel(repository, habitoId = null)
        viewModel.salvar()

        viewModel.aoMudarNome("Ler")

        assertNull(viewModel.uiState.value.erros.nome)
        assertNotNull(viewModel.uiState.value.erros.meta) // os outros erros continuam
    }

    @Test
    fun salvarHabitoNovo_gravaDadosLimposEDescricaoVaziaComoNula() = runTest {
        val viewModel = FormularioHabitoViewModel(repository, habitoId = null)
        viewModel.aoMudarNome("  Meditar  ")
        viewModel.aoMudarDescricao("   ")
        viewModel.aoMudarMeta("4")

        viewModel.salvar()

        assertTrue(viewModel.uiState.value.salvo)
        val salvo = dao.salvos.single()
        assertEquals("Meditar", salvo.nome)
        assertNull(salvo.descricao)
        assertEquals(4, salvo.metaSemanal)
    }

    @Test
    fun editar_carregaDadosExistentesEMantemFeitoHoje() = runTest {
        val hoje = LocalDate.now().toEpochDay()
        repository.salvar(
            Habito(nome = "Ler", descricao = "Antes de dormir", metaSemanal = 5, ultimoDiaFeito = hoje)
        )
        val id = dao.salvos.first().id

        val viewModel = FormularioHabitoViewModel(repository, habitoId = id)

        val estado = viewModel.uiState.value
        assertTrue(estado.editando)
        assertFalse(estado.carregando)
        assertEquals("Ler", estado.nome)
        assertEquals("Antes de dormir", estado.descricao)
        assertEquals("5", estado.meta)

        viewModel.aoMudarNome("Ler 30 minutos")
        viewModel.salvar()

        val salvo = dao.salvos.single() // não criou um hábito novo
        assertEquals("Ler 30 minutos", salvo.nome)
        assertEquals(hoje, salvo.ultimoDiaFeito) // continua marcado como feito hoje
    }

    @Test
    fun falhaAoSalvar_mostraMensagemMantemCamposELiberaOBotao() = runTest {
        val viewModel = FormularioHabitoViewModel(repository, habitoId = null)
        viewModel.aoMudarNome("Meditar")
        viewModel.aoMudarMeta("4")
        dao.falharAoGravar = true

        viewModel.salvar()

        val estado = viewModel.uiState.value
        assertEquals("Não foi possível salvar o hábito. Tente novamente.", estado.mensagemErro)
        assertFalse(estado.salvando) // botão volta a ficar ativo
        assertFalse(estado.salvo)    // não sai da tela
        assertEquals("Meditar", estado.nome) // o que foi digitado continua lá
        assertTrue(dao.salvos.isEmpty())

        viewModel.aoMensagemExibida()
        assertNull(viewModel.uiState.value.mensagemErro)

        // Tentar de novo funciona quando o problema passa
        dao.falharAoGravar = false
        viewModel.salvar()
        assertTrue(viewModel.uiState.value.salvo)
        assertEquals(1, dao.salvos.size)
    }

    @Test
    fun falhaAoCarregarEdicao_naoPermiteSalvarComoHabitoNovo() = runTest {
        repository.salvar(Habito(nome = "Ler", descricao = null, metaSemanal = 5))
        dao.falharAoBuscar = true

        val viewModel = FormularioHabitoViewModel(repository, habitoId = dao.salvos.first().id)

        assertTrue(viewModel.uiState.value.erroAoCarregar)
        assertFalse(viewModel.uiState.value.carregando)

        // Mesmo preenchendo os campos, salvar não pode criar um segundo hábito
        viewModel.aoMudarNome("Outro nome")
        viewModel.aoMudarMeta("3")
        viewModel.salvar()

        assertFalse(viewModel.uiState.value.salvo)
        assertEquals(1, dao.salvos.size)
        assertEquals("Ler", dao.salvos.first().nome)
    }

    @Test
    fun editarHabitoQueNaoExisteMais_mostraErro() = runTest {
        val viewModel = FormularioHabitoViewModel(repository, habitoId = 42)

        assertTrue(viewModel.uiState.value.erroAoCarregar)
        viewModel.salvar()
        assertTrue(dao.salvos.isEmpty())
    }
}
