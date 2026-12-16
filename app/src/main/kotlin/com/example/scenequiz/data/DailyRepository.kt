package com.example.scenequiz.data

import com.example.scenequiz.game.GameRules
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class DailyScore(val uid: String, val name: String, val score: Int, val correct: Int, val finished: Boolean)

/** The challenge day. Everyone shares one day, which starts at midnight UTC (8 am in Malaysia). */
object DailyDate {
  fun today(nowMillis: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(nowMillis))
}

/**
 * The Daily Challenge: the same scenes for every player on a day, one go each. Firestore layout:
 * - daily/{date}: scenes (picked by the day's first player, never changed after)
 * - daily/{date}/scores/{uid}: uid, name, score, correct, finished
 */
class DailyRepository(
  private val quiz: QuizRepository,
  private val db: FirebaseFirestore = Firebase.firestore,
) {
  private val cache = mutableMapOf<String, List<Question>>()
  private val mutex = Mutex()

  /** The day's scenes. The first player of the day picks them from TMDB and saves them for everyone. */
  suspend fun scenes(date: String): List<Question> =
    mutex.withLock { cache[date] ?: loadOrCreate(date).also { cache[date] = it } }

  private suspend fun loadOrCreate(date: String): List<Question> {
    val ref = db.collection(DAILY).document(date)
    ref.get().await().let { if (it.exists()) return parse(it) }

    val used = mutableSetOf<Int>()
    val picked = List(GameRules.TOTAL_ROUNDS) { quiz.nextQuestion(used).also { q -> used += q.movie.id } }
    val data =
      mapOf(
        "scenes" to
          picked.map {
            mapOf(
              "movieId" to it.movie.id,
              "title" to it.movie.title,
              "releaseDate" to it.movie.releaseDate,
              "imageUrl" to it.imageUrl,
            )
          },
        "createdAt" to FieldValue.serverTimestamp(),
      )
    // Another player may have saved the day's scenes meanwhile: theirs win.
    return db
      .runTransaction { tx ->
        val snap = tx.get(ref)
        if (snap.exists()) {
          parse(snap)
        } else {
          tx.set(ref, data)
          picked
        }
      }
      .await()
  }

  suspend fun myScore(date: String, uid: String): DailyScore? =
    scoreRef(db, date, uid).get().await().takeIf { it.exists() }?.let(::toScore)

  /** Uses up the player's go for [date]. Their score stays 0 unless they finish. */
  suspend fun start(date: String, me: Profile) {
    db.batch()
      .set(
        scoreRef(db, date, me.uid),
        mapOf(
          "uid" to me.uid,
          "name" to me.name,
          "score" to 0,
          "correct" to 0,
          "finished" to false,
          "startedAt" to FieldValue.serverTimestamp(),
        ),
      )
      .update(db.collection("users").document(me.uid), "days", FieldValue.arrayUnion(date))
      .commit()
      .await()
  }

  suspend fun finish(date: String, uid: String, score: Int, correct: Int) {
    scoreRef(db, date, uid)
      .update(
        mapOf("score" to score, "correct" to correct, "finished" to true, "finishedAt" to FieldValue.serverTimestamp())
      )
      .await()
  }

  /** Best finished scores of the day across all players. */
  suspend fun top(date: String): List<DailyScore> =
    scores(date)
      .orderBy("score", Query.Direction.DESCENDING)
      .limit(TOP_LIMIT)
      .get()
      .await()
      .documents
      .map(::toScore)
      .filter { it.finished }

  /** Finished scores of the day for these players, best first. */
  suspend fun scoresOf(date: String, uids: List<String>): List<DailyScore> =
    uids
      .distinct()
      .chunked(IN_LIMIT)
      .flatMap { chunk ->
        scores(date).whereIn(FieldPath.documentId(), chunk).get().await().documents.map(::toScore)
      }
      .filter { it.finished }
      .sortedWith(compareByDescending<DailyScore> { it.score }.thenBy { it.name.lowercase() })

  private fun scores(date: String) = db.collection(DAILY).document(date).collection(SCORES)

  private fun toScore(snap: DocumentSnapshot) =
    DailyScore(
      uid = snap.id,
      name = snap.getString("name") ?: "Player",
      score = snap.getLong("score")?.toInt() ?: 0,
      correct = snap.getLong("correct")?.toInt() ?: 0,
      finished = snap.getBoolean("finished") == true,
    )

  private fun parse(snap: DocumentSnapshot): List<Question> =
    (snap.get("scenes") as? List<*>).orEmpty().mapNotNull { item ->
      val scene = item as? Map<*, *> ?: return@mapNotNull null
      val id = (scene["movieId"] as? Number)?.toInt() ?: return@mapNotNull null
      val imageUrl = scene["imageUrl"] as? String ?: return@mapNotNull null
      val movie = MovieSummary(id = id, title = scene["title"] as? String ?: "", releaseDate = scene["releaseDate"] as? String)
      Question(movie, imageUrl)
    }

  companion object {
    private const val DAILY = "daily"
    private const val SCORES = "scores"
    private const val TOP_LIMIT = 50L
    private const val IN_LIMIT = 30

    fun scoreRef(db: FirebaseFirestore, date: String, uid: String): DocumentReference =
      db.collection(DAILY).document(date).collection(SCORES).document(uid)
  }
}

/** Serves the day's fixed scenes in order to the normal game. */
class DailyQuizRepository(
  private val scenes: suspend () -> List<Question>,
  private val searcher: QuizRepository,
) : QuizRepository {
  override suspend fun nextQuestion(excludeIds: Set<Int>): Question =
    scenes().firstOrNull { it.movie.id !in excludeIds } ?: error("Could not load today's scenes. Try again.")

  override suspend fun search(query: String): List<MovieSummary> = searcher.search(query)
}
