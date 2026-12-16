package com.example.scenequiz.data

import com.example.scenequiz.game.GameMode
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.tasks.await

data class WeeklyScore(val uid: String, val name: String, val best: Int, val games: Int)

/** ISO week in UTC: Monday to Sunday, e.g. "2026-W51". */
object Week {
  fun id(nowMillis: Long = System.currentTimeMillis()): String {
    val cal =
      Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
        firstDayOfWeek = Calendar.MONDAY
        minimalDaysInFirstWeek = 4
        timeInMillis = nowMillis
      }
    return "%d-W%02d".format(Locale.US, cal.getWeekYear(), cal.get(Calendar.WEEK_OF_YEAR))
  }

  fun board(mode: GameMode, nowMillis: Long = System.currentTimeMillis()): String =
    "${id(nowMillis)}-${mode.name.lowercase(Locale.US)}"
}

/**
 * Weekly best scores for Classic and Flash. Firestore: weekly/{week-mode}/scores/{uid} with
 * uid, name, best, games.
 */
class WeeklyRepository(private val db: FirebaseFirestore = Firebase.firestore) {
  /** Records a finished game: keeps the player's best of the week and counts the game. */
  suspend fun submit(mode: GameMode, me: Profile, score: Int) {
    val board = Week.board(mode)
    val ref = scoreRef(db, board, me.uid)
    db
      .runTransaction { tx ->
        val old = tx.get(ref)
        val best = old.getLong("best")?.toInt() ?: 0
        val games = old.getLong("games")?.toInt() ?: 0
        tx.set(
          ref,
          mapOf(
            "uid" to me.uid,
            "name" to me.name,
            "best" to maxOf(best, score),
            "games" to games + 1,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        tx.update(db.collection("users").document(me.uid), "weeks", FieldValue.arrayUnion(board))
      }
      .await()
  }

  suspend fun top(board: String): List<WeeklyScore> =
    scores(board).orderBy("best", Query.Direction.DESCENDING).limit(TOP_LIMIT).get().await().documents.map(::toScore)

  suspend fun scoresOf(board: String, uids: List<String>): List<WeeklyScore> =
    uids
      .distinct()
      .chunked(IN_LIMIT)
      .flatMap { scores(board).whereIn(FieldPath.documentId(), it).get().await().documents.map(::toScore) }
      .sortedWith(compareByDescending<WeeklyScore> { it.best }.thenBy { it.name.lowercase() })

  private fun scores(board: String) = db.collection(WEEKLY).document(board).collection(SCORES)

  private fun toScore(snap: DocumentSnapshot) =
    WeeklyScore(
      uid = snap.id,
      name = snap.getString("name") ?: "Player",
      best = snap.getLong("best")?.toInt() ?: 0,
      games = snap.getLong("games")?.toInt() ?: 0,
    )

  companion object {
    private const val WEEKLY = "weekly"
    private const val SCORES = "scores"
    private const val TOP_LIMIT = 50L
    private const val IN_LIMIT = 30

    fun scoreRef(db: FirebaseFirestore, board: String, uid: String) =
      db.collection(WEEKLY).document(board).collection(SCORES).document(uid)
  }
}
