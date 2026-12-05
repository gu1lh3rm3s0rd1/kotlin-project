package com.example.rotina.data.backup

import java.io.IOException

/** Arquivos "de mentira": guarda o texto de cada endereço num mapa em memória. */
class FakeArquivosBackup : ArquivosBackup {
    val arquivos = mutableMapOf<String, String>()

    /** Quando true, gravar o arquivo falha (ex.: sem espaço ou permissão revogada). */
    var falharAoEscrever = false

    override suspend fun lerTexto(endereco: String): String =
        arquivos[endereco] ?: throw IOException("Arquivo não existe")

    override suspend fun escreverTexto(endereco: String, texto: String) {
        if (falharAoEscrever) throw IOException("Erro simulado ao gravar o arquivo")
        arquivos[endereco] = texto
    }
}
