package br.com.streamingtv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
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
import java.util.Locale

/**
 * Player nativo Neon Play: vídeo em tela cheia com controles próprios,
 * compatíveis com controle remoto e ocultação automática.
 */
class PlayerActivity : Activity() {
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var channelItems = JSONArray()
    private var channelIndex = -1
    private var titleView: TextView? = null
    private var controlsPanel: LinearLayout? = null
    private var playButton: TextView? = null
    private var seekBar: SeekBar? = null
    private var controlsVisible = true
    private val handler = Handler(Looper.getMainLooper())
    private val hideControls = Runnable { if (player?.isPlaying == true) setControlsVisible(false) }
    private val updateProgress = object : Runnable {
        override fun run() {
            val exo = player
            val bar = seekBar
            if (exo != null && bar != null) {
                val duration = exo.duration.coerceAtLeast(0L)
                bar.max = 1000
                if (!bar.isPressed && duration > 0) {
                    bar.progress = ((exo.currentPosition * 1000L) / duration).toInt().coerceIn(0, 1000)
                }
                titleView?.contentDescription = "${titleView?.text ?: "Reproduzindo"} — ${formatTime(exo.currentPosition)} / ${formatTime(duration)}"
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveMode()

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        channelItems = runCatching { JSONArray(intent.getStringExtra(EXTRA_CHANNELS).orEmpty()) }.getOrDefault(JSONArray())
        channelIndex = intent.getIntExtra(EXTRA_CHANNEL_INDEX, -1)
        if (url.isBlank() || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Toast.makeText(this, "Endereço de reprodução inválido.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val video = PlayerView(this).apply {
            useController = false
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            contentDescription = title
            setShutterBackgroundColor(Color.BLACK)
        }
        playerView = video
        root.addView(video, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val panel = buildControls(title)
        controlsPanel = panel
        root.addView(panel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ))
        root.setOnClickListener { toggleControls() }
        video.setOnClickListener { toggleControls() }
        setContentView(root)
        root.requestFocus()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android) StreamingTV/1.0")
            .setAllowCrossProtocolRedirects(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpFactory)
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        player = exo
        video.player = exo
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlayButton()
                if (isPlaying) scheduleHide() else {
                    handler.removeCallbacks(hideControls)
                    setControlsVisible(true)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updatePlayButton()
                if (playbackState == Player.STATE_READY && exo.playWhenReady) scheduleHide()
            }

            override fun onPlayerError(error: PlaybackException) {
                setControlsVisible(true)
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
        handler.post(updateProgress)
        scheduleHide()
    }

    private fun buildControls(title: String): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00101A2A, 0xEE071321.toInt(), 0xF5071321.toInt())
            )
            isFocusable = false
        }

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleView = TextView(this).apply {
            text = title.ifBlank { "Neon Play" }
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        heading.addView(titleView, LinearLayout.LayoutParams(0, dp(38), 1f))
        val close = controlButton("FECHAR") {
            finish()
        }
        heading.addView(close)
        panel.addView(heading)

        val progress = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(22, 139, 255))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(220, 236, 255))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x668DA6C4)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val duration = player?.duration ?: 0L
                        if (duration > 0) player?.seekTo(duration * value / 1000L)
                    }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {
                    handler.removeCallbacks(hideControls)
                    setControlsVisible(true)
                }
                override fun onStopTrackingTouch(bar: SeekBar?) { scheduleHide() }
            })
        }
        seekBar = progress
        if (channelItems.length() > 0) progress.visibility = View.GONE
        panel.addView(progress, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(34)
        ))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val rewind = controlButton("−10s") { seekBy(-10_000L) }
        val forward = controlButton("+10s") { seekBy(10_000L) }
        if (channelItems.length() > 0) {
            rewind.visibility = View.GONE
            forward.visibility = View.GONE
        }
        actions.addView(rewind)
        playButton = controlButton("Ⅱ  PAUSAR") { togglePlayback() }
        actions.addView(playButton)
        actions.addView(forward)
        panel.addView(actions)
        return panel
    }

    private fun controlButton(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(11), dp(15), dp(11))
            isFocusable = true
            isClickable = true
            background = GradientDrawable().apply {
                setColor(0xCC10243B.toInt())
                setStroke(dp(1), 0xFF168BFF.toInt())
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener {
                action()
                setControlsVisible(true)
                scheduleHide()
            }
            setOnFocusChangeListener { view, focused ->
                if (focused) view.background = GradientDrawable().apply {
                    setColor(0xFF183B60.toInt())
                    setStroke(dp(2), 0xFFDCEBFA.toInt())
                    cornerRadius = dp(10).toFloat()
                } else view.background = GradientDrawable().apply {
                    setColor(0xCC10243B.toInt())
                    setStroke(dp(1), 0xFF168BFF.toInt())
                    cornerRadius = dp(10).toFloat()
                }
            }
        }

    private fun togglePlayback() {
        val exo = player ?: return
        if (exo.isPlaying) exo.pause() else exo.play()
        updatePlayButton()
        setControlsVisible(true)
        if (exo.isPlaying) scheduleHide()
    }

    private fun updatePlayButton() {
        playButton?.text = if (player?.isPlaying == true) "Ⅱ  PAUSAR" else "▶  REPRODUZIR"
    }

    private fun seekBy(delta: Long) {
        val exo = player ?: return
        val duration = exo.duration
        val target = (exo.currentPosition + delta).coerceAtLeast(0L)
        exo.seekTo(if (duration > 0) target.coerceAtMost(duration) else target)
        setControlsVisible(true)
        scheduleHide()
    }

    private fun setControlsVisible(visible: Boolean) {
        val wasVisible = controlsVisible
        controlsVisible = visible
        controlsPanel?.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) {
            applyImmersiveMode()
            if (!wasVisible) playButton?.requestFocus()
        }
    }

    private fun toggleControls() {
        if (controlsVisible) {
            if (player?.isPlaying == true) setControlsVisible(false)
        } else {
            setControlsVisible(true)
            scheduleHide()
        }
    }

    private fun scheduleHide() {
        handler.removeCallbacks(hideControls)
        if (player?.isPlaying == true) handler.postDelayed(hideControls, 3000)
    }

    private fun formatTime(milliseconds: Long): String {
        if (milliseconds < 0) return "--:--"
        val total = milliseconds / 1000
        return String.format(Locale.getDefault(), "%02d:%02d", total / 60, total % 60)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun applyImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or
             View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
             View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
             View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
             View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    // Qualquer tecla acorda os controles. No ao vivo, cima/baixo também trocam de canal.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                finish()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && channelItems.length() > 0 && channelIndex >= 0) {
                switchChannel(channelIndex + 1)
                setControlsVisible(true)
                scheduleHide()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && channelItems.length() > 0 && channelIndex >= 0) {
                switchChannel(channelIndex - 1)
                setControlsVisible(true)
                scheduleHide()
                return true
            }
            val wasVisible = controlsVisible
            val controlsHaveFocus = controlsPanel?.findFocus() != null
            setControlsVisible(true)
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (wasVisible && !controlsHaveFocus && channelItems.length() == 0) {
                        seekBy(-10_000L)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (wasVisible && !controlsHaveFocus && channelItems.length() == 0) {
                        seekBy(10_000L)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                    if (!controlsHaveFocus || event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                        event.keyCode == KeyEvent.KEYCODE_SPACE) {
                        togglePlayback()
                        return true
                    }
                }
            }
            if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP && channelItems.length() > 0) {
                switchChannel(channelIndex + 1)
                scheduleHide()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN && channelItems.length() > 0) {
                switchChannel(channelIndex - 1)
                scheduleHide()
                return true
            }
            scheduleHide()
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
        titleView?.text = nextTitle
        player?.setMediaItem(MediaItem.fromUri(nextUrl))
        player?.prepare()
        player?.playWhenReady = true
        setControlsVisible(true)
        scheduleHide()
    }

    override fun onStop() {
        handler.removeCallbacks(hideControls)
        handler.removeCallbacks(updateProgress)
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
