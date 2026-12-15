package com.example.scenequiz.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.game.GameRules
import com.example.scenequiz.ui.theme.SceneQuizTheme

@Composable
fun HomeScreen(hasApiKey: Boolean, onStart: (GameMode) -> Unit) {
  Column(
    Modifier.fillMaxSize()
      .safeDrawingPadding()
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Scene Quiz", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    Text("Guess the movie from a single scene. ${GameRules.TOTAL_ROUNDS} scenes per game.")

    if (!hasApiKey) {
      Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Text(
          "No TMDB API key. Add tmdb.api.key=YOUR_KEY to local.properties and rebuild. " +
            "Get a free key at themoviedb.org/settings/api.",
          modifier = Modifier.padding(16.dp),
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
    }

    ModeCard(
      title = "Flash",
      body = "The scene shows for one second, then it's gone. Each wrong guess or replay flashes it again. Fewer replays, more points.",
      enabled = hasApiKey,
      onClick = { onStart(GameMode.Flash) },
    )
    ModeCard(
      title = "Multiple choice",
      body = "See the whole scene and pick the right title from four.",
      enabled = hasApiKey,
      onClick = { onStart(GameMode.MultipleChoice) },
    )

    Spacer(Modifier.height(8.dp))
    // Attribution required by the TMDB API terms of use.
    Text(
      "This product uses the TMDB API but is not endorsed or certified by TMDB.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun ModeCard(title: String, body: String, enabled: Boolean, onClick: () -> Unit) {
  ElevatedCard(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
      Text(body, style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun HomeScreenPreview() {
  SceneQuizTheme { HomeScreen(hasApiKey = false, onStart = {}) }
}
