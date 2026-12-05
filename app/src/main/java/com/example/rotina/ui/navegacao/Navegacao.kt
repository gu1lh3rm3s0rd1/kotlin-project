package com.example.rotina.ui.navegacao

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.rotina.data.HabitoRepository
import com.example.rotina.data.backup.BackupRepository
import com.example.rotina.ui.backup.BackupScreen
import com.example.rotina.ui.backup.BackupViewModel
import com.example.rotina.ui.detalhe.DetalheHabitoScreen
import com.example.rotina.ui.detalhe.DetalheHabitoViewModel
import com.example.rotina.ui.formulario.FormularioHabitoScreen
import com.example.rotina.ui.formulario.FormularioHabitoViewModel
import com.example.rotina.ui.lista.ListaHabitosScreen
import com.example.rotina.ui.lista.ListaHabitosViewModel
import com.example.rotina.ui.sobre.SobreScreen

/**
 * Navegação do app com Navigation 3, dentro da única Activity (MainActivity).
 * O back stack é uma lista de rotas: adicionar uma rota abre a tela,
 * remover a última volta para a tela anterior.
 */
@Composable
fun Navegacao(repository: HabitoRepository, backupRepository: BackupRepository) {
    val backStack = rememberNavBackStack(ListaRota)

    // Abre uma tela. Se ela já é a tela do topo (ex.: toque duplo rápido), não abre de novo.
    fun abrir(rota: NavKey) {
        if (backStack.lastOrNull() != rota) {
            backStack.add(rota)
        }
    }

    // Fecha a tela [rota]. Só remove se ela ainda estiver no topo, para que um toque
    // duplo no "voltar" não feche também a tela de baixo. Nunca remove a última tela:
    // o NavDisplay não aceita um back stack vazio (o app fecharia com erro).
    fun fechar(rota: NavKey) {
        if (backStack.size > 1 && backStack.lastOrNull() == rota) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    NavDisplay(
        backStack = backStack,
        // Botão/gesto "voltar" do Android: fecha a tela do topo
        onBack = { backStack.lastOrNull()?.let { fechar(it) } },
        // Faz cada tela ter o seu próprio ViewModel, que é descartado quando a tela sai do back stack
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<ListaRota> {
                val viewModel = viewModel { ListaHabitosViewModel(repository) }
                ListaHabitosScreen(
                    viewModel = viewModel,
                    aoClicarHabito = { id -> abrir(DetalheRota(id)) },
                    aoClicarNovoHabito = { abrir(FormularioRota()) },
                    aoAbrirBackup = { abrir(BackupRota) },
                    aoAbrirSobre = { abrir(SobreRota) }
                )
            }

            entry<DetalheRota> { rota ->
                val viewModel = viewModel { DetalheHabitoViewModel(repository, rota.habitoId) }
                DetalheHabitoScreen(
                    viewModel = viewModel,
                    aoVoltar = { fechar(rota) },
                    aoEditar = { abrir(FormularioRota(rota.habitoId)) }
                )
            }

            entry<FormularioRota> { rota ->
                val viewModel = viewModel { FormularioHabitoViewModel(repository, rota.habitoId) }
                FormularioHabitoScreen(
                    viewModel = viewModel,
                    aoVoltar = { fechar(rota) }
                )
            }

            entry<BackupRota> {
                val viewModel = viewModel { BackupViewModel(backupRepository, repository) }
                BackupScreen(
                    viewModel = viewModel,
                    aoVoltar = { fechar(BackupRota) }
                )
            }

            // Conteúdo fixo: não precisa de ViewModel
            entry<SobreRota> {
                SobreScreen(aoVoltar = { fechar(SobreRota) })
            }
        }
    )
}
