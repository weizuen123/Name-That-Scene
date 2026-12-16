package com.example.scenequiz

import androidx.navigation3.runtime.NavKey
import com.example.scenequiz.game.GameMode
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

@Serializable data class Game(val mode: GameMode) : NavKey

@Serializable data object Daily : NavKey

@Serializable data class DailyGame(val date: String) : NavKey

@Serializable data object Account : NavKey

@Serializable data object Duels : NavKey

@Serializable data class DuelGame(val duelId: String) : NavKey

@Serializable data object Weekly : NavKey

@Serializable data object Live : NavKey
