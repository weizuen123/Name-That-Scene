package com.example.scenequiz

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.scenequiz.data.AccountRepository
import com.example.scenequiz.data.DailyDate
import com.example.scenequiz.data.DailyRepository
import com.example.scenequiz.data.DuelRepository
import com.example.scenequiz.data.FixedQuizRepository
import com.example.scenequiz.data.LiveRepository
import com.example.scenequiz.data.Profile
import com.example.scenequiz.data.TmdbApi
import com.example.scenequiz.data.TmdbQuizRepository
import com.example.scenequiz.data.WeeklyRepository
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.ui.account.AccountScreen
import com.example.scenequiz.ui.account.AccountState
import com.example.scenequiz.ui.account.AccountViewModel
import com.example.scenequiz.ui.daily.DailyScreen
import com.example.scenequiz.ui.daily.DailyViewModel
import com.example.scenequiz.ui.duel.DuelsScreen
import com.example.scenequiz.ui.duel.DuelsViewModel
import com.example.scenequiz.ui.live.LiveScreen
import com.example.scenequiz.ui.live.LiveViewModel
import com.example.scenequiz.ui.weekly.WeeklyScreen
import com.example.scenequiz.ui.weekly.WeeklyViewModel
import com.example.scenequiz.ui.game.GameScreen
import com.example.scenequiz.ui.game.GameViewModel
import com.example.scenequiz.ui.home.HomeScreen
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Panel

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Home)
  val apiKey = BuildConfig.TMDB_API_KEY.trim()
  val repository = remember(apiKey) { TmdbQuizRepository(TmdbApi(apiKey)) }
  val accountRepository = remember { AccountRepository() }
  val dailyRepository = remember(repository) { DailyRepository(repository) }
  val duelRepository = remember(repository) { DuelRepository(repository) }
  val weeklyRepository = remember { WeeklyRepository() }
  val liveRepository = remember(repository) { LiveRepository(repository) }

  // Sign-in state for the whole app: lives as long as the activity.
  val accountViewModel = viewModel { AccountViewModel(accountRepository) }
  val account by accountViewModel.state.collectAsStateWithLifecycle()
  val accountBusy by accountViewModel.busy.collectAsStateWithLifecycle()
  val message by accountViewModel.message.collectAsStateWithLifecycle()
  val context = LocalContext.current

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    // Gives each game entry its own ViewModel, cleared when the entry leaves the back stack.
    entryDecorators =
      listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
    transitionSpec = { zoomTransition(forward = true) },
    popTransitionSpec = { zoomTransition(forward = false) },
    predictivePopTransitionSpec = { zoomTransition(forward = false) },
    entryProvider =
      entryProvider {
        entry<Home> {
          HomeScreen(
            hasApiKey = apiKey.isNotEmpty(),
            account = account,
            accountBusy = accountBusy,
            onStart = { mode -> backStack.add(Game(mode)) },
            onDaily = { backStack.add(Daily) },
            onDuels = { backStack.add(Duels) },
            onLive = { backStack.add(Live) },
            onWeekly = { backStack.add(Weekly) },
            onSignIn = { accountViewModel.signIn(context) },
            onAccount = { backStack.add(Account) },
            onRetryAccount = accountViewModel::retry,
          )
        }
        entry<Game> { key ->
          // Signed-in players' finished games count towards this week's leaderboard.
          val profile = (account as? AccountState.SignedIn)?.profile
          val vm = viewModel {
            GameViewModel(
              key.mode,
              repository,
              onGameOver = { score, _ -> profile?.let { weeklyRepository.submit(key.mode, it, score) } },
            )
          }
          GameScreen(viewModel = vm, onExit = { backStack.removeLastOrNull() })
        }
        entry<Daily> {
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel { DailyViewModel(DailyDate.today(), profile, dailyRepository, accountRepository) }
            DailyScreen(
              viewModel = vm,
              myUid = profile.uid,
              onPlay = { date -> backStack.add(DailyGame(date)) },
              onExit = { backStack.removeLastOrNull() },
            )
          }
        }
        entry<DailyGame> { key ->
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel {
              GameViewModel(
                GameMode.Classic,
                FixedQuizRepository(scenes = { dailyRepository.scenes(key.date) }, searcher = repository),
                onGameOver = { score, correct -> dailyRepository.finish(key.date, profile.uid, score, correct) },
              )
            }
            GameScreen(viewModel = vm, onExit = { backStack.removeLastOrNull() })
          }
        }
        entry<Duels> {
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel { DuelsViewModel(profile, duelRepository, accountRepository) }
            DuelsScreen(
              viewModel = vm,
              myUid = profile.uid,
              onOpenGame = { id -> backStack.add(DuelGame(id)) },
              onAddFriends = { backStack.add(Account) },
              onExit = { backStack.removeLastOrNull() },
            )
          }
        }
        entry<DuelGame> { key ->
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel {
              GameViewModel(
                GameMode.Classic,
                FixedQuizRepository(scenes = { duelRepository.scenes(key.duelId) }, searcher = repository),
                onGameOver = { score, correct -> duelRepository.finish(key.duelId, profile.uid, score, correct) },
              )
            }
            GameScreen(viewModel = vm, onExit = { backStack.removeLastOrNull() })
          }
        }
        entry<Weekly> {
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel { WeeklyViewModel(profile, weeklyRepository, accountRepository) }
            WeeklyScreen(viewModel = vm, myUid = profile.uid, onExit = { backStack.removeLastOrNull() })
          }
        }
        entry<Live> {
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            val vm = viewModel { LiveViewModel(profile, liveRepository, repository) }
            LiveScreen(viewModel = vm, myUid = profile.uid, onExit = { backStack.removeLastOrNull() })
          }
        }
        entry<Account> {
          SignedInOnly(account, onSignedOut = { backStack.removeLastOrNull() }) { profile ->
            AccountScreen(profile = profile, viewModel = accountViewModel, onExit = { backStack.removeLastOrNull() })
          }
        }
      },
  )

  message?.let {
    AlertDialog(
      onDismissRequest = accountViewModel::dismissMessage,
      text = { Text(it) },
      confirmButton = { TextButton(onClick = accountViewModel::dismissMessage) { Text("OK", color = Gold) } },
      containerColor = Panel,
    )
  }
}

/** Shows [content] for a signed-in player; leaves the screen once they sign out or delete the account. */
@Composable
private fun SignedInOnly(account: AccountState, onSignedOut: () -> Unit, content: @Composable (Profile) -> Unit) {
  when (account) {
    is AccountState.SignedIn -> content(account.profile)
    AccountState.SignedOut -> LaunchedEffect(Unit) { onSignedOut() }
    else ->
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Gold) }
  }
}

private const val ZOOM_MS = 320
private val ZoomEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Zoom between screens: going forward, the new screen grows in from 85% while the old one
 * swells slightly and fades; going back plays the same thing in reverse.
 */
private fun zoomTransition(forward: Boolean): ContentTransform {
  val spec = tween<Float>(ZOOM_MS, easing = ZoomEasing)
  val small = 0.85f
  val large = 1.08f
  return (fadeIn(spec) + scaleIn(spec, initialScale = if (forward) small else large)) togetherWith
    (fadeOut(spec) + scaleOut(spec, targetScale = if (forward) large else small))
}
