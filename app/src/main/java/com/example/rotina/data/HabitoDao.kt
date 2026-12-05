package com.example.rotina.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Consultas do Room. As leituras devolvem Flow: sempre que a tabela muda,
 * o Flow emite a lista nova e a tela se atualiza sozinha.
 * As escritas são `suspend` para rodarem dentro de uma coroutine.
 */
@Dao
interface HabitoDao {

    @Query("SELECT * FROM habitos ORDER BY nome")
    fun listarTodos(): Flow<List<Habito>>

    @Query("SELECT * FROM habitos WHERE id = :id")
    fun buscarPorId(id: Int): Flow<Habito?>

    @Insert
    suspend fun inserir(habito: Habito)

    /**
     * Insere vários hábitos de uma vez. O Room faz isso numa única transação:
     * se um deles falhar, nenhum é gravado.
     */
    @Insert
    suspend fun inserirTodos(habitos: List<Habito>)

    @Update
    suspend fun atualizar(habito: Habito)

    @Delete
    suspend fun excluir(habito: Habito)

    @Query("DELETE FROM habitos")
    suspend fun excluirTodos()

    /**
     * Troca todos os hábitos pelos da lista (restaurar backup em "Substituir tudo").
     * @Transaction garante que as duas etapas acontecem juntas: se a inserção falhar,
     * a exclusão é desfeita e os hábitos antigos continuam no banco.
     */
    @Transaction
    suspend fun substituirTodos(habitos: List<Habito>) {
        excluirTodos()
        inserirTodos(habitos)
    }
}
