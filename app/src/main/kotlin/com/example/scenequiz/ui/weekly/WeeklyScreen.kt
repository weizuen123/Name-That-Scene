package com.example.scenequiz.ui.weekly

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.ui.common.CloseButton
import com.example.scenequiz.ui.common.ScoreRow
import com.example.scenequiz.ui.common.ToggleTab
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.marquee

@Composable
fun WeeklyScreen(viewModel: WeeklyViewModel, myUid: String, onExit: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.refresh() }

  Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    CloseButton(onExit)
    Text("THIS WEEK", style = marquee(28.sp))
    Text(
      "${state.week}: your best Classic and Flash game counts. A new week starts Monday at 8 am Malaysia time.",
      color = Muted,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      ToggleTab("CLASSIC", selected = state.mode == GameMode.Classic) { viewModel.selectMode(GameMode.Classic) }
      ToggleTab("FLASH", selected = state.mode == GameMode.Flash) { viewModel.selectMode(GameMode.Flash) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      ToggleTab("FRIENDS", selected = state.friendsOnly) { viewModel.showFriends(true) }
      ToggleTab("EVERYONE", selected = !state.friendsOnly) { viewModel.showFriends(false) }
    }
    state.error?.let {
      Text(it, color = MissRed)
      TextButton(onClick = viewModel::refresh) { Text("Try again", color = Gold) }
    }
    val board = state.board
    when {
      state.loading && board.isEmpty() -> CircularProgressIndicator(color = Gold, modifier = Modifier.size(28.dp))
      board.isEmpty() -> Text("No scores yet this week. Play a game while signed in to get on the board.", color = Muted)
      else ->
        board.forEachIndexed { i, s ->
          ScoreRow(
            rank = i + 1,
            name = s.name,
            score = s.best,
            isMe = s.uid == myUid,
            detail = if (s.games == 1) "1 game" else "${s.games} games",
          )
        }
    }
    Spacer(Modifier.height(16.dp))
  }
}
