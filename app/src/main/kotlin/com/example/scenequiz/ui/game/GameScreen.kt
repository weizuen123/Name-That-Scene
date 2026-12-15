package com.example.scenequiz.ui.game

import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.scenequiz.data.MovieSummary
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.game.GameRules

private val CorrectGreen = Color(0xFF2E7D32)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(viewModel: GameViewModel, onExit: () -> Unit) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(if (state.mode == GameMode.Flash) "Flash" else "Classic") },
        actions = { TextButton(onClick = onExit) { Text("Quit") } },
      )
    }
  ) { padding ->
    Column(
      Modifier.padding(padding)
        .fillMaxSize()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (val phase = state.phase) {
        Phase.Loading -> CenteredBox { CircularProgressIndicator() }
        is Phase.Error ->
          CenteredBox {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(phase.message, textAlign = TextAlign.Center)
              Spacer(Modifier.height(12.dp))
              Button(onClick = viewModel::retry) { Text("Try again") }
            }
          }
        Phase.GameOver -> GameOver(state, onExit)
        Phase.Playing,
        is Phase.RoundOver -> Round(state, viewModel)
      }
    }
  }
}

@Composable
private fun Round(state: GameUiState, viewModel: GameViewModel) {
  val question = state.question ?: return
  val roundOver = state.phase as? Phase.RoundOver

  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text("Round ${state.round}/${state.totalRounds}", style = MaterialTheme.typography.titleMedium)
    Text("Score ${state.score}", style = MaterialTheme.typography.titleMedium)
  }

  SceneImage(
    url = question.imageUrl,
    flashId = state.stage,
    alwaysVisible = roundOver != null || state.mode == GameMode.Classic,
  )

  GuessControls(state, viewModel, playing = roundOver == null)

  if (roundOver != null) {
    RoundResult(state, roundOver.correct, question.movie)
    Button(onClick = viewModel::nextRound, modifier = Modifier.fillMaxWidth()) {
      Text(if (state.round >= state.totalRounds) "See results" else "Next scene")
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuessControls(state: GameUiState, viewModel: GameViewModel, playing: Boolean) {
  if (state.wrongGuesses.isNotEmpty()) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      state.wrongGuesses.forEach { SuggestionChip(onClick = {}, label = { Text("✗ $it") }) }
    }
  }
  if (!playing) return

  Text(
    "${if (state.mode == GameMode.Flash) "Flash" else "Try"} ${state.stage + 1}/${GameRules.STAGES} · worth ${state.pointsAvailable} pts",
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  // When suggestions arrive, scroll the field and its suggestions up above the keyboard.
  val guessArea = remember { BringIntoViewRequester() }
  LaunchedEffect(state.suggestions) {
    if (state.suggestions.isNotEmpty()) guessArea.bringIntoView()
  }
  Column(
    Modifier.fillMaxWidth().bringIntoViewRequester(guessArea),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // TextFieldValue so the cursor jumps to the end when a suggestion fills the box.
    var field by remember { mutableStateOf(TextFieldValue(state.query)) }
    if (field.text != state.query) field = TextFieldValue(state.query, TextRange(state.query.length))
    OutlinedTextField(
      value = field,
      onValueChange = {
        field = it
        if (it.text != state.query) viewModel.onQueryChange(it.text)
      },
      label = { Text("Which movie is this?") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { viewModel.guess() }),
      modifier = Modifier.fillMaxWidth(),
    )
    if (state.suggestions.isNotEmpty()) {
      OutlinedCard(Modifier.fillMaxWidth()) {
        state.suggestions.forEachIndexed { i, movie ->
          if (i > 0) HorizontalDivider()
          Text(
            movie.displayTitle,
            modifier = Modifier.fillMaxWidth().clickable { viewModel.selectSuggestion(movie) }.padding(14.dp),
          )
        }
      }
    }
  }
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = viewModel::guess, enabled = state.query.isNotBlank()) { Text("Guess") }
    if (state.mode == GameMode.Flash && !state.isLastStage) {
      OutlinedButton(onClick = viewModel::showAgain) { Text("Show again") }
    } else {
      OutlinedButton(onClick = viewModel::giveUp) { Text("Give up") }
    }
  }
}

@Composable
private fun RoundResult(state: GameUiState, correct: Boolean, movie: MovieSummary) {
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      if (correct) "Correct! +${state.roundPoints}" else "Not this time",
      style = MaterialTheme.typography.headlineSmall,
      color = if (correct) CorrectGreen else MaterialTheme.colorScheme.error,
      fontWeight = FontWeight.Bold,
    )
    Text("It was ${movie.displayTitle}", style = MaterialTheme.typography.titleMedium)
  }
}

@Composable
private fun GameOver(state: GameUiState, onExit: () -> Unit) {
  CenteredBox {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Final score", style = MaterialTheme.typography.titleMedium)
      Text("${state.score}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
      Text("${state.correctCount} of ${state.totalRounds} movies guessed")
      Button(onClick = onExit) { Text("Back to menu") }
    }
  }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
  Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), contentAlignment = Alignment.Center) {
    content()
  }
}
