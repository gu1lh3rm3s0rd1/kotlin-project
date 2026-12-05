package com.example.rotina.data.backup

import com.example.rotina.data.Habito
import com.example.rotina.data.HabitoDao
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Como restaurar um backup. */
enum class ModoRestauracao {
    /** Insere só os hábitos que ainda não existem (mesmo nome). Não altera nenhum hábito existente. */
    ADICIONAR,

    /** Apaga todos os hábitos atuais e grava os do backup. Exige confirmação na tela. */
    SUBSTITUIR
}

/** Um hábito do arquivo na prévia, marcado como novo ou já existente. */
data class ItemPrevia(val habito: Habito, val jaExiste: Boolean)

/** O que o usuário vê antes de confirmar a restauração. Nada foi gravado ainda. */
data class PreviaBackup(
    val geradoEm: LocalDate,
    val itens: List<ItemPrevia>,
    val totalAtuais: Int
) {
    val quantidadeNovos: Int get() = itens.count { !it.jaExiste }
}

/**
 * Exporta e importa o backup dos hábitos.
 * A importação é feita em duas etapas: [lerPrevia] (só lê e valida) e
 * [restaurar] (grava, depois que o usuário confirma).
 */
class BackupRepository(
    private val dao: HabitoDao,
    private val arquivos: ArquivosBackup,
    /** Onde roda a conversão do JSON. Os testes trocam por um dispatcher que executa na hora. */
    private val dispatcherProcessamento: CoroutineDispatcher = Dispatchers.Default
) {

    /** Grava todos os hábitos no arquivo escolhido. Devolve quantos foram exportados. */
    suspend fun exportar(endereco: String): Int {
        val habitos = dao.listarTodos().first()
        arquivos.escreverTexto(endereco, BackupJson.gerar(habitos))
        return habitos.size
    }

    /**
     * Lê e valida o arquivo e compara com os hábitos atuais. Não grava nada no banco.
     * @throws BackupInvalidoException se o arquivo não puder ser restaurado.
     */
    suspend fun lerPrevia(endereco: String): PreviaBackup {
        val texto = arquivos.lerTexto(endereco)
        // Converter o JSON é trabalho de CPU: Dispatchers.Default tira isso da thread principal
        val lido = withContext(dispatcherProcessamento) { BackupJson.ler(texto) }

        val atuais = dao.listarTodos().first()
        val nomesAtuais = atuais.map { normalizar(it.nome) }.toSet()

        return PreviaBackup(
            geradoEm = lido.geradoEm,
            itens = lido.habitos.map { ItemPrevia(it, jaExiste = normalizar(it.nome) in nomesAtuais) },
            totalAtuais = atuais.size
        )
    }

    /** Grava os hábitos da prévia no banco. Devolve quantos foram gravados. */
    suspend fun restaurar(previa: PreviaBackup, modo: ModoRestauracao): Int {
        val habitos = previa.itens.map { it.habito }
        return when (modo) {
            ModoRestauracao.ADICIONAR -> {
                // Compara de novo com o banco agora (algo pode ter mudado desde a prévia)
                val nomesAtuais = dao.listarTodos().first().map { normalizar(it.nome) }.toSet()
                val novos = habitos.filter { normalizar(it.nome) !in nomesAtuais }
                if (novos.isNotEmpty()) dao.inserirTodos(novos) // tudo ou nada
                novos.size
            }

            ModoRestauracao.SUBSTITUIR -> {
                dao.substituirTodos(habitos) // @Transaction: apagar + inserir juntos
                habitos.size
            }
        }
    }

    companion object {
        /** "  Beber Água " e "beber água" são o mesmo hábito: ignora maiúsculas e espaços nas pontas. */
        fun normalizar(nome: String): String = nome.trim().lowercase(Locale.ROOT)
    }
}
