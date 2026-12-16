package com.example.scenequiz.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scenequiz.R
import com.example.scenequiz.ui.theme.Gold
import com.example.scenequiz.ui.theme.Muted
import com.example.scenequiz.ui.theme.Panel
import com.example.scenequiz.ui.theme.Paper
import com.example.scenequiz.ui.theme.marquee

/** Close button for full-screen pages. */
@Composable
fun CloseButton(onClick: () -> Unit) {
  IconButton(onClick = onClick, modifier = Modifier.padding(top = 4.dp)) {
    Icon(painterResource(R.drawable.ic_close), "Close", tint = Paper)
  }
}

@Composable
fun SectionLabel(text: String) {
  Text(text, style = marquee(14.sp), color = Muted)
}

/** One of a row of text tabs; the selected one is gold. */
@Composable
fun ToggleTab(text: String, selected: Boolean, onClick: () -> Unit) {
  TextButton(onClick = onClick) { Text(text, style = marquee(16.sp), color = if (selected) Gold else Muted) }
}

/** A leaderboard line: rank, name, score. The player's own line has a gold border. */
@Composable
fun ScoreRow(rank: Int, name: String, score: Int, isMe: Boolean, detail: String? = null) {
  Surface(color = Panel, shape = RoundedCornerShape(12.dp), border = if (isMe) BorderStroke(1.dp, Gold) else null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Text("$rank", style = marquee(18.sp), color = Muted, modifier = Modifier.width(32.dp))
      Text(
        if (isMe) "$name (you)" else name,
        color = Paper,
        fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.weight(1f),
      )
      detail?.let { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp)) }
      Text("%,d".format(score), style = marquee(20.sp), color = Gold)
    }
  }
}
