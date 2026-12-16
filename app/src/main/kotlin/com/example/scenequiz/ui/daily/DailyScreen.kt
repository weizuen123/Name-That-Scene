package com.example.scenequiz.ui.daily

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.game.GameRules
import com.example.scenequiz.ui.common.CloseButton
import com.example.scenequiz.ui.common.ScoreRow
import com.example.scenequiz.ui.common.ToggleTab
import com.example.scenequiz.ui.game.GoldButton
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.marquee

@Composable
fun DailyScreen(viewModel: DailyViewModel, myUid: String, onPlay: (date: String) -> Unit, onExit: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  var showFriends by rememberSaveable { mutableStateOf(true) }

  // Runs each time the screen comes back into view, e.g. after the game.
  LaunchedEffect(Unit) { viewModel.refresh() }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    CloseButton(onExit)
    Text("DAILY CHALLENGE", style = marquee(28.sp))
    Text(state.date, color = Muted)

    MyEntry(state, onPlay = { viewModel.play(onPlay) })

    state.error?.let {
      Text(it, color = MissRed)
      TextButton(onClick = viewModel::refresh) { Text("Try again", color = Gold) }
    }

    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
      ToggleTab("FRIENDS", selected = showFriends) { showFriends = true }
      ToggleTab("EVERYONE", selected = !showFriends) { showFriends = false }
    }
    val board = if (showFriends) state.friends else state.everyone
    when {
      state.loading && board.isEmpty() -> CircularProgressIndicator(color = Gold, modifier = Modifier.size(28.dp))
      board.isEmpty() ->
        Text(if (showFriends) "None of your friends have finished today's challenge yet." else "Nobody has finished today's challenge yet.", color = Muted)
      else ->
        board.forEachIndexed { i, s -> ScoreRow(rank = i + 1, name = s.name, score = s.score, isMe = s.uid == myUid) }
    }
    Spacer(Modifier.height(16.dp))
  }
}

@Composable
private fun MyEntry(state: DailyUiState, onPlay: () -> Unit) {
  val mine = state.mine
  Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Line)) {
    Column(
      Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      when {
        state.loading && mine == null -> CircularProgressIndicator(color = Gold, modifier = Modifier.size(28.dp))
        mine == null -> {
          Text(
            "${GameRules.TOTAL_ROUNDS} scenes, the same for everyone today. You get one go: leave early and you score nothing.",
            color = Paper,
          )
          if (state.starting) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(10.dp))
              Text("Getting today's scenes…", color = Muted)
            }
          } else {
            GoldButton("Play today's challenge", onClick = onPlay)
          }
        }
        mine.finished -> {
          Text("YOUR SCORE", style = marquee(14.sp), color = Muted)
          Text("%,d".format(mine.score), style = marquee(56.sp), color = Gold)
          Text("${mine.correct} of ${GameRules.TOTAL_ROUNDS} movies guessed. Come back tomorrow for new scenes.", color = Paper)
        }
        else -> Text("You left today's challenge before the end, so there's no score. Come back tomorrow.", color = Paper)
      }
    }
  }
}
