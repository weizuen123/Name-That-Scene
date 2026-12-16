package com.example.scenequiz.ui.duel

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.data.Duel
import com.example.scenequiz.data.Friend
import com.example.scenequiz.ui.common.CloseButton
import com.example.scenequiz.ui.common.SectionLabel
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
fun DuelsScreen(
  viewModel: DuelsViewModel,
  myUid: String,
  onOpenGame: (duelId: String) -> Unit,
  onAddFriends: () -> Unit,
  onExit: () -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  // Runs each time the screen comes back into view, e.g. after a game.
  LaunchedEffect(Unit) { viewModel.refresh() }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    CloseButton(onExit)
    Text("DUELS", style = marquee(28.sp))
    Text("You and a friend play the same 10 scenes, each in your own time. Higher score wins.", color = Muted)

    if (state.starting) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("Getting the scenes ready…", color = Muted)
      }
    }
    state.error?.let {
      Text(it, color = MissRed)
      TextButton(onClick = viewModel::refresh) { Text("Try again", color = Gold) }
    }

    Spacer(Modifier.height(4.dp))
    SectionLabel("CHALLENGE A FRIEND")
    when {
      state.loading && state.friends.isEmpty() -> CircularProgressIndicator(color = Gold, modifier = Modifier.size(28.dp))
      state.friends.isEmpty() -> {
        Text("Add friends first: you duel with friends only.", color = Muted)
        OutlinedButton(onClick = onAddFriends, border = BorderStroke(1.dp, Gold)) { Text("Add friends", color = Gold) }
      }
      else ->
        state.friends.forEach { friend ->
          FriendLine(friend, enabled = !state.starting) { viewModel.challenge(friend, onOpenGame) }
        }
    }

    Spacer(Modifier.height(4.dp))
    SectionLabel("YOUR DUELS")
    if (!state.loading && state.duels.isEmpty()) Text("No duels yet.", color = Muted)
    state.duels.forEach { duel ->
      DuelCard(
        duel = duel,
        myUid = myUid,
        enabled = !state.starting,
        onPlay = { viewModel.play(duel, onOpenGame) },
        onRematch = {
          duel.opponentOf(myUid)?.let { viewModel.challenge(Friend(it, duel.nameOf(it)), onOpenGame) }
        },
      )
    }
    Spacer(Modifier.height(16.dp))
  }
}

@Composable
private fun FriendLine(friend: Friend, enabled: Boolean, onChallenge: () -> Unit) {
  Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(friend.name, color = Paper, modifier = Modifier.weight(1f))
      Button(
        onClick = onChallenge,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
      ) {
        Text("Duel")
      }
    }
  }
}

@Composable
private fun DuelCard(duel: Duel, myUid: String, enabled: Boolean, onPlay: () -> Unit, onRematch: () -> Unit) {
  val opponent = duel.opponentOf(myUid)
  val mine = duel.results[myUid]
  val theirs = opponent?.let { duel.results[it] }
  Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, if (mine == null) Gold else Line)) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("vs ${duel.nameOf(opponent)}", color = Paper, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (mine != null && theirs != null) {
          Text("%,d – %,d".format(mine.score, theirs.score), style = marquee(20.sp), color = Gold)
        }
      }
      when {
        mine == null -> {
          Text(
            if (theirs != null) "${duel.nameOf(opponent)} played. Your turn: one go." else "Your turn: one go.",
            color = Muted,
          )
          Button(
            onClick = onPlay,
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
          ) {
            Text("Play")
          }
        }
        theirs == null -> Text("You scored %,d. Waiting for ${duel.nameOf(opponent)}.".format(mine.score), color = Muted)
        else -> {
          val (text, color) =
            when {
              mine.score > theirs.score -> "You won" to HitGreen
              mine.score < theirs.score -> "You lost" to MissRed
              else -> "Draw" to Paper
            }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = marquee(18.sp), color = color, modifier = Modifier.weight(1f))
            TextButton(onClick = onRematch, enabled = enabled) { Text("Rematch", color = Gold) }
          }
        }
      }
    }
  }
}
