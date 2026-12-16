package com.example.scenequiz.ui.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.AccountRepository
import com.example.scenequiz.data.DailyRepository
import com.example.scenequiz.data.DailyScore
import com.example.scenequiz.data.Profile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DailyUiState(
  val date: String,
  val loading: Boolean = true,
  val error: String? = null,
  /** The player's entry for the day: null if they haven't played yet. */
  val mine: DailyScore? = null,
  val friends: List<DailyScore> = emptyList(),
  val everyone: List<DailyScore> = emptyList(),
  /** Picking or loading the day's scenes before the game opens. */
  val starting: Boolean = false,
)

class DailyViewModel(
  date: String,
  private val me: Profile,
  private val daily: DailyRepository,
  private val account: AccountRepository,
) : ViewModel() {
  private val _state = MutableStateFlow(DailyUiState(date))
  val state: StateFlow<DailyUiState> = _state.asStateFlow()

  private val date: String
    get() = _state.value.date

  fun refresh() {
    viewModelScope.launch {
      _state.update { it.copy(loading = true, error = null) }
      try {
        // coroutineScope: a failed load lands in the catch below instead of crashing the app.
        coroutineScope {
          val mine = async { daily.myScore(date, me.uid) }
          val friends = async { daily.scoresOf(date, account.friendIds(me.uid) + me.uid) }
          val everyone = async { daily.top(date) }
          _state.update {
            it.copy(loading = false, mine = mine.await(), friends = friends.await(), everyone = everyone.await())
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(loading = false, error = e.message ?: "Could not load the Daily Challenge.") }
      }
    }
  }

  /** Loads the day's scenes, uses up the player's go, then opens the game. */
  fun play(onReady: (date: String) -> Unit) {
    val s = _state.value
    if (s.starting || s.mine != null) return
    viewModelScope.launch {
      _state.update { it.copy(starting = true, error = null) }
      try {
        daily.scenes(date)
        daily.start(date, me)
        _state.update { it.copy(starting = false) }
        onReady(date)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(starting = false, error = e.message ?: "Could not start the Daily Challenge.") }
      }
    }
  }
}
