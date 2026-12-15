package com.example.scenequiz

import androidx.navigation3.runtime.NavKey
import com.example.scenequiz.game.GameMode
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

@Serializable data class Game(val mode: GameMode) : NavKey
