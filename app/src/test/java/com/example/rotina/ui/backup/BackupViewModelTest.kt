package com.example.rotina.ui.backup

import com.example.rotina.MainDispatcherRule
import com.example.rotina.data.FakeHabitoDao
import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoRepository
import com.example.rotina.data.backup.BackupJson
import com.example.rotina.data.backup.BackupRepository
import com.example.rotina.data.backup.FakeArquivosBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeHabitoDao()
    private val arquivos = FakeArquivosBackup()
    // Dispatchers.Unconfined: a conversão do JSON roda na hora, sem trocar de thread no teste
    private val backupRepository = BackupRepository(dao, arquivos, Dispatchers.Unconfined)
    // by lazy: só cria no primeiro uso, já dentro do teste, depois que a MainDispatcherRule
    // trocou a thread principal (o ViewModel usa viewModelScope ao ser criado)
    private val viewModel by lazy { BackupViewModel(backupRepository, HabitoRepository(dao)) }

    private suspend fun cadastrar(vararg nomes: String) =
        nomes.forEach { dao.inserir(Habito(nome = it, descricao = null, metaSemanal = 3)) }

    private fun arquivoCom(vararg nomes: String) {
        arquivos.arquivos["backup.json"] =
            BackupJson.gerar(nomes.map { Habito(nome = it, descricao = null, metaSemanal = 4) })
    }

    @Test
    fun comecaOcioso_eContaOsHabitosParaHabilitarExportar() = runTest {
        cadastrar("Ler", "Meditar")
        // O total só é calculado enquanto alguém observa (como a tela faz)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.totalHabitos.collect {} }

        assertEquals(BackupUiState.Ocioso, viewModel.uiState.value)
        assertEquals(2, viewModel.totalHabitos.value)
    }

    @Test
    fun exportar_mostraSucessoComAQuantidade() = runTest {
        cadastrar("Ler", "Meditar")

        viewModel.exportar("backup.json")

        assertEquals(BackupUiState.Sucesso("Backup salvo com 2 hábitos."), viewModel.uiState.value)
        assertTrue(arquivos.arquivos.containsKey("backup.json"))
    }

    @Test
    fun falhaAoExportar_mostraErroSemDetalhesTecnicos() = runTest {
        cadastrar("Ler")
        arquivos.falharAoEscrever = true

        viewModel.exportar("backup.json")

        assertEquals(BackupUiState.Erro("Não foi possível salvar o arquivo de backup."), viewModel.uiState.value)
    }

    @Test
    fun importar_mostraPreviaSemGravarNada() = runTest {
        cadastrar("Ler")
        arquivoCom("ler", "Meditar")

        viewModel.importar("backup.json")

        val estado = viewModel.uiState.value as BackupUiState.Previa
        assertEquals(listOf(true, false), estado.previa.itens.map { it.jaExiste })
        assertFalse(estado.confirmandoSubstituicao)
        assertEquals(listOf("Ler"), dao.salvos.map { it.nome }) // nada gravado
    }

    @Test
    fun arquivoInvalido_mostraAMensagemDaValidacao() = runTest {
        arquivos.arquivos["backup.json"] = "isto não é um backup"

        viewModel.importar("backup.json")

        assertEquals(
            BackupUiState.Erro("O arquivo não é um backup válido do Constância."),
            viewModel.uiState.value
        )
    }

    @Test
    fun arquivoQueNaoAbre_mostraErroGenerico() = runTest {
        viewModel.importar("nao-existe.json")

        assertEquals(BackupUiState.Erro("Não foi possível ler o arquivo."), viewModel.uiState.value)
    }

    @Test
    fun backupSemHabitos_mostraArquivoVazio() = runTest {
        arquivoCom()

        viewModel.importar("backup.json")

        assertEquals(BackupUiState.ArquivoVazio, viewModel.uiState.value)
    }

    @Test
    fun adicionar_gravaSoOsNovosEInformaOsMantidos() = runTest {
        cadastrar("Ler")
        arquivoCom("LER", "Meditar", "Caminhar")
        viewModel.importar("backup.json")

        viewModel.restaurarAdicionando()

        assertEquals(
            BackupUiState.Sucesso("2 hábitos adicionados. 1 já existia e foi mantido."),
            viewModel.uiState.value
        )
        assertEquals(listOf("Ler", "Meditar", "Caminhar"), dao.salvos.map { it.nome })
    }

    @Test
    fun substituir_soGravaDepoisDeConfirmar() = runTest {
        cadastrar("Antigo 1", "Antigo 2")
        arquivoCom("Meditar")
        viewModel.importar("backup.json")

        // Confirmar sem ter pedido não faz nada
        viewModel.confirmarSubstituicao()
        assertEquals(listOf("Antigo 1", "Antigo 2"), dao.salvos.map { it.nome })

        // Pedir abre a confirmação, mas ainda não grava
        viewModel.pedirSubstituicao()
        assertTrue((viewModel.uiState.value as BackupUiState.Previa).confirmandoSubstituicao)
        assertEquals(2, dao.salvos.size)

        viewModel.confirmarSubstituicao()

        assertEquals(listOf("Meditar"), dao.salvos.map { it.nome })
        assertEquals(
            BackupUiState.Sucesso("Hábitos substituídos: 1 hábito restaurado."),
            viewModel.uiState.value
        )
    }

    @Test
    fun cancelarSubstituicao_voltaParaAPreviaSemGravar() = runTest {
        cadastrar("Antigo")
        arquivoCom("Meditar")
        viewModel.importar("backup.json")
        viewModel.pedirSubstituicao()

        viewModel.cancelarSubstituicao()

        assertFalse((viewModel.uiState.value as BackupUiState.Previa).confirmandoSubstituicao)
        assertEquals(listOf("Antigo"), dao.salvos.map { it.nome })
    }

    @Test
    fun falhaAoRestaurar_mostraErroENaoAlteraOBanco() = runTest {
        cadastrar("Antigo")
        arquivoCom("Meditar")
        viewModel.importar("backup.json")
        dao.falharAoGravar = true

        viewModel.pedirSubstituicao()
        viewModel.confirmarSubstituicao()

        assertEquals(
            BackupUiState.Erro("Não foi possível restaurar o backup. Nenhum hábito foi alterado."),
            viewModel.uiState.value
        )
        assertEquals(listOf("Antigo"), dao.salvos.map { it.nome })
    }

    @Test
    fun voltarAoInicio_fechaPreviaEAvisos() = runTest {
        arquivoCom("Meditar")
        viewModel.importar("backup.json")

        viewModel.voltarAoInicio()

        assertEquals(BackupUiState.Ocioso, viewModel.uiState.value)
        assertTrue(dao.salvos.isEmpty())
    }
}
