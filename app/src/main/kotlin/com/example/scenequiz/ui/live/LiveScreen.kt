package com.example.scenequiz.ui.live

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.R
import com.example.scenequiz.data.FriendCode
import com.example.scenequiz.data.LiveMatch
import com.example.scenequiz.data.LiveStatus
import com.example.scenequiz.ui.common.CloseButton
import com.example.scenequiz.ui.common.SectionLabel
import com.example.scenequiz.ui.game.GoldButton
import com.example.scenequiz.ui.game.GuessInput
import com.example.scenequiz.ui.game.SceneImage
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.HitGreen
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.OnGold
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.marquee

@Composable
fun LiveScreen(viewModel: LiveViewModel, myUid: String, onExit: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val match = state.match
  // Leaving a running match hands the win to the friend, so ask first.
  val playing = match?.status == LiveStatus.Playing
  var confirmLeave by remember { mutableStateOf(false) }
  val close: () -> Unit = { if (playing) { confirmLeave = true } else { onExit() } }
  BackHandler(enabled = playing) { confirmLeave = true }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    CloseButton(close)
    when {
      state.working != null -> Working(state.working!!)
      match == null -> Menu(state, viewModel)
      match.status == LiveStatus.Waiting -> Lobby(match.code, onCancel = onExit)
      match.status == LiveStatus.Playing -> Playing(state, match, myUid, viewModel)
      else -> Finished(match, myUid, onExit)
    }
    state.error?.let { Text(it, color = MissRed) }
    Spacer(Modifier.height(16.dp))
  }

  if (confirmLeave && playing) {
    AlertDialog(
      onDismissRequest = { confirmLeave = false },
      title = { Text("Leave the match?") },
      text = { Text("${match!!.opponentNameOf(myUid)} wins if you leave now.") },
      confirmButton = {
        TextButton(
          onClick = {
            confirmLeave = false
            onExit()
          }
        ) {
          Text("Leave", color = MissRed)
        }
      },
      dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep playing", color = Paper) } },
      containerColor = Panel,
    )
  }
}

@Composable
private fun Working(text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
    CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(10.dp))
    Text(text, color = Muted)
  }
}

@Composable
private fun Menu(state: LiveUiState, viewModel: LiveViewModel) {
  Text("LIVE MATCH", style = marquee(28.sp))
  Text(
    "Play a friend in real time: you both see the same scene, and the first right answer takes the round. " +
      "${LiveViewModel.TRIES} tries and ${LiveViewModel.ROUND_SECONDS} seconds a round.",
    color = Muted,
  )
  Spacer(Modifier.height(4.dp))
  GoldButton("Create a match", onClick = viewModel::create)
  Spacer(Modifier.height(12.dp))
  SectionLabel("JOIN A FRIEND'S MATCH")
  Row(verticalAlignment = Alignment.CenterVertically) {
    OutlinedTextField(
      value = state.joinCode,
      onValueChange = { viewModel.onJoinCodeChange(FriendCode.normalize(it).take(FriendCode.LENGTH)) },
      placeholder = { Text("Match code", color = Muted) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Go),
      keyboardActions = KeyboardActions(onGo = { viewModel.join() }),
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
      onClick = viewModel::join,
      enabled = state.joinCode.length == FriendCode.LENGTH,
      shape = RoundedCornerShape(12.dp),
      colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
      modifier = Modifier.height(56.dp),
    ) {
      Text("Join")
    }
  }
}

@Composable
private fun Lobby(code: String, onCancel: () -> Unit) {
  val context = LocalContext.current
  Text("LIVE MATCH", style = marquee(28.sp))
  Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Line)) {
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      SectionLabel("MATCH CODE")
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(code, style = marquee(34.sp).copy(letterSpacing = 4.sp), color = Gold, modifier = Modifier.weight(1f))
        OutlinedButton(
          onClick = {
            val text = "Play me live on Name That Scene! Open Live match and join with code $code"
            context.startActivity(
              Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
            )
          },
          border = BorderStroke(1.dp, Gold),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold),
        ) {
          Icon(painterResource(R.drawable.ic_share), null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share")
        }
      }
      Text("Your friend opens Live match and joins with this code.", color = Muted, fontSize = 13.sp)
    }
  }
  Working("Waiting for your friend to join…")
  Spacer(Modifier.height(8.dp))
  OutlinedButton(onClick = onCancel, border = BorderStroke(1.dp, Line)) { Text("Cancel", color = Paper) }
}

@Composable
private fun ColumnScope.Playing(state: LiveUiState, match: LiveMatch, myUid: String, viewModel: LiveViewModel) {
  val opponent = match.opponentNameOf(myUid)
  val scene = match.scenes.getOrNull(match.round) ?: return
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      "You ${match.scoreOf(myUid)} – ${match.opponentScoreOf(myUid)} $opponent",
      style = marquee(20.sp),
      color = Paper,
      modifier = Modifier.weight(1f),
    )
    Text(if (match.roundOver) "" else "${state.secondsLeft}s", style = marquee(22.sp), color = Gold)
  }
  Text("Round ${match.round + 1} of ${match.scenes.size}", color = Muted)
  SceneImage(url = scene.imageUrl, flashId = 0, alwaysVisible = true)

  if (match.roundOver) {
    val (text, color) =
      when (match.winner) {
        myUid -> "YOU GOT IT" to HitGreen
        null -> "NOBODY GOT IT" to Paper
        else -> "$opponent GOT IT".uppercase() to MissRed
      }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(text, style = marquee(30.sp), color = color, textAlign = TextAlign.Center)
      Text(scene.movie.title.uppercase(), style = marquee(22.sp), color = Paper, textAlign = TextAlign.Center)
      scene.movie.year?.let { Text(it, color = Muted) }
      Spacer(Modifier.height(6.dp))
      Text(if (match.round + 1 < match.scenes.size) "Next scene coming…" else "Final scores coming…", color = Muted)
    }
    return
  }

  val out = myUid in match.outs || state.triesLeft == 0 || state.secondsLeft == 0
  val opponentOut = match.opponentOf(myUid) in match.outs
  Text(
    when {
      out -> "You're out this round. Waiting for $opponent…"
      opponentOut -> "$opponent is out. Your chance! Tries left: ${state.triesLeft}"
      else -> "Tries left: ${state.triesLeft}"
    },
    color = if (out) Muted else Paper,
  )
  if (state.wrongGuesses.isNotEmpty()) {
    Text(state.wrongGuesses.joinToString("  ·  "), color = MissRed, fontSize = 13.sp)
  }
  if (!out) {
    GuessInput(
      query = state.query,
      suggestions = state.suggestions,
      onQueryChange = viewModel::onQueryChange,
      onSelect = viewModel::selectSuggestion,
      onDone = viewModel::guess,
    )
    GoldButton("Guess", onClick = viewModel::guess)
  }
}

@Composable
private fun Finished(match: LiveMatch, myUid: String, onExit: () -> Unit) {
  val opponent = match.opponentNameOf(myUid)
  val mine = match.scoreOf(myUid)
  val theirs = match.opponentScoreOf(myUid)
  val (title, color, detail) =
    when {
      match.status == LiveStatus.Left && match.leftBy != myUid && match.guest == null ->
        Triple("MATCH CLOSED", Paper, "The match was cancelled.")
      match.status == LiveStatus.Left && match.leftBy != myUid -> Triple("YOU WIN", HitGreen, "$opponent left the match.")
      match.status == LiveStatus.Left -> Triple("YOU LEFT", MissRed, "You left the match.")
      mine > theirs -> Triple("YOU WIN", HitGreen, "You beat $opponent.")
      mine < theirs -> Triple("YOU LOSE", MissRed, "$opponent won this one.")
      else -> Triple("DRAW", Paper, "Nobody could split you.")
    }
  Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, style = marquee(48.sp), color = color)
    Text("$mine – $theirs", style = marquee(64.sp), color = Gold)
    Text(detail, color = Paper)
    Spacer(Modifier.height(24.dp))
    GoldButton("Back to menu", onClick = onExit)
  }
}
