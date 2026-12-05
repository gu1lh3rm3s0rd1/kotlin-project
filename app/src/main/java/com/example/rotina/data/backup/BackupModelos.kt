package com.example.rotina.data.backup

import com.example.rotina.data.Habito
import java.time.LocalDate
import kotlinx.serialization.Serializable

/*
 * Formato do arquivo de backup (JSON). Exemplo:
 *
 * {
 *     "versao": 1,
 *     "geradoEm": "2026-12-05",
 *     "habitos": [
 *         { "nome": "Beber água", "descricao": "Garrafa por perto", "metaSemanal": 7, "ultimoDiaFeito": "2026-12-05" },
 *         { "nome": "Ler 20 minutos", "descricao": null, "metaSemanal": 5, "ultimoDiaFeito": null }
 *     ]
 * }
 *
 * Estas classes são separadas da entidade do Room (Habito) de propósito:
 * o formato do arquivo pode continuar igual mesmo se o banco mudar.
 */

/** O arquivo inteiro. `versao` permite mudar o formato no futuro sem quebrar backups antigos. */
@Serializable
data class BackupArquivo(
    val versao: Int,
    val geradoEm: String,
    val habitos: List<HabitoBackup>
)

/**
 * Um hábito dentro do backup. O `id` não é exportado: na importação o Room gera
 * ids novos, o que evita conflito com os hábitos que já existem no aparelho.
 */
@Serializable
data class HabitoBackup(
    val nome: String,
    val descricao: String? = null,
    val metaSemanal: Int,
    /** Data no formato ISO ("2026-12-05"), mais legível que o número de dias usado no banco. */
    val ultimoDiaFeito: String? = null
)

fun Habito.paraBackup(): HabitoBackup = HabitoBackup(
    nome = nome,
    descricao = descricao,
    metaSemanal = metaSemanal,
    // ?.let: só converte quando existe data; se for null, continua null
    ultimoDiaFeito = ultimoDiaFeito?.let { LocalDate.ofEpochDay(it).toString() }
)

/**
 * Converte para a entidade do Room com id 0 (hábito novo).
 * Lança DateTimeParseException se a data for inválida: quem chama trata isso como backup inválido.
 */
fun HabitoBackup.paraHabito(): Habito = Habito(
    nome = nome.trim(),
    descricao = descricao?.trim()?.ifBlank { null },
    metaSemanal = metaSemanal,
    ultimoDiaFeito = ultimoDiaFeito?.let { LocalDate.parse(it).toEpochDay() }
)
