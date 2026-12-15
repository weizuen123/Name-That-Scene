package com.example.scenequiz.game

import java.text.Normalizer

enum class GameMode {
  Flash,
  MultipleChoice,
}

object GameRules {
  const val TOTAL_ROUNDS = 10
  const val CHOICE_POINTS = 300

  /** How long the scene stays on screen each time it flashes. */
  const val FLASH_MS = 1_000L

  /** Flashes per round: the first one plus up to four replays. */
  const val STAGES = 5

  /** Points for a correct guess after [stage] replays (0-based): 500, 400, ... 100. */
  fun flashPoints(stage: Int): Int = (STAGES - stage).coerceAtLeast(0) * 100

  /** Loose title match for typed guesses: ignores case, accents, punctuation and a leading "the". */
  fun isTitleMatch(guess: String, title: String): Boolean {
    val g = normalize(guess)
    return g.isNotEmpty() && g == normalize(title)
  }

  private fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
      .replace(Regex("\\p{M}+"), "")
      .lowercase()
      .replace("&", "and")
      .replace(Regex("[^a-z0-9 ]"), " ")
      .trim()
      .removePrefix("the ")
      .replace(Regex("\\s+"), "")
}
