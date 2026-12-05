package com.example.rotina.data.backup

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoDao
import com.example.rotina.data.RotinaDatabase
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fluxo completo do backup no aparelho: Room de verdade (em memória) +
 * leitura/escrita de arquivo de verdade pelo ContentResolver.
 */
@RunWith(AndroidJUnit4::class)
class BackupComRoomTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: RotinaDatabase
    private lateinit var dao: HabitoDao
    private lateinit var repository: BackupRepository
    private lateinit var arquivo: File

    @Before
    fun preparar() {
        database = Room.inMemoryDatabaseBuilder(context, RotinaDatabase::class.java).build()
        dao = database.habitoDao()
        repository = BackupRepository(dao, ArquivosBackupAndroid(context.contentResolver))
        arquivo = File(context.cacheDir, "backup-teste.json")
    }

    @After
    fun limpar() {
        database.close()
        arquivo.delete()
    }

    private val endereco: String get() = Uri.fromFile(arquivo).toString()

    @Test
    fun exportarApagarEImportar_restauraOsHabitosNoBanco() = runBlocking {
        val hoje = LocalDate.now().toEpochDay()
        dao.inserir(Habito(nome = "Ler", descricao = null, metaSemanal = 5))
        dao.inserir(Habito(nome = "Meditar", descricao = "Antes de dormir", metaSemanal = 4, ultimoDiaFeito = hoje))
        val originais = dao.listarTodos().first()

        assertEquals(2, repository.exportar(endereco))
        dao.excluirTodos()

        val previa = repository.lerPrevia(endereco)
        assertEquals(2, previa.quantidadeNovos)
        repository.restaurar(previa, ModoRestauracao.ADICIONAR)

        // Mesmos dados (os ids são novos, gerados pelo Room)
        assertEquals(originais.map { it.copy(id = 0) }, dao.listarTodos().first().map { it.copy(id = 0) })
    }

    @Test
    fun exportarDeNovo_sobrescreveOArquivo() = runBlocking {
        dao.inserir(Habito(nome = "Ler", descricao = null, metaSemanal = 5))
        dao.inserir(Habito(nome = "Meditar", descricao = null, metaSemanal = 4))
        repository.exportar(endereco)

        dao.excluirTodos()
        dao.inserir(Habito(nome = "Caminhar", descricao = null, metaSemanal = 3))
        repository.exportar(endereco) // mesmo arquivo, conteúdo menor

        // Se o arquivo não fosse truncado ("wt"), sobraria lixo do primeiro backup e o JSON quebraria
        val previa = repository.lerPrevia(endereco)
        assertEquals(listOf("Caminhar"), previa.itens.map { it.habito.nome })
    }

    @Test
    fun arquivoGrandeDemais_ehRecusadoSemAlterarOBanco() = runBlocking {
        dao.inserir(Habito(nome = "Ler", descricao = null, metaSemanal = 5))
        arquivo.writeText("x".repeat(ArquivosBackup.TAMANHO_MAXIMO_BYTES + 1))

        try {
            repository.lerPrevia(endereco)
            fail("Era esperado BackupInvalidoException")
        } catch (e: BackupInvalidoException) {
            assertEquals("O arquivo é grande demais para ser um backup do Constância.", e.message)
        }
        assertEquals(listOf("Ler"), dao.listarTodos().first().map { it.nome })
    }

    @Test
    fun arquivoInvalido_naoAlteraOBanco() = runBlocking {
        dao.inserir(Habito(nome = "Ler", descricao = null, metaSemanal = 5))
        arquivo.writeText("""{ "versao": 1, "habitos": "não é uma lista" }""")

        try {
            repository.lerPrevia(endereco)
            fail("Era esperado BackupInvalidoException")
        } catch (e: BackupInvalidoException) {
            // esperado
        }
        assertEquals(listOf("Ler"), dao.listarTodos().first().map { it.nome })
    }
}
