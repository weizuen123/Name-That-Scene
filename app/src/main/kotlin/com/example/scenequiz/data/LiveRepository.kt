package com.example.scenequiz.data

import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

enum class LiveStatus {
  Waiting,
  Playing,
  Done,
  /** One player left before the end. */
  Left,
}

data class LiveMatch(
  val code: String,
  val host: String,
  val hostName: String,
  val guest: String?,
  val guestName: String?,
  val status: LiveStatus,
  val scenes: List<Question>,
  /** 0-based round being played. */
  val round: Int,
  /** Who guessed the current round first, if anyone yet. */
  val winner: String?,
  /** Players who ran out of tries or time this round. */
  val outs: List<String>,
  val hostScore: Int,
  val guestScore: Int,
  val leftBy: String?,
  /** When the current round started, in server time (epoch millis); null until the server has set it. */
  val roundStartedAt: Long? = null,
) {
  val roundOver: Boolean
    get() = winner != null || (guest != null && outs.containsAll(listOf(host, guest)))

  fun isHost(uid: String) = uid == host

  fun scoreOf(uid: String) = if (isHost(uid)) hostScore else guestScore

  fun opponentScoreOf(uid: String) = if (isHost(uid)) guestScore else hostScore

  fun opponentNameOf(uid: String) = (if (isHost(uid)) guestName else hostName) ?: "Opponent"

  fun opponentOf(uid: String) = if (isHost(uid)) guest else host
}

/**
 * Live matches: two players, the same scene at the same time, first right answer takes the round.
 * Firestore: matches/{code}. Every step is a transaction that checks the round number, so both
 * phones can try the same step and it still happens once.
 */
class LiveRepository(
  private val quiz: QuizRepository,
  private val db: FirebaseFirestore = Firebase.firestore,
) {
  fun observe(code: String): Flow<LiveMatch?> = callbackFlow {
    val registration =
      match(code).addSnapshotListener { snap, error ->
        if (error != null) {
          close(error)
        } else {
          trySend(snap?.takeIf { it.exists() }?.let(::toMatch))
        }
      }
    awaitClose { registration.remove() }
  }

  /** Picks the scenes and opens a match under a fresh code for a friend to join. */
  suspend fun create(me: Profile): String {
    val scenes = SceneSet.toFirestore(SceneSet.pick(quiz))
    repeat(CODE_ATTEMPTS) {
      val code = FriendCode.random()
      val ref = match(code)
      val created =
        db
          .runTransaction { tx ->
            if (tx.get(ref).exists()) {
              false
            } else {
              tx.set(
                ref,
                mapOf(
                  "host" to me.uid,
                  "hostName" to me.name,
                  "guest" to null,
                  "guestName" to null,
                  "players" to listOf(me.uid),
                  "status" to STATUS_WAITING,
                  "scenes" to scenes,
                  "round" to 0,
                  "winner" to null,
                  "outs" to emptyList<String>(),
                  "hostScore" to 0,
                  "guestScore" to 0,
                  "leftBy" to null,
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
              true
            }
          }
          .await()
      if (created) return code
    }
    error("Could not open a match. Try again.")
  }

  /** Joins the waiting match with [code]; the first round starts at once. */
  suspend fun join(code: String, me: Profile) {
    val clean = FriendCode.normalize(code)
    require(clean.length == FriendCode.LENGTH) { "A match code has ${FriendCode.LENGTH} letters and numbers." }
    val ref = match(clean)
    db
      .runTransaction { tx ->
        val snap = tx.get(ref)
        require(snap.exists()) { "No match has the code $clean." }
        require(snap.getString("host") != me.uid) { "That's your own match. Send the code to a friend." }
        require(snap.getString("status") == STATUS_WAITING && snap.getString("guest") == null) {
          "That match has already started."
        }
        tx.update(
          ref,
          mapOf(
            "guest" to me.uid,
            "guestName" to me.name,
            "players" to FieldValue.arrayUnion(me.uid),
            "status" to STATUS_PLAYING,
            "roundStartedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      .await()
  }

  /**
   * How far the server's clock is ahead of this phone's, in milliseconds: writes a server time
   * into the match and reads it back. Phone clocks can be off by many seconds.
   */
  suspend fun clockOffset(code: String, uid: String): Long? {
    val ref = match(code)
    val field = "clock.$uid"
    val before = System.currentTimeMillis()
    ref.update(field, FieldValue.serverTimestamp()).await()
    val after = System.currentTimeMillis()
    val server = ref.get(Source.SERVER).await().getTimestamp(field)?.toDate()?.time ?: return null
    return server - (before + after) / 2
  }

  /** Takes the round if nobody has yet. */
  suspend fun claimRound(code: String, round: Int, uid: String) {
    val ref = match(code)
    db
      .runTransaction { tx ->
        val m = toMatch(tx.get(ref))
        if (m.status == LiveStatus.Playing && m.round == round && m.winner == null) {
          val field = if (m.isHost(uid)) "hostScore" else "guestScore"
          tx.update(ref, mapOf("winner" to uid, field to m.scoreOf(uid) + 1))
        }
      }
      .await()
  }

  /** The player is out of tries or time this round. */
  suspend fun markOut(code: String, round: Int, uid: String) {
    val ref = match(code)
    db
      .runTransaction { tx ->
        val m = toMatch(tx.get(ref))
        if (m.status == LiveStatus.Playing && m.round == round && m.winner == null && uid !in m.outs) {
          tx.update(ref, "outs", FieldValue.arrayUnion(uid))
        }
      }
      .await()
  }

  /**
   * Moves on from [round] once it's over, or anyway when [force] is set (the other player went
   * quiet). Ends the match after the last scene.
   */
  suspend fun advance(code: String, round: Int, force: Boolean = false) {
    val ref = match(code)
    db
      .runTransaction { tx ->
        val m = toMatch(tx.get(ref))
        val canMove = m.status == LiveStatus.Playing && m.round == round && (m.roundOver || force)
        if (canMove && round + 1 >= m.scenes.size) {
          tx.update(ref, "status", STATUS_DONE)
        } else if (canMove) {
          tx.update(
            ref,
            mapOf(
              "round" to round + 1,
              "winner" to null,
              "outs" to emptyList<String>(),
              "roundStartedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        null
      }
      .await()
  }

  /**
   * Leaving a waiting match closes it; leaving a running one hands the win to the other player.
   * Not suspending: it runs on even after the screen that called it is gone.
   */
  fun leave(code: String, uid: String) {
    val ref = match(code)
    db.runTransaction { tx ->
      val m = toMatch(tx.get(ref))
      if (m.status == LiveStatus.Waiting || m.status == LiveStatus.Playing) {
        tx.update(ref, mapOf("status" to STATUS_LEFT, "leftBy" to uid))
      }
      null
    }
  }

  private fun match(code: String) = db.collection(MATCHES).document(code)

  private fun toMatch(snap: DocumentSnapshot) =
    LiveMatch(
      code = snap.id,
      host = snap.getString("host").orEmpty(),
      hostName = snap.getString("hostName") ?: "Player",
      guest = snap.getString("guest"),
      guestName = snap.getString("guestName"),
      status =
        when (snap.getString("status")) {
          STATUS_PLAYING -> LiveStatus.Playing
          STATUS_DONE -> LiveStatus.Done
          STATUS_LEFT -> LiveStatus.Left
          else -> LiveStatus.Waiting
        },
      scenes = SceneSet.fromFirestore(snap.get("scenes")),
      round = snap.getLong("round")?.toInt() ?: 0,
      winner = snap.getString("winner"),
      outs = (snap.get("outs") as? List<*>).orEmpty().filterIsInstance<String>(),
      hostScore = snap.getLong("hostScore")?.toInt() ?: 0,
      guestScore = snap.getLong("guestScore")?.toInt() ?: 0,
      leftBy = snap.getString("leftBy"),
      // Not the local estimate: it's on this phone's clock, not the server's.
      roundStartedAt = snap.getTimestamp("roundStartedAt")?.toDate()?.time,
    )

  companion object {
    const val MATCHES = "matches"
    private const val CODE_ATTEMPTS = 5
    private const val STATUS_WAITING = "waiting"
    private const val STATUS_PLAYING = "playing"
    private const val STATUS_DONE = "done"
    private const val STATUS_LEFT = "left"
  }
}
