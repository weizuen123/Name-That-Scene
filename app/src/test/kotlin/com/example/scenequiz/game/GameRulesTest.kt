package com.example.scenequiz.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {
  @Test
  fun titleMatch_ignoresCasePunctuationAccentsAndLeadingThe() {
    assertTrue(GameRules.isTitleMatch("dark knight", "The Dark Knight"))
    assertTrue(GameRules.isTitleMatch("spider-man: no way home", "Spider-Man: No Way Home"))
    assertTrue(GameRules.isTitleMatch("Amelie", "Amélie"))
    assertTrue(GameRules.isTitleMatch("fast and furious", "Fast & Furious"))
  }

  @Test
  fun titleMatch_rejectsWrongOrEmptyGuess() {
    assertFalse(GameRules.isTitleMatch("Dark Knight Rises", "The Dark Knight"))
    assertFalse(GameRules.isTitleMatch("  ", "Up"))
  }

  @Test
  fun guessPoints_dropBy100PerTry() {
    assertEquals(listOf(300, 200, 100), (0 until 3).map { GameRules.guessPoints(GameMode.Classic, it) })
    assertEquals(listOf(500, 400, 300, 200, 100), (0 until 5).map { GameRules.guessPoints(GameMode.Flash, it) })
  }
}
