package com.example.scenequiz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.scenequiz.data.TmdbApi
import com.example.scenequiz.data.TmdbQuizRepository
import com.example.scenequiz.ui.game.GameScreen
import com.example.scenequiz.ui.game.GameViewModel
import com.example.scenequiz.ui.home.HomeScreen

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Home)
  val apiKey = BuildConfig.TMDB_API_KEY.trim()
  val repository = remember(apiKey) { TmdbQuizRepository(TmdbApi(apiKey)) }

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    // Gives each game entry its own ViewModel, cleared when the entry leaves the back stack.
    entryDecorators =
      listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
    entryProvider =
      entryProvider {
        entry<Home> {
          HomeScreen(hasApiKey = apiKey.isNotEmpty(), onStart = { mode -> backStack.add(Game(mode)) })
        }
        entry<Game> { key ->
          val vm = viewModel { GameViewModel(key.mode, repository) }
          GameScreen(viewModel = vm, onExit = { backStack.removeLastOrNull() })
        }
      },
  )
}
