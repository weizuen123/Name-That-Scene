package com.example.scenequiz.ui.weekly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.AccountRepository
import com.example.scenequiz.data.Profile
import com.example.scenequiz.data.Week
import com.example.scenequiz.data.WeeklyRepository
import com.example.scenequiz.data.WeeklyScore
import com.example.scenequiz.game.GameMode
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeeklyUiState(
  val week: String,
  val mode: GameMode = GameMode.Classic,
  val friendsOnly: Boolean = true,
  val loading: Boolean = true,
  val error: String? = null,
  val friends: List<WeeklyScore> = emptyList(),
  val everyone: List<WeeklyScore> = emptyList(),
) {
  val board: List<WeeklyScore>
    get() = if (friendsOnly) friends else everyone
}

class WeeklyViewModel(
  private val me: Profile,
  private val repo: WeeklyRepository,
  private val account: AccountRepository,
) : ViewModel() {
  private val _state = MutableStateFlow(WeeklyUiState(week = Week.id()))
  val state: StateFlow<WeeklyUiState> = _state.asStateFlow()
  private var loadJob: Job? = null

  fun selectMode(mode: GameMode) {
    if (mode == _state.value.mode) return
    _state.update { it.copy(mode = mode, friends = emptyList(), everyone = emptyList()) }
    refresh()
  }

  fun showFriends(friendsOnly: Boolean) = _state.update { it.copy(friendsOnly = friendsOnly) }

  fun refresh() {
    loadJob?.cancel()
    val board = Week.board(_state.value.mode)
    loadJob =
      viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null) }
        try {
          coroutineScope {
            val friends = async { repo.scoresOf(board, account.friendIds(me.uid) + me.uid) }
            val everyone = async { repo.top(board) }
            _state.update { it.copy(loading = false, friends = friends.await(), everyone = everyone.await()) }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _state.update { it.copy(loading = false, error = e.message ?: "Could not load the leaderboard.") }
        }
      }
  }
}
