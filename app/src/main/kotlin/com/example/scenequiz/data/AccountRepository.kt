package com.example.scenequiz.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlin.random.Random
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

data class Profile(val uid: String, val name: String, val friendCode: String)

data class Friend(val uid: String, val name: String)

/** Short codes players share to add each other. */
object FriendCode {
  const val LENGTH = 6
  // No 0/O or 1/I/L, so a code is easy to read out loud.
  private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

  fun random(random: Random = Random.Default): String =
    String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

  /** Upper-case, without spaces or dashes a player may have typed. */
  fun normalize(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }
}

/**
 * Firebase sign-in, player profiles and friends. Firestore layout:
 * - users/{uid}: name, friendCode, days and weeks (where the player has scores, so deleting the
 *   account can find them)
 * - users/{uid}/friends/{friendUid}: one doc per friend, written on both sides
 * - friendCodes/{code}: uid
 */
class AccountRepository(
  private val auth: FirebaseAuth = Firebase.auth,
  private val db: FirebaseFirestore = Firebase.firestore,
) {
  val currentUid: String?
    get() = auth.currentUser?.uid

  /** The signed-in user, or null when signed out. */
  fun signedInUser(): Flow<FirebaseUser?> =
    callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
      }
      .distinctUntilChanged { a, b -> a?.uid == b?.uid }

  suspend fun signIn(googleIdToken: String) {
    auth.signInWithCredential(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
  }

  fun signOut() = auth.signOut()

  /** Loads the player's profile. On first sign-in, creates it with a friend code nobody else has. */
  suspend fun loadProfile(user: FirebaseUser): Profile {
    val ref = users().document(user.uid)
    val snap = ref.get().await()
    if (snap.exists()) {
      return Profile(user.uid, snap.getString("name") ?: DEFAULT_NAME, snap.getString("friendCode").orEmpty())
    }
    val name = user.displayName?.trim()?.take(MAX_NAME)?.takeIf { it.isNotEmpty() } ?: DEFAULT_NAME
    repeat(CODE_ATTEMPTS) {
      val code = FriendCode.random()
      val codeRef = codes().document(code)
      val claimed =
        db.runTransaction { tx ->
            if (tx.get(codeRef).exists()) {
              false
            } else {
              tx.set(codeRef, mapOf("uid" to user.uid))
              tx.set(
                ref,
                mapOf(
                  "name" to name,
                  "friendCode" to code,
                  "days" to emptyList<String>(),
                  "createdAt" to FieldValue.serverTimestamp(),
                ),
              )
              true
            }
          }
          .await()
      if (claimed) return Profile(user.uid, name, code)
    }
    error("Could not set up your profile. Try again.")
  }

  suspend fun friendIds(uid: String): List<String> =
    users().document(uid).collection("friends").get().await().documents.map { it.id }

  /** Friends A to Z. Friends who deleted their account are left out. */
  suspend fun friends(uid: String): List<Friend> {
    val ids = friendIds(uid)
    val names = names(ids)
    return ids.mapNotNull { id -> names[id]?.let { Friend(id, it) } }.sortedBy { it.name.lowercase() }
  }

  /** Adds the player with [code] as a friend, on both sides. */
  suspend fun addFriend(me: Profile, code: String): Friend {
    val clean = FriendCode.normalize(code)
    require(clean.length == FriendCode.LENGTH) { "A friend code has ${FriendCode.LENGTH} letters and numbers." }
    require(clean != me.friendCode) { "That's your own code." }
    val uid = codes().document(clean).get().await().getString("uid")
    requireNotNull(uid) { "No player has the code $clean." }
    val name = users().document(uid).get().await().getString("name") ?: DEFAULT_NAME
    val added = mapOf("addedAt" to FieldValue.serverTimestamp())
    db.batch().set(friendRef(me.uid, uid), added).set(friendRef(uid, me.uid), added).commit().await()
    return Friend(uid, name)
  }

  suspend fun removeFriend(me: String, friend: String) {
    db.batch().delete(friendRef(me, friend)).delete(friendRef(friend, me)).commit().await()
  }

  /**
   * Deletes the player's scores, duels, live matches, friends, friend code and profile, then the
   * Firebase account.
   * [googleIdToken] comes from a fresh sign-in: Firebase only deletes recently signed-in accounts.
   */
  suspend fun deleteAccount(googleIdToken: String) {
    val user = auth.currentUser ?: return
    user.reauthenticate(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
    val ref = users().document(user.uid)
    val snap = ref.get().await()
    val days = (snap.get("days") as? List<*>).orEmpty().filterIsInstance<String>()
    val weeks = (snap.get("weeks") as? List<*>).orEmpty().filterIsInstance<String>()
    val friends = friendIds(user.uid)
    val duels = db.collection(DuelRepository.DUELS).whereArrayContains("members", user.uid).get().await()
    val matches = db.collection(LiveRepository.MATCHES).whereArrayContains("players", user.uid).get().await()
    val deletes = buildList {
      days.forEach { add(DailyRepository.scoreRef(db, it, user.uid)) }
      weeks.forEach { add(WeeklyRepository.scoreRef(db, it, user.uid)) }
      duels.documents.forEach { add(it.reference) }
      matches.documents.forEach { add(it.reference) }
      friends.forEach {
        add(friendRef(user.uid, it))
        add(friendRef(it, user.uid))
      }
      snap.getString("friendCode")?.let { add(codes().document(it)) }
      add(ref)
    }
    for (chunk in deletes.chunked(BATCH_LIMIT)) {
      val batch = db.batch()
      chunk.forEach { batch.delete(it) }
      batch.commit().await()
    }
    user.delete().await()
  }

  /** Display names by uid, looked up 30 at a time (the Firestore `in` limit). */
  private suspend fun names(uids: List<String>): Map<String, String> =
    uids
      .chunked(IN_LIMIT)
      .flatMap { chunk ->
        users().whereIn(FieldPath.documentId(), chunk).get().await().documents.map {
          it.id to (it.getString("name") ?: DEFAULT_NAME)
        }
      }
      .toMap()

  private fun users() = db.collection("users")

  private fun codes() = db.collection("friendCodes")

  private fun friendRef(uid: String, friend: String): DocumentReference =
    users().document(uid).collection("friends").document(friend)

  private companion object {
    const val DEFAULT_NAME = "Player"
    const val MAX_NAME = 30
    const val CODE_ATTEMPTS = 5
    const val IN_LIMIT = 30
    const val BATCH_LIMIT = 450
  }
}
