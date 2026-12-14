package com.example.tetris.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.tetris.R
import com.example.tetris.model.AppTheme

class SoundManager(context: Context) {
    private val appContext = context.applicationContext

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var bgmPlayer: MediaPlayer? = null
    private var currentBgmTheme: AppTheme? = null
    private var volume: Float = 1.0f
    private var isGameOverLoaded: Boolean = false
    private var isReleased: Boolean = false

    private val soundGameOver: Int

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == soundGameOver) {
                isGameOverLoaded = true
            }
        }
        soundGameOver = soundPool.load(appContext, R.raw.snd_gameover, 1)
    }

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
        runCatching { bgmPlayer?.setVolume(volume, volume) }
    }

    fun playGameOver() {
        if (isReleased || !isGameOverLoaded || soundGameOver == 0) return
        soundPool.play(soundGameOver, volume, volume, 1, 0, 1f)
    }

    fun playBackgroundMusic(theme: AppTheme) {
        if (isReleased) return
        if (currentBgmTheme == theme && runCatching { bgmPlayer?.isPlaying == true }.getOrDefault(false)) {
            return
        }

        releaseBgmPlayer()
        currentBgmTheme = theme

        val bgmRes = when (theme) {
            AppTheme.NYANCAT -> R.raw.snd_nyancat
            AppTheme.RETRO -> R.raw.snd_bgm_retro
            AppTheme.MINIMAL -> R.raw.snd_minimal
            AppTheme.NEON -> R.raw.snd_bgm_neon
            AppTheme.CLASSIC -> R.raw.snd_bgm_classic
        }

        bgmPlayer = runCatching {
            MediaPlayer.create(appContext, bgmRes)?.apply {
                isLooping = true
                setVolume(volume, volume)
                start()
            }
        }.getOrNull()
    }

    fun pauseBackgroundMusic() {
        if (isReleased) return
        runCatching {
            val player = bgmPlayer ?: return
            if (player.isPlaying) {
                player.pause()
            }
        }
    }

    fun resumeBackgroundMusic(theme: AppTheme) {
        if (isReleased) return
        val player = bgmPlayer
        if (currentBgmTheme != theme || player == null) {
            playBackgroundMusic(theme)
        } else {
            runCatching {
                if (!player.isPlaying) {
                    player.setVolume(volume, volume)
                    player.start()
                }
            }.onFailure {
                playBackgroundMusic(theme)
            }
        }
    }

    fun stopBackgroundMusic() {
        releaseBgmPlayer()
        currentBgmTheme = null
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        stopBackgroundMusic()
        runCatching { soundPool.release() }
    }

    private fun releaseBgmPlayer() {
        val player = bgmPlayer ?: return
        bgmPlayer = null
        runCatching {
            if (player.isPlaying) {
                player.stop()
            }
        }
        runCatching { player.release() }
    }

    private companion object {
        const val MAX_STREAMS = 5
    }
}
