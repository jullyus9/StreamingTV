package br.com.streamingtv

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import org.json.JSONArray

class NativePlayerActivity : Activity() {
    companion object {
        const val EXTRA_URL = "stream_url"
        const val EXTRA_TITLE = "stream_title"
        const val EXTRA_PLAYLIST = "stream_playlist"
        const val EXTRA_INDEX = "stream_index"
    }
    private var exo: ExoPlayer? = null
    private var channels = JSONArray()
    private var channelIndex = -1
    private lateinit var title: TextView

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        immersive()
        channelIndex = intent.getIntExtra(EXTRA_INDEX, -1)
        channels = runCatching { JSONArray(intent.getStringExtra(EXTRA_PLAYLIST) ?: "[]") }.getOrDefault(JSONArray())
        val root = FrameLayout(this)
        val playerView = PlayerView(this).apply {
            useController = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        }
        root.addView(playerView, FrameLayout.LayoutParams(-1, -1))
        title = TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 15f
            setPadding(20, 14, 20, 14)
            setBackgroundColor(0x99000000.toInt())
            text = intent.getStringExtra(EXTRA_TITLE) ?: "Neon Play"
        }
        root.addView(title, FrameLayout.LayoutParams(-1, -2, android.view.Gravity.TOP))
        setContentView(root)
        exo = ExoPlayer.Builder(this).build().also { engine ->
            playerView.player = engine
            engine.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    title.text = "Não foi possível reproduzir: ${error.errorCodeName}"
                }
            })
            play(intent.getStringExtra(EXTRA_URL).orEmpty(), title.text.toString())
        }
    }
    private fun play(url: String, channelName: String) {
        if (url.isBlank()) { title.text = "Endereço de reprodução indisponível"; return }
        title.text = channelName
        exo?.apply {
            stop()
            clearMediaItems()
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    private fun changeChannel(delta: Int): Boolean {
        if (channels.length() == 0) return false
        val next = channelIndex + delta
        if (next !in 0 until channels.length()) return false
        val item = channels.optJSONObject(next) ?: return false
        val url = item.optString("url")
        if (url.isBlank()) return false
        channelIndex = next
        play(url, item.optString("name", "Canal"))
        return true
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && changeChannel(-1)) return true
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && changeChannel(1)) return true
        }
        return super.dispatchKeyEvent(event)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }
    override fun onStop() { super.onStop(); exo?.pause() }
    override fun onDestroy() { exo?.release(); exo = null; super.onDestroy() }
}
