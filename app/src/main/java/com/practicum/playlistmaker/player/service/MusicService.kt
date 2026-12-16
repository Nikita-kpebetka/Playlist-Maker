package com.practicum.playlistmaker.player.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.practicum.playlistmaker.R
import com.practicum.playlistmaker.player.ui.PlayerScreenState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class MusicService : Service(), AudioPlayerControl {

    private val binder = MusicServiceBinder()
    private var mediaPlayer: MediaPlayer? = null
    private var timerJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var songUrl: String = ""
    private var artistName: String = ""
    private var trackName: String = ""

    private val _playerState = MutableStateFlow<PlayerScreenState>(PlayerScreenState.Default(false))
    override fun getPlayerState(): StateFlow<PlayerScreenState> = _playerState.asStateFlow()

    private val trackTimeFormatter by lazy {
        SimpleDateFormat("mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    inner class MusicServiceBinder : Binder() {
        fun getService(): AudioPlayerControl = this@MusicService
    }

    override fun onCreate() {
        super.onCreate()
        mediaPlayer = MediaPlayer()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder {
        songUrl = intent?.getStringExtra(EXTRA_SONG_URL).orEmpty()
        artistName = intent?.getStringExtra(EXTRA_ARTIST_NAME).orEmpty()
        trackName = intent?.getStringExtra(EXTRA_TRACK_NAME).orEmpty()

        initMediaPlayer()
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        hideNotification()
        releasePlayer()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        hideNotification()
        releasePlayer()
    }

    private fun initMediaPlayer() {
        if (songUrl.isEmpty()) {
            _playerState.value = PlayerScreenState.Default(false)
            return
        }

        try {
            mediaPlayer?.apply {
                reset()
                setDataSource(songUrl)
                prepareAsync()
                setOnPreparedListener {
                    _playerState.value = PlayerScreenState.Prepared(false)
                }
                setOnCompletionListener {
                    stopTimer()
                    hideNotification()
                    _playerState.value = PlayerScreenState.Prepared(false)
                }
            }
        } catch (e: Exception) {
            _playerState.value = PlayerScreenState.Default(false)
        }
    }

    override fun startPlayer() {
        try {
            mediaPlayer?.start()
            _playerState.value = PlayerScreenState.Playing(getCurrentPositionFormatted(), false)
            startTimer()
        } catch (e: Exception) {
        }
    }

    override fun pausePlayer() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
                stopTimer()
                hideNotification()
                _playerState.value = PlayerScreenState.Paused(getCurrentPositionFormatted(), false)
            }
        } catch (e: Exception) {
        }
    }

    override fun showNotification() {
        if (mediaPlayer?.isPlaying == true) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                createServiceNotification(),
                getForegroundServiceTypeConstant()
            )
        }
    }

    override fun hideNotification() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (mediaPlayer?.isPlaying == true) {
                _playerState.value = PlayerScreenState.Playing(getCurrentPositionFormatted(), false)
                delay(TIMER_UPDATE_DELAY)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun getCurrentPositionFormatted(): String {
        val pos = mediaPlayer?.currentPosition ?: 0
        return trackTimeFormatter.format(pos)
    }

    private fun releasePlayer() {
        stopTimer()
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (e: Exception) {
        } finally {
            mediaPlayer = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Playlist Maker Player",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createServiceNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Playlist Maker")
            .setContentText("$artistName - $trackName")
            .setSmallIcon(R.drawable.ic_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun getForegroundServiceTypeConstant(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
    }

    companion object {
        const val EXTRA_SONG_URL = "song_url"
        const val EXTRA_ARTIST_NAME = "artist_name"
        const val EXTRA_TRACK_NAME = "track_name"
        private const val CHANNEL_ID = "music_service_channel"
        private const val NOTIFICATION_ID = 1001
        private const val TIMER_UPDATE_DELAY = 300L
    }
}