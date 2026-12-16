package com.practicum.playlistmaker.player.ui

import android.media.MediaPlayer
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.practicum.playlistmaker.library.domain.api.FavoritesInteractor
import com.practicum.playlistmaker.library.domain.api.PlaylistsInteractor
import com.practicum.playlistmaker.library.domain.models.Playlist
import com.practicum.playlistmaker.player.service.AudioPlayerControl
import com.practicum.playlistmaker.search.domain.models.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class PlayerViewModel(
    private val favoritesInteractor: FavoritesInteractor,
    private val playlistsInteractor: PlaylistsInteractor
) : ViewModel() {

    private var audioPlayerControl: AudioPlayerControl? = null
    private var serviceStateJob: Job? = null

    private var currentIsFavorite = false
    private var lastServiceState: PlayerScreenState = PlayerScreenState.Default(false)

    private val _playerScreenState = MutableLiveData<PlayerScreenState>(PlayerScreenState.Default(false))
    val playerScreenState: LiveData<PlayerScreenState> = _playerScreenState

    private val _playlistsLiveData = MutableLiveData<List<Playlist>>()
    val playlistsLiveData: LiveData<List<Playlist>> = _playlistsLiveData

    private val _showToastLiveData = MutableLiveData<String>()
    val showToastLiveData: LiveData<String> = _showToastLiveData

    fun setAudioPlayerControl(control: AudioPlayerControl) {
        audioPlayerControl = control
        serviceStateJob?.cancel()
        serviceStateJob = viewModelScope.launch {
            control.getPlayerState().collect { state ->
                lastServiceState = state
                emitCombinedState()
            }
        }
    }

    fun removeAudioPlayerControl() {
        serviceStateJob?.cancel()
        serviceStateJob = null
        audioPlayerControl = null
    }

    fun observePlaylists() {
        viewModelScope.launch(Dispatchers.IO) {
            playlistsInteractor.getPlaylists()
                .collect { list ->
                    _playlistsLiveData.postValue(list)
                }
        }
    }

    fun addTrackToPlaylist(playlist: Playlist, track: Track) {
        viewModelScope.launch {
            val isAdded = playlistsInteractor.addTrackToPlaylist(playlist.id, track)
            if (isAdded) {
                _showToastLiveData.postValue("Добавлено в плейлист [${playlist.name}]")
            } else {
                _showToastLiveData.postValue("Трек уже добавлен в плейлист [${playlist.name}]")
            }
        }
    }

    fun checkFavoriteStatus(trackId: Long) {
        viewModelScope.launch {
            currentIsFavorite = favoritesInteractor.isFavorite(trackId)
            emitCombinedState()
        }
    }

    fun onFavoriteClicked(track: Track) {
        viewModelScope.launch {
            if (currentIsFavorite) {
                favoritesInteractor.removeTrack(track)
                currentIsFavorite = false
            } else {
                favoritesInteractor.addTrack(track)
                currentIsFavorite = true
            }
            emitCombinedState()
        }
    }

    fun playbackControl() {
        when (lastServiceState) {
            is PlayerScreenState.Playing -> audioPlayerControl?.pausePlayer()
            is PlayerScreenState.Prepared,
            is PlayerScreenState.Paused -> audioPlayerControl?.startPlayer()
            is PlayerScreenState.Default -> emitCombinedState()
        }
    }

    fun onAppBackgrounded() {
        audioPlayerControl?.showNotification()
    }

    fun onAppForegrounded() {
        audioPlayerControl?.hideNotification()
    }

    private fun emitCombinedState() {
        _playerScreenState.value = when (val state = lastServiceState) {
            is PlayerScreenState.Default -> PlayerScreenState.Default(currentIsFavorite)
            is PlayerScreenState.Prepared -> PlayerScreenState.Prepared(currentIsFavorite)
            is PlayerScreenState.Playing -> PlayerScreenState.Playing(state.progress, currentIsFavorite)
            is PlayerScreenState.Paused -> PlayerScreenState.Paused(state.progress, currentIsFavorite)
        }
    }

    override fun onCleared() {
        super.onCleared()
        removeAudioPlayerControl()
    }
}