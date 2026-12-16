package com.example.scenequiz.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.MovieSummary
import com.example.scenequiz.data.Question
import com.example.scenequiz.data.QuizRepository
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.game.GameRules
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface Phase {
  data object Loading : Phase

  data object Playing : Phase

  data class RoundOver(val correct: Boolean) : Phase

  data object GameOver : Phase

  data class Error(val message: String) : Phase
}

data class GameUiState(
  val mode: GameMode,
  val totalRounds: Int,
  val round: Int = 1,
  val score: Int = 0,
  val correctCount: Int = 0,
  val phase: Phase = Phase.Loading,
  val question: Question? = null,
  /** Tries used this round: wrong guesses, plus replays in Flash mode. */
  val stage: Int = 0,
  val wrongGuesses: List<String> = emptyList(),
  val query: String = "",
  val suggestions: List<MovieSummary> = emptyList(),
  /** Suggestion the player picked; cleared as soon as they edit the text again. */
  val selectedMovie: MovieSummary? = null,
  val roundPoints: Int = 0,
) {
  val pointsAvailable: Int
    get() = GameRules.guessPoints(mode, stage)

  val tries: Int
    get() = GameRules.tries(mode)

  val isLastStage: Boolean
    get() = stage >= tries - 1
}

class GameViewModel(
  mode: GameMode,
  private val repository: QuizRepository,
  totalRounds: Int = GameRules.TOTAL_ROUNDS,
  /** Called once when the last round ends, e.g. to save a Daily Challenge score. */
  private val onGameOver: suspend (score: Int, correct: Int) -> Unit = { _, _ -> },
) : ViewModel() {

  private val _state = MutableStateFlow(GameUiState(mode = mode, totalRounds = totalRounds))
  val state: StateFlow<GameUiState> = _state.asStateFlow()

  private val usedIds = mutableSetOf<Int>()
  private var searchJob: Job? = null

  init {
    loadRound()
  }

  fun retry() = loadRound()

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
            repository.search(trimmed)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            emptyList()
          }
        _state.update { it.copy(suggestions = results) }
      }
  }

  /** Put a search suggestion in the box. The player still has to press Guess. */
  fun selectSuggestion(movie: MovieSummary) {
    if (_state.value.phase != Phase.Playing) return
    searchJob?.cancel()
    _state.update { it.copy(query = movie.displayTitle, selectedMovie = movie, suggestions = emptyList()) }
  }

  /** Guess with the picked suggestion, or else with whatever is typed in the box. */
  fun guess() {
    val s = _state.value
    val answer = s.question?.movie ?: return
    if (s.phase != Phase.Playing || s.query.isBlank()) return
    val picked = s.selectedMovie
    when {
      picked != null -> if (picked.id == answer.id) winRound() else missGuess(picked.displayTitle)
      GameRules.isTitleMatch(s.query, answer.title) -> winRound()
      else -> missGuess(s.query.trim())
    }
  }

  /** Spend points to flash the scene again; on the last stage this gives up the round. */
  fun showAgain() {
    if (_state.value.phase != Phase.Playing) return
    missGuess(label = null)
  }

  fun giveUp() {
    if (_state.value.phase != Phase.Playing) return
    finishRound(correct = false, points = 0)
  }

  fun nextRound() {
    val s = _state.value
    if (s.phase !is Phase.RoundOver) return
    if (s.round >= s.totalRounds) {
      _state.update { it.copy(phase = Phase.GameOver) }
      viewModelScope.launch {
        try {
          onGameOver(s.score, s.correctCount)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Saving failed; the score still shows on screen.
        }
      }
    } else {
      _state.update { it.copy(round = it.round + 1) }
      loadRound()
    }
  }

  private fun winRound() = finishRound(correct = true, points = _state.value.pointsAvailable)

  private fun missGuess(label: String?) {
    val s = _state.value
    val guesses = if (label != null) s.wrongGuesses + label else s.wrongGuesses
    if (s.isLastStage) {
      _state.update { it.copy(wrongGuesses = guesses) }
      finishRound(correct = false, points = 0)
    } else {
      searchJob?.cancel()
      _state.update {
        it.copy(
          stage = it.stage + 1,
          wrongGuesses = guesses,
          query = "",
          suggestions = emptyList(),
          selectedMovie = null,
        )
      }
    }
  }

  private fun finishRound(correct: Boolean, points: Int) {
    searchJob?.cancel()
    _state.update {
      it.copy(
        phase = Phase.RoundOver(correct),
        score = it.score + points,
        correctCount = it.correctCount + if (correct) 1 else 0,
        roundPoints = points,
        query = "",
        suggestions = emptyList(),
        selectedMovie = null,
      )
    }
  }

  private fun loadRound() {
    searchJob?.cancel()
    _state.update {
      it.copy(
        phase = Phase.Loading,
        question = null,
        stage = 0,
        wrongGuesses = emptyList(),
        query = "",
        suggestions = emptyList(),
        selectedMovie = null,
        roundPoints = 0,
      )
    }
    viewModelScope.launch {
      try {
        val question = repository.nextQuestion(usedIds)
        usedIds += question.movie.id
        _state.update {
          it.copy(phase = Phase.Playing, question = question)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(phase = Phase.Error(e.message ?: "Something went wrong")) }
      }
    }
  }

  private companion object {
    const val SEARCH_DEBOUNCE_MS = 300L
  }
}
