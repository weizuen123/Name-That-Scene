package com.example.scenequiz.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.FriendCode
import com.example.scenequiz.data.LiveMatch
import com.example.scenequiz.data.LiveRepository
import com.example.scenequiz.data.LiveStatus
import com.example.scenequiz.data.MovieSummary
import com.example.scenequiz.data.Profile
import com.example.scenequiz.data.QuizRepository
import com.example.scenequiz.game.GameRules
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveUiState(
  /** Creating or joining: shows a spinner with this text. */
  val working: String? = null,
  val error: String? = null,
  val joinCode: String = "",
  val match: LiveMatch? = null,
  /** Round the guess box below belongs to. */
  val round: Int = -1,
  val triesLeft: Int = LiveViewModel.TRIES,
  val wrongGuesses: List<String> = emptyList(),
  val secondsLeft: Int = LiveViewModel.ROUND_SECONDS,
  val query: String = "",
  val suggestions: List<MovieSummary> = emptyList(),
  val selectedMovie: MovieSummary? = null,
)

class LiveViewModel(
  private val me: Profile,
  private val repo: LiveRepository,
  private val searcher: QuizRepository,
) : ViewModel() {
  private val _state = MutableStateFlow(LiveUiState())
  val state: StateFlow<LiveUiState> = _state.asStateFlow()

  private var watchJob: Job? = null
  private var timerJob: Job? = null
  private var advanceJob: Job? = null
  private var searchJob: Job? = null
  /** Round whose move-on is already scheduled. */
  private var advancingRound = -1

  fun onJoinCodeChange(code: String) = _state.update { it.copy(joinCode = code, error = null) }

  fun create() = open("Getting the scenes ready…") { repo.create(me) }

  fun join() {
    val code = _state.value.joinCode
    open("Joining…") {
      repo.join(code, me)
      FriendCode.normalize(code)
    }
  }

  private fun open(text: String, block: suspend () -> String) {
    if (_state.value.working != null || _state.value.match != null) return
    viewModelScope.launch {
      _state.update { it.copy(working = text, error = null) }
      try {
        watch(block())
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(working = null, error = e.message ?: "Something went wrong.") }
      }
    }
  }

  private fun watch(code: String) {
    watchJob?.cancel()
    watchJob =
      viewModelScope.launch {
        try {
          repo.observe(code).collect { match -> if (match != null) onMatch(match) }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _state.update { it.copy(error = e.message ?: "Lost the connection to the match.") }
        }
      }
  }

  private fun onMatch(m: LiveMatch) {
    val newRound = m.status == LiveStatus.Playing && m.round != _state.value.round
    _state.update {
      if (newRound) {
        it.copy(
          working = null,
          match = m,
          round = m.round,
          triesLeft = TRIES,
          wrongGuesses = emptyList(),
          secondsLeft = ROUND_SECONDS,
          query = "",
          suggestions = emptyList(),
          selectedMovie = null,
        )
      } else {
        it.copy(working = null, match = m)
      }
    }
    if (newRound) startTimer(m)
    if (m.status != LiveStatus.Playing) {
      timerJob?.cancel()
      searchJob?.cancel()
    } else if (m.roundOver && advancingRound != m.round) {
      // Show the answer for a moment, then move on. Both phones do this; it happens once.
      advancingRound = m.round
      timerJob?.cancel()
      advanceJob?.cancel()
      advanceJob = viewModelScope.launch {
        delay(RESULT_MS)
        safely { repo.advance(m.code, m.round) }
      }
    }
  }

  private fun startTimer(m: LiveMatch) {
    timerJob?.cancel()
    timerJob =
      viewModelScope.launch {
        for (left in ROUND_SECONDS - 1 downTo 0) {
          delay(1_000)
          _state.update { it.copy(secondsLeft = left) }
        }
        safely { repo.markOut(m.code, m.round, me.uid) }
        // The other phone went quiet (closed, offline): move on without it.
        delay(STUCK_MS)
        safely { repo.advance(m.code, m.round, force = true) }
      }
  }

  fun onQueryChange(query: String) {
    _state.update { it.copy(query = query, selectedMovie = null) }
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.length < 2) {
      _state.update { it.copy(suggestions = emptyList()) }
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(SEARCH_DEBOUNCE_MS)
        val results =
          try {
            searcher.search(trimmed)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            emptyList()
          }
        _state.update { it.copy(suggestions = results) }
      }
  }

  fun selectSuggestion(movie: MovieSummary) {
    searchJob?.cancel()
    _state.update { it.copy(query = movie.displayTitle, selectedMovie = movie, suggestions = emptyList()) }
  }

  fun guess() {
    val s = _state.value
    val m = s.match ?: return
    if (!canGuess(s)) return
    val answer = m.scenes.getOrNull(m.round)?.movie ?: return
    val picked = s.selectedMovie
    val correct = if (picked != null) picked.id == answer.id else GameRules.isTitleMatch(s.query, answer.title)
    searchJob?.cancel()
    if (correct) {
      _state.update { it.copy(query = "", suggestions = emptyList(), selectedMovie = null) }
      viewModelScope.launch { safely { repo.claimRound(m.code, m.round, me.uid) } }
    } else {
      val left = s.triesLeft - 1
      _state.update {
        it.copy(
          triesLeft = left,
          wrongGuesses = it.wrongGuesses + (picked?.displayTitle ?: s.query.trim()),
          query = "",
          suggestions = emptyList(),
          selectedMovie = null,
        )
      }
      if (left == 0) viewModelScope.launch { safely { repo.markOut(m.code, m.round, me.uid) } }
    }
  }

  /** The player may still guess this round. */
  fun canGuess(s: LiveUiState = _state.value): Boolean {
    val m = s.match ?: return false
    return m.status == LiveStatus.Playing && !m.roundOver && s.triesLeft > 0 && s.secondsLeft > 0 && me.uid !in m.outs &&
      s.query.isNotBlank()
  }

  private suspend fun safely(block: suspend () -> Unit) {
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      _state.update { it.copy(error = e.message ?: "Lost the connection to the match.") }
    }
  }

  override fun onCleared() {
    // Leaving the screen leaves the match, so the friend isn't left waiting.
    _state.value.match?.let { repo.leave(it.code, me.uid) }
  }

  companion object {
    const val TRIES = 3
    const val ROUND_SECONDS = 30
    private const val RESULT_MS = 3_000L
    private const val STUCK_MS = 10_000L
    private const val SEARCH_DEBOUNCE_MS = 300L
  }
}
