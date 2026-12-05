package com.example.rotina.data.backup

import android.content.ContentResolver
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Leitura e escrita do arquivo de backup escolhido pelo usuário.
 * É uma interface para os testes unitários poderem usar uma versão em memória,
 * sem Android. O endereço do arquivo é a Uri em texto (content://...).
 */
interface ArquivosBackup {
    suspend fun lerTexto(endereco: String): String
    suspend fun escreverTexto(endereco: String, texto: String)

    companion object {
        /** Um backup com centenas de hábitos tem poucos KB; 1 MB já é um limite folgado. */
        const val TAMANHO_MAXIMO_BYTES = 1_000_000
    }
}

/**
 * Implementação real, usando o ContentResolver do Android. Os arquivos vêm do seletor de
 * arquivos do sistema (Storage Access Framework), então o app não precisa de permissão
 * de armazenamento.
 */
class ArquivosBackupAndroid(private val contentResolver: ContentResolver) : ArquivosBackup {

    // withContext(Dispatchers.IO): ler e gravar arquivo é lento, então sai da thread principal
    override suspend fun lerTexto(endereco: String): String = withContext(Dispatchers.IO) {
        val entrada = contentResolver.openInputStream(endereco.toUri())
            ?: throw IOException("Não foi possível abrir o arquivo")

        entrada.use {
            // Lê em blocos e para assim que passar do limite, sem carregar o arquivo todo na memória
            val conteudo = ByteArrayOutputStream()
            val bloco = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val lidos = it.read(bloco)
                if (lidos < 0) break
                total += lidos
                if (total > ArquivosBackup.TAMANHO_MAXIMO_BYTES) {
                    throw BackupInvalidoException("O arquivo é grande demais para ser um backup do Constância.")
                }
                conteudo.write(bloco, 0, lidos)
            }
            conteudo.toString(Charsets.UTF_8.name())
        }
    }

    override suspend fun escreverTexto(endereco: String, texto: String) = withContext(Dispatchers.IO) {
        // "wt" = escrever do zero, apagando o que já existia no arquivo
        val saida = contentResolver.openOutputStream(endereco.toUri(), "wt")
            ?: throw IOException("Não foi possível criar o arquivo")
        saida.use { it.write(texto.toByteArray(Charsets.UTF_8)) }
    }
}
