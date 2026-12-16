package com.example.scenequiz.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.R
import com.example.scenequiz.data.MovieSummary
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.HitGreen
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.MissRedBg
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.OnGold
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.marquee

@Composable
fun GameScreen(viewModel: GameViewModel, onExit: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  // safeDrawingPadding includes the keyboard, so the bottom buttons sit above it.
  Column(
    Modifier.fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .safeDrawingPadding()
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    TopBar(state, onExit)
    Spacer(Modifier.height(16.dp))
    when (val phase = state.phase) {
      Phase.Loading -> Centered { CircularProgressIndicator(color = Gold) }
      is Phase.Error ->
        Centered {
          Text(phase.message, textAlign = TextAlign.Center, color = Paper)
          Spacer(Modifier.height(16.dp))
          GoldButton("Try again", onClick = viewModel::retry)
        }
      Phase.GameOver -> GameOver(state, onExit)
      Phase.Playing,
      is Phase.RoundOver -> Round(state, viewModel)
    }
  }
}

@Composable
private fun TopBar(state: GameUiState, onExit: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onExit) {
      Icon(painterResource(R.drawable.ic_close), contentDescription = "Quit", tint = Muted)
    }
    // One segment per round: gold = done, white = current, grey = to come.
    Row(
      Modifier.weight(1f).padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      val current = if (state.phase is Phase.RoundOver || state.phase == Phase.GameOver) state.round + 1 else state.round
      for (i in 1..state.totalRounds) {
        val color =
          when {
            i < current -> Gold
            i == current -> Paper
            else -> Line
          }
        Box(Modifier.weight(1f).height(4.dp).background(color, RoundedCornerShape(2.dp)))
      }
    }
    Text("%,d".format(state.score), style = marquee(22.sp), color = Gold)
  }
}

@Composable
private fun Round(state: GameUiState, viewModel: GameViewModel) {
  val question = state.question ?: return
  val roundOver = state.phase as? Phase.RoundOver

  Column(Modifier.fillMaxSize()) {
    Column(
      Modifier.weight(1f).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SceneImage(
        url = question.imageUrl,
        flashId = state.stage,
        alwaysVisible = roundOver != null || state.mode == GameMode.Classic,
      )
      if (roundOver == null) {
        TriesRow(state)
        WrongGuesses(state.wrongGuesses)
        GuessField(state, viewModel)
      } else {
        RoundResult(state, roundOver.correct, question.movie)
        WrongGuesses(state.wrongGuesses)
      }
    }
    Spacer(Modifier.height(12.dp))
    if (roundOver == null) {
      if (state.mode == GameMode.Flash && !state.isLastStage) {
        OutlinedButton(
          onClick = viewModel::showAgain,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Gold),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold),
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
          Icon(painterResource(R.drawable.ic_bolt), null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Flash again")
          Spacer(Modifier.width(8.dp))
          Text("−100", color = Gold.copy(alpha = 0.7f))
        }
        Spacer(Modifier.height(10.dp))
      }
      GoldButton("Guess", onClick = viewModel::guess)
      if (state.mode == GameMode.Classic || state.isLastStage) {
        TextButton(onClick = viewModel::giveUp, modifier = Modifier.fillMaxWidth()) {
          Text("Give up", color = Muted)
        }
      }
    } else {
      GoldButton(
        if (state.round >= state.totalRounds) "See results" else "Next scene",
        onClick = viewModel::nextRound,
        trailingIcon = R.drawable.ic_arrow_forward,
      )
    }
  }
}

/** Pips for the tries left, gold = still available. */
@Composable
private fun TriesRow(state: GameUiState) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
      repeat(state.tries) { i ->
        val left = i < state.tries - state.stage
        Box(Modifier.width(24.dp).height(5.dp).background(if (left) Gold else Line, RoundedCornerShape(3.dp)))
      }
    }
    Text("Worth ${state.pointsAvailable}", color = Muted, fontSize = 13.sp)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WrongGuesses(guesses: List<String>) {
  if (guesses.isEmpty()) return
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    guesses.forEach {
      Text(
        it,
        color = MissRed,
        fontSize = 12.sp,
        modifier = Modifier.background(MissRedBg, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun GuessField(state: GameUiState, viewModel: GameViewModel) {
  GuessInput(
    query = state.query,
    suggestions = state.suggestions,
    onQueryChange = viewModel::onQueryChange,
    onSelect = viewModel::selectSuggestion,
    onDone = viewModel::guess,
  )
}

/** Title box with TMDB suggestions under it. Also used by the Live match screen. */
@Composable
internal fun GuessInput(
  query: String,
  suggestions: List<MovieSummary>,
  onQueryChange: (String) -> Unit,
  onSelect: (MovieSummary) -> Unit,
  onDone: () -> Unit,
) {
  // When suggestions arrive, scroll the field and its suggestions into view above the keyboard.
  val guessArea = remember { BringIntoViewRequester() }
  LaunchedEffect(suggestions) {
    if (suggestions.isNotEmpty()) guessArea.bringIntoView()
  }
  Column(
    Modifier.fillMaxWidth().bringIntoViewRequester(guessArea),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // TextFieldValue so the cursor jumps to the end when a suggestion fills the box.
    var field by remember { mutableStateOf(TextFieldValue(query)) }
    if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    OutlinedTextField(
      value = field,
      onValueChange = {
        field = it
        if (it.text != query) onQueryChange(it.text)
      },
      placeholder = { Text("Which movie is this?", color = Muted) },
      leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, tint = Muted) },
      singleLine = true,
      shape = RoundedCornerShape(12.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Gold,
          unfocusedBorderColor = Line,
          focusedContainerColor = Panel,
          unfocusedContainerColor = Panel,
          cursorColor = Gold,
        ),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onDone() }),
      modifier = Modifier.fillMaxWidth(),
    )
    if (suggestions.isNotEmpty()) {
      Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
        Column {
          suggestions.forEachIndexed { i, movie ->
            if (i > 0) HorizontalDivider(color = Line)
            Row(
              Modifier.fillMaxWidth().clickable { onSelect(movie) }.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
              Text(movie.title, color = Paper, modifier = Modifier.weight(1f, fill = false))
              movie.year?.let {
                Spacer(Modifier.width(8.dp))
                Text(it, color = Muted)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RoundResult(state: GameUiState, correct: Boolean, movie: MovieSummary) {
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Spacer(Modifier.height(4.dp))
    Text(
      if (correct) "+${state.roundPoints}" else "MISSED",
      style = marquee(48.sp),
      color = if (correct) HitGreen else MissRed,
    )
    Text(
      if (correct) "Got it on try ${state.stage + 1}" else "The answer was",
      color = Muted,
    )
  }
  Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(movie.title.uppercase(), style = marquee(26.sp), color = Paper, textAlign = TextAlign.Center)
      movie.year?.let { Text(it, color = Muted) }
    }
  }
}

@Composable
private fun ColumnScope.GameOver(state: GameUiState, onExit: () -> Unit) {
  Centered {
    Text("FINAL SCORE", style = marquee(18.sp), color = Muted)
    Text("%,d".format(state.score), style = marquee(72.sp), color = Gold)
    Text("${state.correctCount} of ${state.totalRounds} movies guessed", color = Paper)
    Spacer(Modifier.height(24.dp))
    GoldButton("Back to menu", onClick = onExit)
  }
}

@Composable
internal fun GoldButton(text: String, onClick: () -> Unit, trailingIcon: Int? = null) {
  Button(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
    modifier = Modifier.fillMaxWidth().height(52.dp),
  ) {
    Text(text, fontSize = 16.sp)
    if (trailingIcon != null) {
      Spacer(Modifier.width(6.dp))
      Icon(painterResource(trailingIcon), null, modifier = Modifier.size(18.dp))
    }
  }
}

@Composable
internal fun ColumnScope.Centered(content: @Composable () -> Unit) {
  Column(
    Modifier.fillMaxWidth().weight(1f),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    content()
  }
}
