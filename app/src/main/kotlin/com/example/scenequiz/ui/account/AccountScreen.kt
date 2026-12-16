package com.example.scenequiz.ui.account

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.R
import com.example.scenequiz.data.Friend
import com.example.scenequiz.data.FriendCode
import com.example.scenequiz.data.Profile
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.OnGold
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.marquee

@Composable
fun AccountScreen(profile: Profile, viewModel: AccountViewModel, onExit: () -> Unit) {
  val context = LocalContext.current
  val friends by viewModel.friends.collectAsStateWithLifecycle()
  val busy by viewModel.busy.collectAsStateWithLifecycle()
  var code by rememberSaveable { mutableStateOf("") }
  var confirmDelete by remember { mutableStateOf(false) }

  LaunchedEffect(profile.uid) { viewModel.loadFriends(profile) }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    IconButton(onClick = onExit, modifier = Modifier.padding(top = 4.dp)) {
      Icon(painterResource(R.drawable.ic_close), "Close", tint = Paper)
    }
    Text("ACCOUNT", style = marquee(28.sp))
    Text(profile.name, color = Paper, fontSize = 18.sp)

    Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Line)) {
      Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("YOUR FRIEND CODE")
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(profile.friendCode, style = marquee(34.sp).copy(letterSpacing = 4.sp), color = Gold, modifier = Modifier.weight(1f))
          OutlinedButton(
            onClick = {
              val text = "Add me on Name That Scene! My friend code is ${profile.friendCode}"
              val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
              context.startActivity(Intent.createChooser(send, null))
            },
            border = BorderStroke(1.dp, Gold),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold),
          ) {
            Icon(painterResource(R.drawable.ic_share), null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share")
          }
        }
        Text("Friends add you with this code.", color = Muted, fontSize = 13.sp)
      }
    }

    Spacer(Modifier.height(4.dp))
    Label("ADD A FRIEND")
    val add = { viewModel.addFriend(profile, code) { code = "" } }
    Row(verticalAlignment = Alignment.CenterVertically) {
      OutlinedTextField(
        value = code,
        onValueChange = { code = FriendCode.normalize(it).take(FriendCode.LENGTH) },
        placeholder = { Text("Their code", color = Muted) },
        singleLine = true,
        keyboardOptions =
          KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        shape = RoundedCornerShape(12.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Gold,
            unfocusedBorderColor = Line,
            focusedContainerColor = Panel,
            unfocusedContainerColor = Panel,
            cursorColor = Gold,
          ),
        modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(10.dp))
      Button(
        onClick = add,
        enabled = code.length == FriendCode.LENGTH && !busy,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
        modifier = Modifier.height(56.dp),
      ) {
        Text("Add")
      }
    }

    Spacer(Modifier.height(4.dp))
    Label("FRIENDS")
    if (friends.isEmpty()) {
      Text("No friends yet. Share your code to get some.", color = Muted)
    } else {
      friends.forEach { FriendRow(it, onRemove = { viewModel.removeFriend(profile, it) }) }
    }

    Spacer(Modifier.height(24.dp))
    TextButton(onClick = { viewModel.signOut(context) }, enabled = !busy) { Text("Sign out", color = Paper) }
    TextButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Delete account", color = MissRed) }
    Spacer(Modifier.height(16.dp))
  }

  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete your account?") },
      text = {
        Text(
          "This deletes your profile, friends, scores, duels and matches. It can't be undone. " +
            "Google will ask you to pick your account again to confirm."
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDelete = false
            viewModel.deleteAccount(context)
          }
        ) {
          Text("Delete", color = MissRed)
        }
      },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Paper) } },
      containerColor = Panel,
    )
  }
}

@Composable
private fun Label(text: String) {
  Text(text, style = marquee(14.sp), color = Muted)
}

@Composable
private fun FriendRow(friend: Friend, onRemove: () -> Unit) {
  Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(friend.name, color = Paper, modifier = Modifier.weight(1f))
      IconButton(onClick = onRemove) {
        Icon(painterResource(R.drawable.ic_close), "Remove ${friend.name}", tint = Muted, modifier = Modifier.size(18.dp))
      }
    }
  }
}
