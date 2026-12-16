package com.practicum.playlistmaker.player.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.gson.Gson
import com.practicum.playlistmaker.R
import com.practicum.playlistmaker.databinding.FragmentAudioPlayerBinding
import com.practicum.playlistmaker.player.service.MusicService
import com.practicum.playlistmaker.search.domain.models.Track
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class AudioPlayerFragment : Fragment() {

    private var _binding: FragmentAudioPlayerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlayerViewModel by viewModel()

    private var isServiceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicServiceBinder
            viewModel.setAudioPlayerControl(binder.getService())
            isServiceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            viewModel.removeAudioPlayerControl()
            isServiceBound = false
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val trackTimeFormatter by lazy {
        SimpleDateFormat("mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAudioPlayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requestNotificationPermissionIfNeeded()

        val trackJson = arguments?.getString(TRACK_DATA_KEY)
        val track = Gson().fromJson(trackJson, Track::class.java)

        val navController = NavHostFragment.findNavController(this)

        binding.backButton.setNavigationOnClickListener {
            navController.navigateUp()
        }

        binding.tvTrackName.text = track.trackName
        binding.tvArtistName.text = track.artistName
        binding.tvTrackTimeValue.text = trackTimeFormatter.format(track.trackTimeMillis)
        binding.tvCollectionValue.text = track.collectionName ?: ""
        binding.tvReleaseDateValue.text = if (!track.releaseDate.isNullOrEmpty() && track.releaseDate.length >= 4) {
            track.releaseDate.substring(0, 4)
        } else {
            ""
        }
        binding.tvGenreValue.text = track.primaryGenreName
        binding.tvCountryValue.text = track.country

        val radiusPx = resources.getDimensionPixelSize(R.dimen.button_radius_search)
        Glide.with(this)
            .load(track.getCoverArtwork())
            .placeholder(R.drawable.placeholder)
            .transform(CenterCrop(), RoundedCorners(radiusPx))
            .into(binding.ivAlbumCover)

        viewModel.checkFavoriteStatus(track.trackId)

        binding.btnAddToFavorite.setOnClickListener {
            viewModel.onFavoriteClicked(track)
        }

        binding.btnPlay.setOnClickListener {
            viewModel.playbackControl()
        }

        val bottomSheetBehavior = BottomSheetBehavior.from<ConstraintLayout>(binding.bottomSheetPlaylists.root).apply {
            isHideable = true
            state = BottomSheetBehavior.STATE_HIDDEN
        }

        val playlistsAdapter = PlayerPlaylistsAdapter { clickedPlaylist ->
            viewModel.addTrackToPlaylist(clickedPlaylist, track)
        }

        binding.bottomSheetPlaylists.rvBottomSheetPlaylists.layoutManager = LinearLayoutManager(requireContext())
        binding.bottomSheetPlaylists.rvBottomSheetPlaylists.adapter = playlistsAdapter

        binding.btnAddToPlaylist.setOnClickListener {
            viewModel.observePlaylists()
            binding.bottomSheetPlaylists.root.post {
                bottomSheetBehavior.state = BottomSheetBehavior.STATE_HALF_EXPANDED
            }
        }

        binding.bottomSheetPlaylists.btnNewPlaylistBottomSheet.setOnClickListener {
            bottomSheetBehavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                        bottomSheetBehavior.removeBottomSheetCallback(this)
                        navController.navigate(
                            R.id.action_fragmentAudioPlayer_to_newPlaylistFragment
                        )
                    }
                }

                override fun onSlide(bottomSheet: View, slideOffset: Float) {}
            })

            bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
        }

        viewModel.playlistsLiveData.observe(viewLifecycleOwner) { playlists ->
            if (playlists != null) {
                playlistsAdapter.playlists = playlists
                playlistsAdapter.notifyDataSetChanged()
            }
        }

        viewModel.showToastLiveData.observe(viewLifecycleOwner) { message ->
            if (!message.isNullOrBlank()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                bottomSheetBehavior.state = BottomSheetBehavior.STATE_HIDDEN
            }
        }

        viewModel.playerScreenState.observe(viewLifecycleOwner) { state ->
            val updateFavoriteIcon = { isFavorite: Boolean ->
                val iconRes = if (isFavorite) R.drawable.ic_favorite2 else R.drawable.ic_favorite1
                binding.btnAddToFavorite.setImageResource(iconRes)
            }

            when (state) {
                is PlayerScreenState.Default -> {
                    binding.btnPlay.isEnabled = false
                    binding.btnPlay.setPlayingState(false)
                    binding.tvPlayTime.text = "00:00"
                    updateFavoriteIcon(state.isFavorite)
                }
                is PlayerScreenState.Prepared -> {
                    binding.btnPlay.isEnabled = true
                    binding.btnPlay.setPlayingState(false)
                    binding.tvPlayTime.text = "00:00"
                    updateFavoriteIcon(state.isFavorite)
                }
                is PlayerScreenState.Playing -> {
                    binding.btnPlay.isEnabled = true
                    binding.btnPlay.setPlayingState(true)
                    binding.tvPlayTime.text = state.progress
                    updateFavoriteIcon(state.isFavorite)
                }
                is PlayerScreenState.Paused -> {
                    binding.btnPlay.isEnabled = true
                    binding.btnPlay.setPlayingState(false)
                    binding.tvPlayTime.text = state.progress
                    updateFavoriteIcon(state.isFavorite)
                }
            }
        }

        bindMusicService(track)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!requireActivity().isChangingConfigurations && !isRemoving && !requireActivity().isFinishing) {
            if (hasNotificationPermission()) {
                viewModel.onAppBackgrounded()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        unbindMusicService()
        _binding = null
    }

    private fun bindMusicService(track: Track) {
        val intent = Intent(requireContext(), MusicService::class.java).apply {
            putExtra(MusicService.EXTRA_SONG_URL, track.previewUrl)
            putExtra(MusicService.EXTRA_ARTIST_NAME, track.artistName)
            putExtra(MusicService.EXTRA_TRACK_NAME, track.trackName)
        }
        requireContext().bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun unbindMusicService() {
        if (isServiceBound) {
            requireContext().unbindService(serviceConnection)
            viewModel.removeAudioPlayerControl()
            isServiceBound = false
        }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val TRACK_DATA_KEY = "track_data"
    }
}