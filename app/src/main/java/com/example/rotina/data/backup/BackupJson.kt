package com.example.rotina.data.backup

import com.example.rotina.data.Habito
import com.example.rotina.data.validarFormulario
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.serialization.json.Json

/** O conteúdo não é um backup que o app consiga restaurar. A mensagem pode ser mostrada ao usuário. */
class BackupInvalidoException(mensagem: String) : Exception(mensagem)

/** Resultado da leitura de um backup já validado. */
data class BackupLido(
    val geradoEm: LocalDate,
    val habitos: List<Habito>
)

/**
 * Converte hábitos para JSON e de volta, usando kotlinx.serialization.
 * Não acessa arquivos nem banco: só transforma texto, por isso é fácil de testar.
 */
object BackupJson {

    const val VERSAO_ATUAL = 1

    private val json = Json {
        prettyPrint = true        // arquivo legível, com quebras de linha
        encodeDefaults = true     // grava também os campos nulos (ex.: "descricao": null)
        ignoreUnknownKeys = true  // aceita campos extras de versões futuras do app
    }

    /** Serializa: lista de hábitos -> texto JSON. */
    fun gerar(habitos: List<Habito>, hoje: LocalDate = LocalDate.now()): String {
        val arquivo = BackupArquivo(
            versao = VERSAO_ATUAL,
            geradoEm = hoje.toString(),
            habitos = habitos.map { it.paraBackup() }
        )
        return json.encodeToString(BackupArquivo.serializer(), arquivo)
    }

    /**
     * Desserializa e valida: texto JSON -> hábitos prontos para gravar.
     * Se qualquer parte for inválida, lança [BackupInvalidoException] e nada é aproveitado
     * (não existe importação pela metade).
     */
    fun ler(texto: String): BackupLido {
        val arquivo = try {
            json.decodeFromString(BackupArquivo.serializer(), texto)
        } catch (e: IllegalArgumentException) {
            // SerializationException é filha de IllegalArgumentException:
            // JSON malformado, campo obrigatório faltando ou tipo errado caem aqui
            throw BackupInvalidoException("O arquivo não é um backup válido do Constância.")
        }

        if (arquivo.versao != VERSAO_ATUAL) {
            throw BackupInvalidoException(
                "Este backup é de uma versão do app que não é suportada (versão ${arquivo.versao})."
            )
        }

        val geradoEm = lerData(arquivo.geradoEm)
            ?: throw BackupInvalidoException("O arquivo não é um backup válido do Constância.")

        val habitos = arquivo.habitos.mapIndexed { indice, habito -> validar(indice + 1, habito) }
        return BackupLido(geradoEm = geradoEm, habitos = habitos)
    }

    /** Aplica as mesmas regras do formulário a cada hábito do arquivo. */
    private fun validar(posicao: Int, habito: HabitoBackup): Habito {
        val erros = validarFormulario(
            nome = habito.nome,
            descricao = habito.descricao ?: "",
            meta = habito.metaSemanal.toString()
        )
        val primeiroErro = erros.nome ?: erros.descricao ?: erros.meta
        val dataInvalida = habito.ultimoDiaFeito != null && lerData(habito.ultimoDiaFeito) == null

        if (primeiroErro != null || dataInvalida) {
            val nome = habito.nome.trim().take(40).ifBlank { "sem nome" }
            val motivo = primeiroErro ?: "A data em que foi feito pela última vez é inválida."
            throw BackupInvalidoException("O hábito nº $posicao (\"$nome\") é inválido. $motivo")
        }
        return habito.paraHabito()
    }

    /** Lê uma data ISO ("2026-12-05"). Devolve null em vez de lançar exceção quando é inválida. */
    private fun lerData(texto: String): LocalDate? = try {
        LocalDate.parse(texto)
    } catch (e: DateTimeParseException) {
        null
    }
}
