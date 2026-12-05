package com.example.rotina.data.backup

import com.example.rotina.data.Habito
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {

    private val hoje = LocalDate.of(2026, 12, 5)

    private val habitos = listOf(
        Habito(id = 5, nome = "Beber água", descricao = "Garrafa por perto", metaSemanal = 7, ultimoDiaFeito = hoje.toEpochDay()),
        Habito(id = 9, nome = "Ler 20 minutos", descricao = null, metaSemanal = 5, ultimoDiaFeito = null)
    )

    /** Monta um JSON de backup com o conteúdo de "habitos" informado. */
    private fun backupCom(habitosJson: String, versao: Int = 1) =
        """{ "versao": $versao, "geradoEm": "2026-12-05", "habitos": [ $habitosJson ] }"""

    @Test
    fun gerarELer_idaEVoltaPreservaOsDadosEOsNulos() {
        val texto = BackupJson.gerar(habitos, hoje)

        val lido = BackupJson.ler(texto)

        assertEquals(hoje, lido.geradoEm)
        assertEquals(2, lido.habitos.size)
        // O id não vai para o arquivo: volta como 0 (o Room gera um novo ao gravar)
        assertEquals(habitos.map { it.copy(id = 0) }, lido.habitos)
        assertNull(lido.habitos[1].descricao)
        assertNull(lido.habitos[1].ultimoDiaFeito)
    }

    @Test
    fun gerar_criaJsonLegivelComCamposNulosESemId() {
        val texto = BackupJson.gerar(habitos, hoje)

        assertTrue(texto.contains("\"versao\": 1"))
        assertTrue(texto.contains("\"geradoEm\": \"2026-12-05\""))
        assertTrue(texto.contains("\"ultimoDiaFeito\": \"2026-12-05\""))
        assertTrue(texto.contains("\"descricao\": null"))
        assertFalse(texto.contains("\"id\""))
    }

    @Test
    fun backupSemHabitos_ehValidoEVazio() {
        val lido = BackupJson.ler(BackupJson.gerar(emptyList(), hoje))

        assertTrue(lido.habitos.isEmpty())
    }

    @Test
    fun camposOpcionaisAusentes_viramNulos() {
        val lido = BackupJson.ler(backupCom("""{ "nome": "Meditar", "metaSemanal": 4 }"""))

        assertNull(lido.habitos.single().descricao)
        assertNull(lido.habitos.single().ultimoDiaFeito)
    }

    @Test
    fun camposDesconhecidos_saoIgnorados() {
        val texto = backupCom("""{ "nome": "Meditar", "metaSemanal": 4, "cor": "azul" }""")

        assertEquals("Meditar", BackupJson.ler(texto).habitos.single().nome)
    }

    @Test
    fun descricaoEmBranco_viraNula_eNomeSemEspacosNasPontas() {
        val lido = BackupJson.ler(backupCom("""{ "nome": "  Meditar ", "descricao": "   ", "metaSemanal": 4 }"""))

        assertEquals("Meditar", lido.habitos.single().nome)
        assertNull(lido.habitos.single().descricao)
    }

    @Test
    fun jsonMalformado_eTextoVazio_saoInvalidos() {
        val erro = assertThrows(BackupInvalidoException::class.java) { BackupJson.ler("{ isto não é json") }
        assertEquals("O arquivo não é um backup válido do Constância.", erro.message)

        assertThrows(BackupInvalidoException::class.java) { BackupJson.ler("") }
    }

    @Test
    fun campoObrigatorioFaltando_ehInvalido() {
        // metaSemanal é obrigatório
        assertThrows(BackupInvalidoException::class.java) {
            BackupJson.ler(backupCom("""{ "nome": "Meditar" }"""))
        }
    }

    @Test
    fun tipoErrado_ehInvalido() {
        assertThrows(BackupInvalidoException::class.java) {
            BackupJson.ler(backupCom("""{ "nome": "Meditar", "metaSemanal": "quatro" }"""))
        }
    }

    @Test
    fun versaoDesconhecida_ehInvalida() {
        val erro = assertThrows(BackupInvalidoException::class.java) {
            BackupJson.ler(backupCom("""{ "nome": "Meditar", "metaSemanal": 4 }""", versao = 2))
        }
        assertTrue(erro.message!!.contains("versão 2"))
    }

    @Test
    fun habitoComRegraInvalida_recusaOArquivoInteiroEIndicaQualHabito() {
        val texto = backupCom(
            """{ "nome": "Meditar", "metaSemanal": 4 }, { "nome": "Ler", "metaSemanal": 9 }"""
        )

        val erro = assertThrows(BackupInvalidoException::class.java) { BackupJson.ler(texto) }

        assertEquals(
            "O hábito nº 2 (\"Ler\") é inválido. A meta deve ser de 1 a 7 vezes por semana.",
            erro.message
        )
    }

    @Test
    fun nomeCurtoDemais_ehInvalido() {
        assertThrows(BackupInvalidoException::class.java) {
            BackupJson.ler(backupCom("""{ "nome": "Ab", "metaSemanal": 4 }"""))
        }
    }

    @Test
    fun dataInvalida_ehInvalida() {
        val erro = assertThrows(BackupInvalidoException::class.java) {
            BackupJson.ler(backupCom("""{ "nome": "Meditar", "metaSemanal": 4, "ultimoDiaFeito": "31/12/2026" }"""))
        }
        assertTrue(erro.message!!.contains("data"))
    }
}
