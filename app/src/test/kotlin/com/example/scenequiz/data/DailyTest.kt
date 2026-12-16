package com.example.scenequiz.data

import com.example.scenequiz.game.GameMode
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTest {
  private val movies = (1..3).map { MovieSummary(id = it, title = "Movie $it") }
  private val scenes = movies.map { Question(it, "https://example.test/${it.id}.jpg") }

  private val searcher =
    object : QuizRepository {
      override suspend fun nextQuestion(excludeIds: Set<Int>): Question = error("not used")

      override suspend fun search(query: String): List<MovieSummary> = movies.take(1)
    }

  @Test
  fun dailyQuiz_servesScenesInOrderAndSearchesTmdb() = runTest {
    val repo = FixedQuizRepository(scenes = { scenes }, searcher = searcher)

    assertEquals(1, repo.nextQuestion(emptySet()).movie.id)
    assertEquals(2, repo.nextQuestion(setOf(1)).movie.id)
    assertEquals(1, repo.nextQuestion(setOf(2)).movie.id) // a retried round gets the same scene
    assertEquals(movies.take(1), repo.search("movie"))
  }

  @Test
  fun dailyDate_isUtcDay() {
    // 2026-12-15 23:30 in Malaysia is still 15:30 UTC on the 15th.
    assertEquals("2026-12-15", DailyDate.today(1_797_348_600_000L))
  }

  @Test
  fun week_isIsoWeekInUtc() {
    assertEquals("2026-W51", Week.id(1_797_435_000_000L)) // Wed 16 Dec 2026
    assertEquals("2026-W53", Week.id(1_798_761_600_000L)) // Fri 1 Jan 2027 still counts as 2026
    assertEquals("2027-W01", Week.id(1_799_020_800_000L)) // Mon 4 Jan 2027
    assertEquals("2026-W51-flash", Week.board(GameMode.Flash, 1_797_435_000_000L))
  }

  @Test
  fun friendCode_isReadableAndNormalizes() {
    val code = FriendCode.random(Random(7))
    assertEquals(FriendCode.LENGTH, code.length)
    assertTrue(code.none { it in "01OIL" })
    assertEquals("AB2C3D", FriendCode.normalize(" ab2-c3d "))
  }
}
