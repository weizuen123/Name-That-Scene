package com.example.scenequiz.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.scenequiz.R
import com.example.scenequiz.game.GameRules
import kotlinx.coroutines.delay

/**
 * A movie still. With [alwaysVisible] false it is hidden except for a [GameRules.FLASH_MS] flash,
 * which runs once the image has loaded and again every time [flashId] changes.
 */
@Composable
fun SceneImage(
  url: String,
  flashId: Int,
  alwaysVisible: Boolean,
  modifier: Modifier = Modifier,
) {
  var loaded by remember(url) { mutableStateOf(false) }
  var flashing by remember(url) { mutableStateOf(false) }

  LaunchedEffect(url, flashId, loaded, alwaysVisible) {
    if (loaded && !alwaysVisible) {
      flashing = true
      delay(GameRules.FLASH_MS)
      flashing = false
    }
  }

  Box(
    modifier
      .fillMaxWidth()
      .aspectRatio(16f / 9f)
      .clip(RoundedCornerShape(14.dp))
      .background(Color.Black),
    contentAlignment = Alignment.Center,
  ) {
    // The scene: shown during a flash, or for good once the round is over.
    AnimatedVisibility(
      visible = loaded && (alwaysVisible || flashing),
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      AsyncImage(
        model = url,
        contentDescription = "Movie scene",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    // Invisible loader: AnimatedVisibility does not compose hidden content, so load it here.
    if (!loaded) {
      AsyncImage(
        model = url,
        contentDescription = null,
        onSuccess = { loaded = true },
        modifier = Modifier.fillMaxSize().alpha(0f),
      )
      CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    } else if (!alwaysVisible && !flashing) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_bolt), null, tint = Color(0xFF555555), modifier = Modifier.size(30.dp))
        Text("Blink and you'll miss it", color = Color(0xFF6E6E6E), fontSize = 12.sp)
      }
    }
  }
}
