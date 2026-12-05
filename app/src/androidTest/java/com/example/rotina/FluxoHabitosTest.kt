package com.example.rotina

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes de interface: abrem o app de verdade e clicam nos botões como um usuário.
 * Atenção: apagam os hábitos salvos no aparelho onde rodam.
 */
@RunWith(AndroidJUnit4::class)
class FluxoHabitosTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun limparBanco() {
        val app = InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as RotinaApplication
        app.database.clearAllTables()
    }

    /** Espera até um texto aparecer na tela (as operações no banco são assíncronas). */
    private fun esperarTexto(texto: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(texto))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun esperarDescricao(descricao: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasContentDescription(descricao))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun fluxoCompleto_criarValidarMarcarEditarExcluir() {
        val cenario = ActivityScenario.launch(MainActivity::class.java)

        // 1. Lista vazia
        esperarTexto("Nenhum hábito ainda")
        composeRule.onNodeWithText("Criar primeiro hábito").performClick()

        // 2. Validação: salvar vazio mostra os erros e não sai da tela
        composeRule.onNodeWithText("Salvar").performClick()
        composeRule.onNodeWithText("Informe o nome do hábito.").assertIsDisplayed()
        composeRule.onNodeWithText("Escolha a meta semanal.").assertIsDisplayed()

        // 3. Preenche os campos e escolhe a meta no seletor de 1 a 7
        composeRule.onNodeWithText("Nome *").performTextInput("Beber água")
        composeRule.onNodeWithText("Descrição (opcional)").performTextInput("Garrafa por perto")
        composeRule.onNodeWithContentDescription("7 vezes por semana").performClick()
        composeRule.onNodeWithText("7x por semana").assertIsDisplayed()

        // 4. O que foi digitado sobrevive à recriação da tela (igual à rotação)
        cenario.recreate()
        esperarTexto("Beber água")
        composeRule.onNodeWithText("Garrafa por perto").assertIsDisplayed()

        composeRule.onNodeWithText("7x por semana").assertIsDisplayed()

        // 5. Salva: volta para a lista com o hábito
        composeRule.onNodeWithText("Salvar").performClick()
        esperarTexto("Meta: 7x por semana")

        // 6. Segundo hábito, sem descrição
        composeRule.onNodeWithContentDescription("Novo hábito").performClick()
        composeRule.onNodeWithText("Nome *").performTextInput("Ler 20 minutos")
        composeRule.onNodeWithContentDescription("5 vezes por semana").performClick()
        composeRule.onNodeWithText("Salvar").performClick()
        esperarTexto("Meta: 5x por semana")

        // 7. Checkbox da lista marca o hábito
        composeRule.onNodeWithContentDescription("Ler 20 minutos: pendente").performClick()
        esperarDescricao("Ler 20 minutos: feito hoje")

        // 8. Detalhe abre o hábito certo, já marcado, e sem descrição
        composeRule.onNodeWithText("Ler 20 minutos").performClick()
        esperarTexto("Feito hoje")
        composeRule.onNodeWithText("Garrafa por perto").assertDoesNotExist()

        // 9. Desmarcar no detalhe e voltar: a lista mostra a mudança
        composeRule.onNodeWithText("Desmarcar feito hoje").performClick()
        esperarTexto("Pendente hoje")
        composeRule.onNodeWithContentDescription("Voltar").performClick()
        esperarDescricao("Ler 20 minutos: pendente")

        // 10. Editar carrega os dados existentes e salva a alteração
        composeRule.onNodeWithText("Beber água").performClick()
        esperarTexto("Garrafa por perto")
        composeRule.onNodeWithContentDescription("Editar hábito").performClick()
        esperarTexto("Editar hábito")
        composeRule.onNodeWithText("Garrafa por perto").assertIsDisplayed()
        composeRule.onNodeWithText("Nome *").performTextReplacement("Beber 3L de água")
        composeRule.onNodeWithText("Salvar").performClick()
        esperarTexto("Beber 3L de água") // voltou para o detalhe atualizado

        // 11. Excluir pede confirmação; cancelar não apaga
        composeRule.onNodeWithContentDescription("Excluir hábito").performClick()
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.onNodeWithText("Beber 3L de água").assertIsDisplayed()

        // 12. Confirmar a exclusão volta para a lista sem o hábito
        composeRule.onNodeWithContentDescription("Excluir hábito").performClick()
        composeRule.onNodeWithText("Excluir").performClick()
        esperarTexto("Meus hábitos")
        composeRule.onNodeWithText("Beber 3L de água").assertDoesNotExist()
        composeRule.onNodeWithText("Ler 20 minutos").assertIsDisplayed()

        cenario.close()
    }

    @Test
    fun backup_abrePeloMenuMostraAsOpcoesEVolta() {
        val cenario = ActivityScenario.launch(MainActivity::class.java)
        esperarTexto("Nenhum hábito ainda")

        composeRule.onNodeWithContentDescription("Mais opções").performClick()
        composeRule.onNodeWithText("Backup dos hábitos").performClick()

        // Sem hábitos, exportar fica desabilitado; importar continua disponível
        esperarTexto("Exportar")
        composeRule.onNodeWithText("Não há hábitos para exportar").assertIsNotEnabled()
        composeRule.onNodeWithText("Escolher arquivo de backup").assertIsEnabled()

        composeRule.onNodeWithContentDescription("Voltar").performClick()
        esperarTexto("Nenhum hábito ainda")

        cenario.close()
    }

    @Test
    fun sobre_abrePeloMenuMostraVersaoEAutorEVolta() {
        val cenario = ActivityScenario.launch(MainActivity::class.java)
        esperarTexto("Nenhum hábito ainda")

        composeRule.onNodeWithContentDescription("Mais opções").performClick()
        composeRule.onNodeWithText("Sobre o app").performClick()

        esperarTexto("O que é")
        composeRule.onNodeWithText("Para que serve").assertIsDisplayed()
        // As informações ficam no fim da tela: rola até elas antes de conferir
        composeRule.onNodeWithText(BuildConfig.VERSION_NAME).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Guilherme Benjamim Sordi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("843230").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Voltar").performClick()
        esperarTexto("Nenhum hábito ainda")

        cenario.close()
    }
}
