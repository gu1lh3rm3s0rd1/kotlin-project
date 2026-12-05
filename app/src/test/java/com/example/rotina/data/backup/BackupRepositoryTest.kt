package com.example.rotina.data.backup

import com.example.rotina.data.FakeHabitoDao
import com.example.rotina.data.Habito
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Arquivos "de mentira": guarda o texto de cada endereço num mapa em memória. */
private class FakeArquivosBackup : ArquivosBackup {
    val arquivos = mutableMapOf<String, String>()

    override suspend fun lerTexto(endereco: String): String =
        arquivos[endereco] ?: throw java.io.IOException("Arquivo não existe")

    override suspend fun escreverTexto(endereco: String, texto: String) {
        arquivos[endereco] = texto
    }
}

class BackupRepositoryTest {

    private val dao = FakeHabitoDao()
    private val arquivos = FakeArquivosBackup()
    private val repository = BackupRepository(dao, arquivos)
    private val hoje = LocalDate.now().toEpochDay()

    private suspend fun cadastrar(vararg habitos: Habito) = habitos.forEach { dao.inserir(it) }

    /** Espera que o bloco lance BackupInvalidoException. */
    private suspend fun esperarBackupInvalido(bloco: suspend () -> Unit) {
        try {
            bloco()
            fail("Era esperado BackupInvalidoException")
        } catch (e: BackupInvalidoException) {
            // esperado
        }
    }

    @Test
    fun exportar_gravaTodosOsHabitosNoArquivo() = runTest {
        cadastrar(
            Habito(nome = "Ler", descricao = null, metaSemanal = 5),
            Habito(nome = "Meditar", descricao = "Antes de dormir", metaSemanal = 4, ultimoDiaFeito = hoje)
        )

        val quantidade = repository.exportar("backup.json")

        assertEquals(2, quantidade)
        val lido = BackupJson.ler(arquivos.arquivos.getValue("backup.json"))
        assertEquals(listOf("Ler", "Meditar"), lido.habitos.map { it.nome })
        assertEquals(hoje, lido.habitos[1].ultimoDiaFeito)
    }

    @Test
    fun exportarEImportarEmOutroAparelho_restauraTudo() = runTest {
        cadastrar(
            Habito(nome = "Ler", descricao = null, metaSemanal = 5),
            Habito(nome = "Meditar", descricao = "Antes de dormir", metaSemanal = 4, ultimoDiaFeito = hoje)
        )
        repository.exportar("backup.json")

        // "Outro aparelho": banco vazio, mesmo arquivo
        val outroDao = FakeHabitoDao()
        val outroRepository = BackupRepository(outroDao, arquivos)
        val previa = outroRepository.lerPrevia("backup.json")
        val gravados = outroRepository.restaurar(previa, ModoRestauracao.ADICIONAR)

        assertEquals(2, gravados)
        assertEquals(dao.salvos.map { it.copy(id = 0) }, outroDao.salvos.map { it.copy(id = 0) })
    }

    @Test
    fun previa_marcaRepetidosIgnorandoMaiusculasEEspacos_eNaoGravaNada() = runTest {
        cadastrar(Habito(nome = "Beber Água", descricao = null, metaSemanal = 7))
        arquivos.arquivos["backup.json"] = BackupJson.gerar(
            listOf(
                Habito(nome = "  beber água ", descricao = null, metaSemanal = 3),
                Habito(nome = "Meditar", descricao = null, metaSemanal = 4)
            )
        )

        val previa = repository.lerPrevia("backup.json")

        assertEquals(listOf(true, false), previa.itens.map { it.jaExiste })
        assertEquals(1, previa.quantidadeNovos)
        assertEquals(1, previa.totalAtuais)
        assertEquals(1, dao.salvos.size) // a prévia não grava nada
    }

    @Test
    fun adicionar_pulaRepetidosENaoAlteraOsExistentes() = runTest {
        cadastrar(Habito(nome = "Ler", descricao = "Original", metaSemanal = 3, ultimoDiaFeito = hoje))
        arquivos.arquivos["backup.json"] = BackupJson.gerar(
            listOf(
                Habito(nome = "LER", descricao = "Do backup", metaSemanal = 7),
                Habito(nome = "Meditar", descricao = null, metaSemanal = 4)
            )
        )

        val previa = repository.lerPrevia("backup.json")
        val gravados = repository.restaurar(previa, ModoRestauracao.ADICIONAR)

        assertEquals(1, gravados)
        assertEquals(listOf("Ler", "Meditar"), dao.salvos.map { it.nome })
        val ler = dao.salvos.first { it.nome == "Ler" }
        assertEquals("Original", ler.descricao) // o existente não foi tocado
        assertEquals(3, ler.metaSemanal)
        assertEquals(hoje, ler.ultimoDiaFeito)
    }

    @Test
    fun substituir_trocaTodosOsHabitos() = runTest {
        cadastrar(
            Habito(nome = "Antigo 1", descricao = null, metaSemanal = 1),
            Habito(nome = "Antigo 2", descricao = null, metaSemanal = 2)
        )
        arquivos.arquivos["backup.json"] = BackupJson.gerar(
            listOf(Habito(nome = "Meditar", descricao = null, metaSemanal = 4))
        )

        val previa = repository.lerPrevia("backup.json")
        val gravados = repository.restaurar(previa, ModoRestauracao.SUBSTITUIR)

        assertEquals(1, gravados)
        assertEquals(listOf("Meditar"), dao.salvos.map { it.nome })
    }

    @Test
    fun arquivoInvalido_naoAlteraOBanco() = runTest {
        cadastrar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        arquivos.arquivos["backup.json"] = """{ "versao": 1, "geradoEm": "2026-12-05", "habitos": [ { "nome": "X" } ] }"""

        esperarBackupInvalido { repository.lerPrevia("backup.json") }

        assertEquals(listOf("Ler"), dao.salvos.map { it.nome })
    }

    @Test
    fun falhaAoGravarNaRestauracao_naoAlteraOBanco() = runTest {
        cadastrar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        arquivos.arquivos["backup.json"] = BackupJson.gerar(
            listOf(Habito(nome = "Meditar", descricao = null, metaSemanal = 4))
        )
        val previa = repository.lerPrevia("backup.json")
        dao.falharAoGravar = true

        for (modo in ModoRestauracao.entries) {
            try {
                repository.restaurar(previa, modo)
                fail("Era esperada uma falha ao gravar ($modo)")
            } catch (e: IllegalStateException) {
                // esperado
            }
            assertEquals(listOf("Ler"), dao.salvos.map { it.nome })
        }
    }

    @Test
    fun adicionarSemNovos_naoGravaENaoFalha() = runTest {
        cadastrar(Habito(nome = "Ler", descricao = null, metaSemanal = 3))
        arquivos.arquivos["backup.json"] = BackupJson.gerar(
            listOf(Habito(nome = "ler", descricao = null, metaSemanal = 3))
        )

        val previa = repository.lerPrevia("backup.json")
        assertFalse(previa.itens.any { !it.jaExiste })

        assertEquals(0, repository.restaurar(previa, ModoRestauracao.ADICIONAR))
        assertTrue(dao.salvos.size == 1)
    }
}
