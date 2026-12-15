package com.example.scenequiz.data

import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

data class Question(
  val movie: MovieSummary,
  val imageUrl: String,
  /** Four shuffled options, one of them [movie]. Used by multiple-choice mode. */
  val choices: List<MovieSummary>,
)

interface QuizRepository {
  suspend fun nextQuestion(excludeIds: Set<Int>): Question

  suspend fun search(query: String): List<MovieSummary>
}

class TmdbQuizRepository(private val api: TmdbApi, private val random: Random = Random.Default) :
  QuizRepository {

  override suspend fun nextQuestion(excludeIds: Set<Int>): Question {
    repeat(MAX_ATTEMPTS) {
      // Pages of the most-voted movies: well known enough to be guessable.
      val movies =
        api.discoverPopular(random.nextInt(1, POOL_PAGES + 1)).results.filter {
          it.backdropPath != null && it.title.isNotBlank()
        }
      val candidates = movies.filter { it.id !in excludeIds }
      if (candidates.isEmpty() || movies.size < CHOICE_COUNT) return@repeat

      val answer = candidates.random(random)
      val stills = stillsFor(answer)
      // Prefer a still other than the main backdrop, which tends to be the most famous shot.
      val path =
        stills.filter { it != answer.backdropPath }.ifEmpty { stills }.ifEmpty { listOfNotNull(answer.backdropPath) }
          .random(random)
      val decoys = movies.filter { it.id != answer.id }.shuffled(random).take(CHOICE_COUNT - 1)
      return Question(answer, TmdbApi.imageUrl(path), (decoys + answer).shuffled(random))
    }
    throw IllegalStateException("Could not find a movie. Check your connection and try again.")
  }

  override suspend fun search(query: String): List<MovieSummary> =
    api.search(query).results.filter { it.title.isNotBlank() }.take(SEARCH_LIMIT)

  private suspend fun stillsFor(movie: MovieSummary): List<String> =
    try {
      api.images(movie.id).backdrops.filter { it.language == null }.map { it.filePath }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      emptyList()
    }

  private companion object {
    const val POOL_PAGES = 25 // 25 pages x 20 = the 500 most-voted movies
    const val MAX_ATTEMPTS = 3
    const val CHOICE_COUNT = 4
    const val SEARCH_LIMIT = 6
  }
}
