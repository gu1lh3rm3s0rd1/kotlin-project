package com.example.rotina.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * DAO "de mentira" para os testes: guarda os hábitos numa lista em memória
 * em vez de usar o banco Room. Funciona igual ao DAO real: as leituras são
 * Flow e emitem de novo sempre que a lista muda.
 */
class FakeHabitoDao : HabitoDao {

    private val habitos = MutableStateFlow<List<Habito>>(emptyList())
    private var proximoId = 1

    /** Quando true, a leitura da lista falha (para testar o estado de erro). */
    var falharAoListar = false

    /** Quando true, a busca de um hábito pelo id falha. */
    var falharAoBuscar = false

    /** Quando true, inserir, atualizar e excluir falham (como um erro de disco no banco real). */
    var falharAoGravar = false

    /** Lista atual "salva no banco", para conferir nos testes. */
    val salvos: List<Habito> get() = habitos.value

    override fun listarTodos(): Flow<List<Habito>> {
        if (falharAoListar) {
            return flow { throw IllegalStateException("Erro simulado no banco") }
        }
        return habitos.map { lista -> lista.sortedBy { it.nome } }
    }

    override fun buscarPorId(id: Int): Flow<Habito?> {
        if (falharAoBuscar) {
            return flow { throw IllegalStateException("Erro simulado no banco") }
        }
        return habitos.map { lista -> lista.find { it.id == id } }
    }

    override suspend fun inserir(habito: Habito) {
        verificarGravacao()
        habitos.value = habitos.value + habito.copy(id = proximoId++)
    }

    override suspend fun inserirTodos(habitos: List<Habito>) {
        verificarGravacao() // falha antes de mudar a lista: tudo ou nada, como no Room
        this.habitos.value = this.habitos.value + habitos.map { it.copy(id = proximoId++) }
    }

    override suspend fun excluirTodos() {
        verificarGravacao()
        habitos.value = emptyList()
    }

    /** No Room isto é uma @Transaction; aqui a falha acontece antes de apagar, com o mesmo efeito. */
    override suspend fun substituirTodos(habitos: List<Habito>) {
        verificarGravacao()
        this.habitos.value = habitos.map { it.copy(id = proximoId++) }
    }

    override suspend fun atualizar(habito: Habito) {
        verificarGravacao()
        habitos.value = habitos.value.map { if (it.id == habito.id) habito else it }
    }

    override suspend fun excluir(habito: Habito) {
        verificarGravacao()
        habitos.value = habitos.value.filter { it.id != habito.id }
    }

    private fun verificarGravacao() {
        if (falharAoGravar) throw IllegalStateException("Erro simulado ao gravar")
    }
}
