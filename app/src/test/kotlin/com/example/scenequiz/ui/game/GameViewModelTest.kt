package com.example.scenequiz.ui.game

import com.example.scenequiz.data.MovieSummary
import com.example.scenequiz.data.Question
import com.example.scenequiz.data.QuizRepository
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.game.GameRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
  private val movies = (1..4).map { MovieSummary(id = it, title = "Movie $it", releaseDate = "2000-01-01") }

  private val repo =
    object : QuizRepository {
      var served = 0

      override suspend fun nextQuestion(excludeIds: Set<Int>): Question {
        val answer = movies[served++ % movies.size]
        return Question(answer, "https://example.test/$served.jpg")
      }

      override suspend fun search(query: String): List<MovieSummary> = movies
    }

  @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After fun tearDown() = Dispatchers.resetMain()

  @Test
  fun flashMode_correctFirstGuessScoresFullPoints() {
    val vm = GameViewModel(GameMode.Flash, repo, totalRounds = 2)
    assertEquals(Phase.Playing, vm.state.value.phase)

    vm.selectSuggestion(movies[0])
    assertEquals(Phase.Playing, vm.state.value.phase) // picking only fills the box
    assertEquals("Movie 1 (2000)", vm.state.value.query)
    vm.guess()

    assertEquals(Phase.RoundOver(correct = true), vm.state.value.phase)
    assertEquals(500, vm.state.value.score)
  }

  @Test
  fun flashMode_wrongGuessFlashesAgainAndLowersPoints() {
    val vm = GameViewModel(GameMode.Flash, repo, totalRounds = 2)

    vm.selectSuggestion(movies[1])
    vm.guess()
    vm.onQueryChange("movie 1")
    vm.guess()

    assertEquals(listOf("Movie 2 (2000)"), vm.state.value.wrongGuesses)
    assertEquals(400, vm.state.value.score)
  }

  @Test
  fun flashMode_givingUpOnLastStageEndsRoundWithNoPoints() {
    val vm = GameViewModel(GameMode.Flash, repo, totalRounds = 2)

    repeat(GameRules.tries(GameMode.Flash)) { vm.showAgain() }

    assertEquals(Phase.RoundOver(correct = false), vm.state.value.phase)
    assertEquals(0, vm.state.value.score)
  }

  @Test
  fun classicMode_giveUpThenCorrectGuessPlaysAllRoundsThenGameOver() {
    val vm = GameViewModel(GameMode.Classic, repo, totalRounds = 2)

    vm.selectSuggestion(movies[2]) // wrong, answer is movie 1
    vm.guess()
    vm.giveUp()
    assertEquals(Phase.RoundOver(correct = false), vm.state.value.phase)
    vm.nextRound()
    assertEquals(2, vm.state.value.round)
    assertTrue(vm.state.value.phase == Phase.Playing)
    vm.selectSuggestion(movies[1]) // correct on the first try
    vm.guess()
    vm.nextRound()

    val s = vm.state.value
    assertEquals(Phase.GameOver, s.phase)
    assertEquals(300, s.score) // Classic: 3 tries, so a first-try hit is 300
    assertEquals(1, s.correctCount)
  }

  @Test
  fun gameOver_reportsScoreOnce() {
    val reported = mutableListOf<Pair<Int, Int>>()
    val vm = GameViewModel(GameMode.Classic, repo, totalRounds = 1, onGameOver = { score, correct -> reported += score to correct })

    vm.selectSuggestion(movies[0])
    vm.guess()
    vm.nextRound()
    vm.nextRound() // already over: must not report again

    assertEquals(Phase.GameOver, vm.state.value.phase)
    assertEquals(listOf(300 to 1), reported)
  }
}
