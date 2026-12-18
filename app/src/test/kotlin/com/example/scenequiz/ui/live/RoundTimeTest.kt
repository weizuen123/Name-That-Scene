package com.example.scenequiz.ui.live

import com.example.scenequiz.ui.live.LiveViewModel.Companion.roundMillisLeft
import org.junit.Assert.assertEquals
import org.junit.Test

class RoundTimeTest {
  private val start = 1_000_000L

  @Test
  fun freshRound_getsTheFullTime() {
    assertEquals(30_000L, roundMillisLeft(start, start))
  }

  @Test
  fun lateUpdate_getsOnlyWhatIsLeft() {
    assertEquals(5_000L, roundMillisLeft(start, start + 25_000))
  }

  @Test
  fun pastTheEnd_getsNothing() {
    assertEquals(0L, roundMillisLeft(start, start + 32_000))
  }

  @Test
  fun clockSlightlyBehindServer_getsTheFullTime() {
    assertEquals(30_000L, roundMillisLeft(start, start - 2_000))
  }

  @Test
  fun clockFarOff_fallsBackToTheFullTime() {
    assertEquals(30_000L, roundMillisLeft(start, start - 60_000))
    assertEquals(30_000L, roundMillisLeft(start, start + 120_000))
  }

  @Test
  fun noStartTimeYet_getsTheFullTime() {
    assertEquals(30_000L, roundMillisLeft(null, start))
  }
}
