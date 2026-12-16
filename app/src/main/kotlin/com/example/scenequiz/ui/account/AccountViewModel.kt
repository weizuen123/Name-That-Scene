package com.example.scenequiz.ui.account

import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scenequiz.data.AccountRepository
import com.example.scenequiz.data.Friend
import com.example.scenequiz.data.GoogleSignIn
import com.example.scenequiz.data.Profile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

sealed interface AccountState {
  data object Loading : AccountState

  data object SignedOut : AccountState

  data class SignedIn(val profile: Profile) : AccountState

  data class Failed(val message: String) : AccountState
}

/** Sign-in state for the whole app, plus the account screen's actions. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModel(private val repo: AccountRepository) : ViewModel() {
  private val reload = MutableStateFlow(0)

  val state: StateFlow<AccountState> =
    combine(repo.signedInUser(), reload) { user, _ -> user }
      .transformLatest { user ->
        if (user == null) {
          emit(AccountState.SignedOut)
        } else {
          emit(AccountState.Loading)
          emit(
            try {
              AccountState.SignedIn(repo.loadProfile(user))
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              AccountState.Failed(e.message ?: "Could not load your profile.")
            }
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, AccountState.Loading)

  private val _busy = MutableStateFlow(false)
  val busy: StateFlow<Boolean> = _busy.asStateFlow()

  /** A problem to show the player once. */
  private val _message = MutableStateFlow<String?>(null)
  val message: StateFlow<String?> = _message.asStateFlow()

  private val _friends = MutableStateFlow<List<Friend>>(emptyList())
  val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

  fun retry() {
    reload.value++
  }

  fun dismissMessage() {
    _message.value = null
  }

  /** [context] must be an Activity: it hosts the Google account sheet. */
  fun signIn(context: Context) = act { repo.signIn(GoogleSignIn.idToken(context)) }

  fun signOut(context: Context) = act {
    repo.signOut()
    _friends.value = emptyList()
    GoogleSignIn.clear(context)
  }

  /** Asks the player to pick their Google account again, then deletes everything. */
  fun deleteAccount(context: Context) = act {
    repo.deleteAccount(GoogleSignIn.idToken(context))
    _friends.value = emptyList()
    GoogleSignIn.clear(context)
  }

  fun loadFriends(me: Profile) = act { _friends.value = repo.friends(me.uid) }

  fun addFriend(me: Profile, code: String, onAdded: () -> Unit) = act {
    val friend = repo.addFriend(me, code)
    _friends.value = (_friends.value.filter { it.uid != friend.uid } + friend).sortedBy { it.name.lowercase() }
    onAdded()
  }

  fun removeFriend(me: Profile, friend: Friend) = act {
    repo.removeFriend(me.uid, friend.uid)
    _friends.value = _friends.value - friend
  }

  private fun act(block: suspend () -> Unit) {
    if (_busy.value) return
    viewModelScope.launch {
      _busy.value = true
      try {
        block()
      } catch (e: CancellationException) {
        throw e
      } catch (e: GetCredentialCancellationException) {
        // The player closed the Google account sheet.
      } catch (e: NoCredentialException) {
        _message.value = "No Google account on this phone. Add one in Settings, then try again."
      } catch (e: Exception) {
        _message.value = e.message ?: "Something went wrong."
      } finally {
        _busy.value = false
      }
    }
  }
}
