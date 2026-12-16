package com.practicum.playlistmaker.player.service

import com.practicum.playlistmaker.player.ui.PlayerScreenState
import kotlinx.coroutines.flow.StateFlow

interface AudioPlayerControl {
    fun getPlayerState(): StateFlow<PlayerScreenState>
    fun startPlayer()
    fun pausePlayer()
    fun showNotification()
    fun hideNotification()
}