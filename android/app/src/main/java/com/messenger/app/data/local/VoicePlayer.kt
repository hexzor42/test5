package com.messenger.app.data.local

import android.content.Context
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class VoicePlayer(private val context: Context) {
    private var player: ExoPlayer? = null
    var playingUrl: String? = null
        private set

    fun toggle(url: String, onDone: () -> Unit = {}) {
        if (playingUrl == url) { stop(); onDone(); return }
        stop()
        try {
            val exo = ExoPlayer.Builder(context).build().also { player = it }
            exo.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) { stop(); onDone() }
                }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    Toast.makeText(context, "Ошибка воспроизведения: ${error.message}", Toast.LENGTH_SHORT).show()
                    stop(); onDone()
                }
            })
            val item = MediaItem.Builder().setUri(url).setMimeType(androidx.media3.common.MimeTypes.AUDIO_MP4).build()
            exo.setMediaItem(item)
            exo.prepare()
            exo.play()
            playingUrl = url
        } catch (e: Exception) {
            Toast.makeText(context, "Не удалось: ${e.message}", Toast.LENGTH_SHORT).show()
            stop(); onDone()
        }
    }

    fun stop() {
        try { player?.stop(); player?.release() } catch (_: Exception) {}
        player = null; playingUrl = null
    }
    fun isPlaying(url: String) = playingUrl == url
    fun release() { stop() }
}
