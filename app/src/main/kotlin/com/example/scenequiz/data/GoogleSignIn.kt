package com.example.scenequiz.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.scenequiz.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/** "Sign in with Google" through Credential Manager. */
object GoogleSignIn {
  /**
   * Shows the Google account sheet and returns the ID token of the account picked. [context] must be
   * an Activity. Throws GetCredentialCancellationException when the player closes the sheet.
   */
  suspend fun idToken(context: Context): String {
    // default_web_client_id is generated from google-services.json.
    val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(context).getCredential(context, request).credential
    check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
      "Google sign-in returned an unexpected credential."
    }
    return GoogleIdTokenCredential.createFrom(credential.data).idToken
  }

  /** Forget the account picked, so the next sign-in asks again. */
  suspend fun clear(context: Context) {
    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
  }
}
