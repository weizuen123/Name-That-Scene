package com.example.scenequiz.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** One player's go at a duel. An unfinished go (they left early) counts as 0. */
data class DuelResult(val score: Int, val correct: Int, val finished: Boolean)

data class Duel(
  val id: String,
  val members: List<String>,
  val names: Map<String, String>,
  val results: Map<String, DuelResult>,
  val createdAtMillis: Long,
) {
  fun opponentOf(uid: String): String? = members.firstOrNull { it != uid }

  fun nameOf(uid: String?): String = uid?.let { names[it] } ?: "Player"

  /** Both players have used their go. */
  val isOver: Boolean
    get() = members.all { it in results }
}

/**
 * Duels: two friends play the same 10 random scenes, each in their own time, one go each.
 * Firestore: duels/{id} with members, names, scenes, createdAt and results.{uid}.
 */
class DuelRepository(
  private val quiz: QuizRepository,
  private val db: FirebaseFirestore = Firebase.firestore,
) {
  private val cache = mutableMapOf<String, List<Question>>()
  private val mutex = Mutex()

  /** The player's duels, newest first. */
  suspend fun mine(uid: String): List<Duel> =
    duels().whereArrayContains("members", uid).get().await().documents.map(::toDuel).sortedByDescending {
      it.createdAtMillis
    }

  /** Picks 10 scenes and creates a duel against [opponent]; the creator's go starts at once. */
  suspend fun create(me: Profile, opponent: Friend): String {
    val scenes = SceneSet.pick(quiz)
    val ref = duels().document()
    ref
      .set(
        mapOf(
          "creator" to me.uid,
          "members" to listOf(me.uid, opponent.uid),
          "names" to mapOf(me.uid to me.name, opponent.uid to opponent.name),
          "scenes" to SceneSet.toFirestore(scenes),
          "results" to mapOf(me.uid to started()),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      .await()
    mutex.withLock { cache[ref.id] = scenes }
    return ref.id
  }

  /** Uses up the player's go at a duel someone else created. */
  suspend fun start(duelId: String, uid: String) {
    duels().document(duelId).update(FieldPath.of("results", uid), started()).await()
  }

  suspend fun finish(duelId: String, uid: String, score: Int, correct: Int) {
    duels()
      .document(duelId)
      .update(FieldPath.of("results", uid), mapOf("score" to score, "correct" to correct, "finished" to true))
      .await()
  }

  suspend fun scenes(duelId: String): List<Question> =
    mutex.withLock {
      cache[duelId]
        ?: SceneSet.fromFirestore(duels().document(duelId).get().await().get("scenes")).also { cache[duelId] = it }
    }

  private fun started() = mapOf("score" to 0, "correct" to 0, "finished" to false)

  private fun duels() = db.collection(DUELS)

  private fun toDuel(snap: DocumentSnapshot): Duel {
    val results =
      (snap.get("results") as? Map<*, *>).orEmpty().mapNotNull { (uid, value) ->
        val r = value as? Map<*, *> ?: return@mapNotNull null
        (uid as? String ?: return@mapNotNull null) to
          DuelResult(
            score = (r["score"] as? Number)?.toInt() ?: 0,
            correct = (r["correct"] as? Number)?.toInt() ?: 0,
            finished = r["finished"] == true,
          )
      }
    return Duel(
      id = snap.id,
      members = (snap.get("members") as? List<*>).orEmpty().filterIsInstance<String>(),
      names =
        (snap.get("names") as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
          (k as? String)?.let { key -> (v as? String)?.let { key to it } }
        }.toMap(),
      results = results.toMap(),
      createdAtMillis = (snap.get("createdAt") as? Timestamp)?.toDate()?.time ?: Long.MAX_VALUE,
    )
  }

  companion object {
    const val DUELS = "duels"
  }
}
