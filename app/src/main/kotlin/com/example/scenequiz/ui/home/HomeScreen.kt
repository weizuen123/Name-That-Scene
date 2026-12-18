package com.example.scenequiz.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scenequiz.BuildConfig
import com.example.scenequiz.R
import com.example.scenequiz.data.Profile
import com.example.scenequiz.game.GameMode
import com.example.scenequiz.ui.account.AccountState
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Line
import com.example.scenequiz.ui.theme.MissRed
import com.example.scenequiz.ui.theme.MissRedBg
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.OnGold
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.SceneQuizTheme
import com.example.scenequiz.ui.theme.marquee

@Composable
fun HomeScreen(
  hasApiKey: Boolean,
  account: AccountState,
  accountBusy: Boolean,
  onStart: (GameMode) -> Unit,
  onDaily: () -> Unit,
  onDuels: () -> Unit,
  onLive: () -> Unit,
  onWeekly: () -> Unit,
  onSignIn: () -> Unit,
  onAccount: () -> Unit,
  onRetryAccount: () -> Unit,
) {
  Column(
    Modifier.fillMaxSize()
      .safeDrawingPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    AccountButton(account, accountBusy, onSignIn, onAccount, onRetryAccount)
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.ic_logo), null, tint = Gold, modifier = Modifier.size(64.dp))
      Spacer(Modifier.width(14.dp))
      Text("NAME THAT\nSCENE", style = marquee(42.sp).copy(lineHeight = 40.sp))
    }
    Text("How well do you know your movies?", color = Muted)
    Spacer(Modifier.height(4.dp))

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

    // Friend modes need an account: signed out, each tile asks to sign in.
    val signedIn = account is AccountState.SignedIn
    val friendsEnabled = hasApiKey && !accountBusy
    Spacer(Modifier.height(4.dp))
    Text(if (signedIn) "WITH FRIENDS" else "WITH FRIENDS: SIGN IN TO PLAY", style = marquee(14.sp), color = Muted)
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      FriendTile("DAILY", "Same 10 for everyone", R.drawable.ic_today, friendsEnabled, if (signedIn) onDaily else onSignIn)
      FriendTile("DUEL", "Same scenes, your own time", R.drawable.ic_duel, friendsEnabled, if (signedIn) onDuels else onSignIn)
      FriendTile("LIVE", "Head to head, right now", R.drawable.ic_live, friendsEnabled, if (signedIn) onLive else onSignIn)
    }
    TextButton(onClick = if (signedIn) onWeekly else onSignIn, enabled = friendsEnabled) {
      Icon(painterResource(R.drawable.ic_leaderboard), null, tint = Gold, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text("This week's leaderboard", color = Gold)
    }

    Spacer(Modifier.height(12.dp))
    // Attribution required by the TMDB API terms of use.
    Text(
      "This product uses the TMDB API but is not endorsed or certified by TMDB.",
      style = MaterialTheme.typography.bodySmall,
      color = Muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
    // Read from versionName in app/build.gradle.kts, so it updates on each release.
    Text(
      "v${BuildConfig.VERSION_NAME}",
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

@Composable
private fun RowScope.FriendTile(title: String, body: String, icon: Int, enabled: Boolean, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = Panel,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, Gold),
    modifier = Modifier.weight(1f).fillMaxHeight().alpha(if (enabled) 1f else 0.4f),
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Icon(painterResource(icon), null, tint = Gold, modifier = Modifier.size(22.dp))
      Text(title, style = marquee(20.sp))
      Text(body, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
    }
  }
}

/** Top-right: "Sign in", or the player's name leading to their account. */
@Composable
private fun AccountButton(
  account: AccountState,
  busy: Boolean,
  onSignIn: () -> Unit,
  onAccount: () -> Unit,
  onRetry: () -> Unit,
) {
  Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
    when {
      busy || account == AccountState.Loading ->
        CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
      account is AccountState.SignedIn ->
        TextButton(onClick = onAccount) {
          Icon(painterResource(R.drawable.ic_person), null, tint = Gold, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(6.dp))
          Text(account.profile.name.substringBefore(' '), color = Paper)
        }
      account is AccountState.Failed -> TextButton(onClick = onRetry) { Text("Couldn't load account. Retry", color = MissRed) }
      else -> TextButton(onClick = onSignIn) { Text("Sign in", color = Gold) }
    }
  }
}

@Preview(backgroundColor = 0xFF0E0E10, showBackground = true, showSystemUi = true)
@Composable
private fun HomeScreenPreview() {
  SceneQuizTheme {
    HomeScreen(
      hasApiKey = true,
      account = AccountState.SignedIn(Profile("uid", "Alex Tan", "ABC234")),
      accountBusy = false,
      onStart = {},
      onDaily = {},
      onDuels = {},
      onLive = {},
      onWeekly = {},
      onSignIn = {},
      onAccount = {},
      onRetryAccount = {},
    )
  }
}
