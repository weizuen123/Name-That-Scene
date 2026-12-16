package com.example.scenequiz.data

import com.example.scenequiz.game.GameRules

/** A fixed set of scenes shared by several players (Daily, Duel, Live), and its Firestore form. */
object SceneSet {
  /** Picks [count] different random scenes from TMDB. */
  suspend fun pick(quiz: QuizRepository, count: Int = GameRules.TOTAL_ROUNDS): List<Question> {
    val used = mutableSetOf<Int>()
    return List(count) { quiz.nextQuestion(used).also { q -> used += q.movie.id } }
  }

  fun toFirestore(scenes: List<Question>): List<Map<String, Any?>> =
    scenes.map {
      mapOf(
        "movieId" to it.movie.id,
        "title" to it.movie.title,
        "releaseDate" to it.movie.releaseDate,
        "imageUrl" to it.imageUrl,
      )
    }

  fun fromFirestore(value: Any?): List<Question> =
    (value as? List<*>).orEmpty().mapNotNull { item ->
      val scene = item as? Map<*, *> ?: return@mapNotNull null
      val id = (scene["movieId"] as? Number)?.toInt() ?: return@mapNotNull null
      val imageUrl = scene["imageUrl"] as? String ?: return@mapNotNull null
      val movie = MovieSummary(id = id, title = scene["title"] as? String ?: "", releaseDate = scene["releaseDate"] as? String)
      Question(movie, imageUrl)
    }
}

/** Serves a fixed set of scenes in order to the normal game. */
class FixedQuizRepository(
  private val scenes: suspend () -> List<Question>,
  private val searcher: QuizRepository,
) : QuizRepository {
  override suspend fun nextQuestion(excludeIds: Set<Int>): Question =
    scenes().firstOrNull { it.movie.id !in excludeIds } ?: error("Could not load the scenes. Try again.")

  override suspend fun search(query: String): List<MovieSummary> = searcher.search(query)
}
