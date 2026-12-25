package com.abuhaiba.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.abuhaiba.player.audio.AudioPlayerManager
import com.abuhaiba.player.data.PlayerRepository

class AbuHaibaPlayerApp : Application(), ImageLoaderFactory {

    lateinit var repository: PlayerRepository
        private set
    lateinit var audioPlayer: AudioPlayerManager
        private set

    override fun onCreate() {
        super.onCreate()
        repository = PlayerRepository(this)
        audioPlayer = AudioPlayerManager(
            context = this,
            initialEq = repository.settings.value.equalizer,
            onPersistEq = { eq -> repository.updateSettings { it.copy(equalizer = eq) } }
        )
    }

    override fun onTerminate() {
        audioPlayer.release()
        super.onTerminate()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }
}
