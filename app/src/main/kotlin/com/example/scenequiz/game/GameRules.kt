package com.example.scenequiz.game

import java.text.Normalizer

enum class GameMode {
  /** Scene stays on screen; type the title. */
  Classic,
  /** Scene shows for [GameRules.FLASH_MS], then hides; type the title. */
  Flash,
}

object GameRules {
  const val TOTAL_ROUNDS = 10
  /** How long the scene stays on screen each time it flashes. */
  const val FLASH_MS = 1_000L

  /** Tries per round. Each wrong guess (or, in Flash, each replay) uses one. */
  fun tries(mode: GameMode): Int =
    when (mode) {
      GameMode.Classic -> 3
      GameMode.Flash -> 5
    }

  /** Points for a correct guess after [stage] tries used (0-based): 100 per try left. */
  fun guessPoints(mode: GameMode, stage: Int): Int = (tries(mode) - stage).coerceAtLeast(0) * 100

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
