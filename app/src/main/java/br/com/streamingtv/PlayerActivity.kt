package br.com.streamingtv

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.ui.PlayerView
import org.json.JSONArray

/**
 * Reprodução nativa: WebView não decodifica de forma confiável MPEG-TS/HLS.
 * O Media3/ExoPlayer trata os formatos usados pelos servidores Xtream Codes.
 */
class PlayerActivity : Activity() {
    private var player: ExoPlayer? = null
    private var channelItems = JSONArray()
    private var channelIndex = -1
    private var channelTitleView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or
             View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
             View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        channelItems = runCatching {
            JSONArray(intent.getStringExtra(EXTRA_CHANNELS).orEmpty())
        }.getOrDefault(JSONArray())
        channelIndex = intent.getIntExtra(EXTRA_CHANNEL_INDEX, -1)
        if (url.isBlank() || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Toast.makeText(this, "Endereço de reprodução inválido.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            contentDescription = title
        }
        root.addView(playerView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val titleView = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(20, 14, 20, 14)
            setBackgroundColor(0x99000000.toInt())
        }
        channelTitleView = titleView
        root.addView(titleView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        setContentView(root)

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android) StreamingTV/1.0")
            .setAllowCrossProtocolRedirects(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpFactory)
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        player = exo
        playerView.player = exo
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(
                    this@PlayerActivity,
                    "Não foi possível reproduzir este conteúdo. Verifique o formato ou o acesso do servidor.",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        exo.playWhenReady = true
    }

    // Em TV ao vivo, setas ↑/↓ e CH+/CH- trocam de canal sem sair do player.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && channelItems.length() > 0 && channelIndex >= 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                    switchChannel(channelIndex - 1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    switchChannel(channelIndex + 1)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun switchChannel(nextIndex: Int) {
        if (nextIndex !in 0 until channelItems.length()) return
        val item = channelItems.optJSONObject(nextIndex) ?: return
        val nextUrl = item.optString("url").trim()
        if (!(nextUrl.startsWith("http://") || nextUrl.startsWith("https://"))) return
        val nextTitle = item.optString("name", "Canal").ifBlank { "Canal" }
        channelIndex = nextIndex
        channelTitleView?.text = nextTitle
        player?.setMediaItem(MediaItem.fromUri(nextUrl))
        player?.prepare()
        player?.playWhenReady = true
    }

    override fun onStop() {
        player?.release()
        player = null
        super.onStop()
    }

    companion object {
        const val EXTRA_URL = "stream_url"
        const val EXTRA_TITLE = "stream_title"
        const val EXTRA_CHANNELS = "live_channels_json"
        const val EXTRA_CHANNEL_INDEX = "live_channel_index"
    }
}
