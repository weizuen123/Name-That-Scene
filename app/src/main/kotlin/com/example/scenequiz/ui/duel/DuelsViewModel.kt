package com.example.scenequiz.ui.duel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.AccountRepository
import com.example.scenequiz.data.Duel
import com.example.scenequiz.data.DuelRepository
import com.example.scenequiz.data.Friend
import com.example.scenequiz.data.Profile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DuelsUiState(
  val loading: Boolean = true,
  val error: String? = null,
  val duels: List<Duel> = emptyList(),
  val friends: List<Friend> = emptyList(),
  /** Picking scenes or starting a go: the game opens when done. */
  val starting: Boolean = false,
)

class DuelsViewModel(
  private val me: Profile,
  private val repo: DuelRepository,
  private val account: AccountRepository,
) : ViewModel() {
  private val _state = MutableStateFlow(DuelsUiState())
  val state: StateFlow<DuelsUiState> = _state.asStateFlow()

  fun refresh() {
    viewModelScope.launch {
      _state.update { it.copy(loading = true, error = null) }
      try {
        coroutineScope {
          val duels = async { repo.mine(me.uid) }
          val friends = async { account.friends(me.uid) }
          _state.update { it.copy(loading = false, duels = duels.await(), friends = friends.await()) }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(loading = false, error = e.message ?: "Could not load your duels.") }
      }
    }
  }

  /** New duel against [friend] (also used for rematches). Opens the game once the scenes are ready. */
  fun challenge(friend: Friend, onReady: (duelId: String) -> Unit) = begin(onReady) { repo.create(me, friend) }

  /** Takes the player's go at a duel a friend sent. */
  fun play(duel: Duel, onReady: (duelId: String) -> Unit) = begin(onReady) {
    repo.scenes(duel.id)
    repo.start(duel.id, me.uid)
    duel.id
  }

  private fun begin(onReady: (String) -> Unit, block: suspend () -> String) {
    if (_state.value.starting) return
    viewModelScope.launch {
      _state.update { it.copy(starting = true, error = null) }
      try {
        val id = block()
        _state.update { it.copy(starting = false) }
        onReady(id)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(starting = false, error = e.message ?: "Could not start the duel.") }
      }
    }
  }
}
