package com.example.scenequiz.ui.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scenequiz.R
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.MissRedBg
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.OnGold
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.SceneQuizTheme
import com.example.scenequiz.ui.theme.marquee

@Composable
fun HomeScreen(hasApiKey: Boolean, onStart: (GameMode) -> Unit) {
  Column(
    Modifier.fillMaxSize()
      .safeDrawingPadding()
      .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Spacer(Modifier.height(24.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.ic_logo), null, tint = Gold, modifier = Modifier.size(64.dp))
      Spacer(Modifier.width(14.dp))
      Text("NAME THAT\nSCENE", style = marquee(42.sp).copy(lineHeight = 40.sp))
    }
    Text("How well do you know your movies?", color = Muted)
    Spacer(Modifier.height(16.dp))

    if (!hasApiKey) {
      Surface(color = MissRedBg, shape = RoundedCornerShape(12.dp)) {
        Text(
          "No TMDB API key. Add tmdb.api.key=YOUR_KEY to local.properties and rebuild.",
          color = MissRed,
          modifier = Modifier.padding(14.dp),
        )
      }
    }

    ModeCard(
      title = "CLASSIC",
      body = "See the scene. Name the movie. 3 tries.",
      icon = R.drawable.ic_play,
      featured = true,
      enabled = hasApiKey,
      onClick = { onStart(GameMode.Classic) },
    )
    ModeCard(
      title = "FLASH",
      body = "One second. Then it's gone.",
      icon = R.drawable.ic_bolt,
      featured = false,
      enabled = hasApiKey,
      onClick = { onStart(GameMode.Flash) },
    )

    Spacer(Modifier.weight(1f))
    // Attribution required by the TMDB API terms of use.
    Text(
      "This product uses the TMDB API but is not endorsed or certified by TMDB.",
      style = MaterialTheme.typography.bodySmall,
      color = Muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun ModeCard(
  title: String,
  body: String,
  icon: Int,
  featured: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val content = if (featured) OnGold else MaterialTheme.colorScheme.onSurface
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = if (featured) Gold else Panel,
    contentColor = content,
    shape = RoundedCornerShape(16.dp),
    border = if (featured) null else BorderStroke(1.dp, Line),
    modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f),
  ) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = marquee(28.sp), modifier = Modifier.weight(1f))
        Icon(painterResource(icon), null, tint = if (featured) OnGold else Gold)
      }
      Text(body, color = if (featured) OnGold else Muted, fontSize = 14.sp)
    }
  }
}

@Preview(backgroundColor = 0xFF0E0E10, showBackground = true, showSystemUi = true)
@Composable
private fun HomeScreenPreview() {
  SceneQuizTheme { HomeScreen(hasApiKey = true, onStart = {}) }
}
