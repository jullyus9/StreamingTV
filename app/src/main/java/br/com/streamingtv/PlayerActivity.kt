package br.com.streamingtv

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import org.json.JSONArray
import java.util.Locale

/**
 * Player nativo Neon Play 1.1: reprodução Media3, interface premium azul/preta,
 * controles acessíveis por toque e controle remoto, troca rápida de canais.
 */
class PlayerActivity : Activity() {
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var channels = JSONArray()
    private var channelIndex = -1
    private var currentUrl = ""
    private var currentTitle = "Neon Play"
    private var titleView: TextView? = null
    private var statusView: TextView? = null
    private var playButton: TextView? = null
    private var seekBar: SeekBar? = null
    private var controlsPanel: LinearLayout? = null
    private var channelPanel: LinearLayout? = null
    private var errorPanel: LinearLayout? = null
    private var controlsVisible = true
    private var channelPanelVisible = false
    private var isLive = false
    private var resizeMode = 0
    private val handler = Handler(Looper.getMainLooper())
    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val hideControls = Runnable {
        if (player?.isPlaying == true && !channelPanelVisible) setControlsVisible(false)
    }
    private val updateProgress = object : Runnable {
        override fun run() {
            val exo = player
            val bar = seekBar
            if (exo != null && bar != null && !isLive) {
                val duration = exo.duration.coerceAtLeast(0L)
                if (duration > 0 && !bar.isPressed) {
                    bar.progress = (exo.currentPosition * 1000L / duration).toInt().coerceIn(0, 1000)
                }
                statusView?.text = "${formatTime(exo.currentPosition)} / ${formatTime(duration)}"
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        currentUrl = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
        currentTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Neon Play" }
        channels = runCatching { JSONArray(intent.getStringExtra(EXTRA_CHANNELS).orEmpty()) }
            .getOrDefault(JSONArray())
        channelIndex = intent.getIntExtra(EXTRA_CHANNEL_INDEX, -1)
        isLive = channels.length() > 0

        if (!isValidUrl(currentUrl)) {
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
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setShutterBackgroundColor(Color.BLACK)
            contentDescription = currentTitle
        }
        playerView = video
        root.addView(video, FrameLayout.LayoutParams(-1, -1))

        val top = buildTopBar()
        root.addView(top, FrameLayout.LayoutParams(-1, dp(76), Gravity.TOP))
        val bottom = buildControls()
        controlsPanel = bottom
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        channelPanel = buildChannelPanel()
        root.addView(channelPanel, FrameLayout.LayoutParams(dp(360), -1, Gravity.END))
        channelPanel?.visibility = View.GONE

        errorPanel = buildErrorPanel()
        root.addView(errorPanel, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        errorPanel?.visibility = View.GONE

        root.setOnClickListener { toggleControls() }
        video.setOnClickListener { toggleControls() }
        setContentView(root)
        root.requestFocus()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android  TV) AppleWebKit/537.36 NeonPlay/1.1")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
        val mediaSourceFactory = DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory)
        val exo = ExoPlayer.Builder(this).setMediaSourceFactory(mediaSourceFactory).build()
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

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> statusView?.text = "CARREGANDO TRANSMISSÃO…"
                    Player.STATE_READY -> {
                        errorPanel?.visibility = View.GONE
                        statusView?.text = if (isLive) "AO VIVO" else "PRONTO PARA ASSISTIR"
                        if (exo.playWhenReady) scheduleHide()
                    }
                    Player.STATE_ENDED -> setControlsVisible(true)
                }
                updatePlayButton()
            }

            override fun onPlayerError(error: PlaybackException) {
                handler.removeCallbacks(hideControls)
                setControlsVisible(true)
                errorPanel?.visibility = View.VISIBLE
                statusView?.text = "FALHA NA REPRODUÇÃO"
            }
        })

        startPlayback(currentUrl)
        handler.post(updateProgress)
        scheduleHide()
    }

    private fun buildTopBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(8))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xE908101C.toInt(), 0x0008101C)
            )
        }
        val brand = TextView(this).apply {
            text = "NEON"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        val brandAccent = TextView(this).apply {
            text = " PLAY"
            setTextColor(Color.rgb(22, 139, 255))
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        val brandWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(brand)
            addView(brandAccent)
        }
        bar.addView(brandWrap)
        val liveBadge = TextView(this).apply {
            text = if (isLive) "  ● AO VIVO  " else "  VÍDEO  "
            setTextColor(Color.WHITE)
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), dp(6), dp(9), dp(6))
            background = rounded(if (isLive) 0xFFD92745.toInt() else 0xFF1268B8.toInt(), 30)
        }
        val badgeParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(16) }
        bar.addView(liveBadge, badgeParams)
        titleView = TextView(this).apply {
            text = currentTitle
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(titleView, LinearLayout.LayoutParams(0, -1, 1f).apply {
            leftMargin = dp(18); rightMargin = dp(12)
        })
        val close = actionButton("✕", "Fechar player") { finish() }
        bar.addView(close)
        return bar
    }

    private fun buildControls(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(14), dp(24), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00101828, 0xF20A1422.toInt(), 0xFF07111D.toInt())
            )
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = TextView(this).apply {
            text = currentTitle
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        info.addView(heading, LinearLayout.LayoutParams(0, dp(32), 1f))
        statusView = TextView(this).apply {
            text = if (isLive) "AO VIVO" else "PRONTO PARA ASSISTIR"
            setTextColor(0xFF8FC7FF.toInt())
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
        }
        info.addView(statusView)
        panel.addView(info)

        seekBar = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF168BFF.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x668DA6C4)
            visibility = if (isLive) View.GONE else View.VISIBLE
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val duration = player?.duration ?: 0L
                        if (duration > 0) player?.seekTo(duration * value / 1000L)
                    }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {
                    handler.removeCallbacks(hideControls)
                }
                override fun onStopTrackingTouch(bar: SeekBar?) { scheduleHide() }
            })
        }
        panel.addView(seekBar, LinearLayout.LayoutParams(-1, dp(38)))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        if (isLive) {
            actions.addView(actionButton("❮", "Canal anterior") { switchChannel(channelIndex - 1) })
            actions.addView(actionButton("CANAIS", "Abrir lista de canais") { toggleChannelPanel() })
            playButton = actionButton("Ⅱ", "Pausar ou reproduzir") { togglePlayback() }
            actions.addView(playButton)
            actions.addView(actionButton("VOLUME −", "Diminuir volume") { changeVolume(-1) })
            actions.addView(actionButton("VOLUME +", "Aumentar volume") { changeVolume(1) })
            actions.addView(actionButton("❯", "Próximo canal") { switchChannel(channelIndex + 1) })
        } else {
            actions.addView(actionButton("−10s", "Voltar dez segundos") { seekBy(-10_000L) })
            playButton = actionButton("Ⅱ  PAUSAR", "Pausar ou reproduzir") { togglePlayback() }
            actions.addView(playButton)
            actions.addView(actionButton("+10s", "Avançar dez segundos") { seekBy(10_000L) })
            actions.addView(actionButton("TELA", "Alternar enquadramento") { toggleResizeMode() })
        }
        actions.addView(actionButton("SAIR", "Fechar player") { finish() })
        panel.addView(actions)
        return panel
    }

    private fun buildChannelPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(20))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xF20A1422.toInt(), 0xFF08111D.toInt())
            ).apply { setStroke(dp(1), 0xFF1C5A91.toInt()) }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = "CANAIS"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(label, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(actionButton("FECHAR", "Fechar lista de canais") { toggleChannelPanel(false) })
        panel.addView(header)
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (i in 0 until channels.length()) {
            val item = channels.optJSONObject(i) ?: continue
            val name = item.optString("name", "Canal ${i + 1}").ifBlank { "Canal ${i + 1}" }
            val row = TextView(this).apply {
                text = (if (i == channelIndex) "●  " else "    ") + name
                setTextColor(if (i == channelIndex) 0xFF75BCFF.toInt() else Color.WHITE)
                textSize = 14f
                typeface = if (i == channelIndex) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(10), dp(12))
                background = rounded(if (i == channelIndex) 0xFF12365A.toInt() else 0xFF111E2C.toInt(), 9)
                isFocusable = true
                isClickable = true
                setOnClickListener { switchChannel(i); toggleChannelPanel(false) }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(6) })
        }
        scroll.addView(list)
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return panel
    }

    private fun buildErrorPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            background = rounded(0xF20A1422.toInt(), 18).apply { setStroke(dp(1), 0xFF235B8D.toInt()) }
        }
        val title = TextView(this).apply {
            text = "NÃO FOI POSSÍVEL REPRODUZIR"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val message = TextView(this).apply {
            text = "Verifique sua conexão e tente novamente."
            setTextColor(0xFFB8C9DA.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(18))
        }
        panel.addView(title)
        panel.addView(message)
        panel.addView(actionButton("TENTAR NOVAMENTE", "Tentar reproduzir novamente") {
            errorPanel?.visibility = View.GONE
            startPlayback(currentUrl)
        })
        return panel
    }

    private fun actionButton(label: String, description: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            contentDescription = description
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(11), dp(15), dp(11))
            minHeight = dp(44)
            isFocusable = true
            isClickable = true
            background = rounded(0xCC10243B.toInt(), 10).apply {
                setStroke(dp(1), 0xFF168BFF.toInt())
            }
            setOnClickListener {
                action()
                if (channelPanelVisible) return@setOnClickListener
                setControlsVisible(true)
                scheduleHide()
            }
            setOnFocusChangeListener { view, focused ->
                view.background = rounded(
                    if (focused) 0xFF174B78.toInt() else 0xCC10243B.toInt(), 10
                ).apply { setStroke(dp(if (focused) 2 else 1), if (focused) Color.WHITE else 0xFF168BFF.toInt()) }
            }
        }.also { button ->
            val params = button.layoutParams
            if (params is LinearLayout.LayoutParams) params.marginStart = dp(6)
        }

    private fun startPlayback(url: String) {
        val exo = player ?: return
        if (!isValidUrl(url)) return
        currentUrl = url
        errorPanel?.visibility = View.GONE
        statusView?.text = "CONECTANDO…"
        val itemBuilder = MediaItem.Builder().setUri(url)
        if (url.substringBefore('?').lowercase(Locale.ROOT).endsWith(".m3u8")) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        exo.setMediaItem(itemBuilder.build())
        exo.prepare()
        exo.playWhenReady = true
        updatePlayButton()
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

    private fun switchChannel(index: Int) {
        if (index !in 0 until channels.length()) return
        val item = channels.optJSONObject(index) ?: return
        val url = item.optString("url").trim()
        if (!isValidUrl(url)) return
        channelIndex = index
        currentTitle = item.optString("name", "Canal").ifBlank { "Canal" }
        titleView?.text = currentTitle
        startPlayback(url)
        refreshChannelPanel()
        setControlsVisible(true)
        scheduleHide()
    }

    private fun refreshChannelPanel() {
        val root = playerView?.parent as? FrameLayout ?: return
        channelPanel?.let { root.removeView(it) }
        channelPanel = buildChannelPanel()
        root.addView(channelPanel, FrameLayout.LayoutParams(dp(360), -1, Gravity.END))
        channelPanel?.visibility = if (channelPanelVisible) View.VISIBLE else View.GONE
    }

    private fun toggleChannelPanel(show: Boolean = !channelPanelVisible) {
        if (!isLive) return
        channelPanelVisible = show
        channelPanel?.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            handler.removeCallbacks(hideControls)
            setControlsVisible(true)
            channelPanel?.let { findFirstFocusable(it)?.requestFocus() }
        } else {
            playerView?.requestFocus()
            scheduleHide()
        }
    }

    private fun findFirstFocusable(view: View): View? {
        if (view.isFocusable) return view
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) findFirstFocusable(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun changeVolume(delta: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (current + delta).coerceIn(0, max), 0)
    }

    private fun toggleResizeMode() {
        resizeMode = (resizeMode + 1) % 3
        playerView?.resizeMode = when (resizeMode) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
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
        controlsVisible = visible
        controlsPanel?.visibility = if (visible) View.VISIBLE else View.GONE
        val top = (playerView?.parent as? FrameLayout)?.getChildAt(1)
        top?.visibility = if (visible) View.VISIBLE else View.GONE
        applyImmersiveMode()
    }

    private fun toggleControls() {
        if (channelPanelVisible) {
            toggleChannelPanel(false)
            return
        }
        setControlsVisible(!controlsVisible)
        if (controlsVisible) scheduleHide() else handler.removeCallbacks(hideControls)
    }

    private fun scheduleHide() {
        handler.removeCallbacks(hideControls)
        if (player?.isPlaying == true && !channelPanelVisible) handler.postDelayed(hideControls, 5000)
    }

    private fun formatTime(ms: Long): String {
        if (ms < 0) return "--:--"
        val seconds = ms / 1000
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
    }

    private fun isValidUrl(url: String) = url.startsWith("http://") || url.startsWith("https://")

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun applyImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                if (channelPanelVisible) toggleChannelPanel(false) else finish()
                return true
            }
            if (channelPanelVisible) {
                if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    toggleChannelPanel(false)
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                    if (isLive) { switchChannel(channelIndex + 1); return true }
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    if (isLive) { switchChannel(channelIndex - 1); return true }
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (isLive) toggleChannelPanel(true)
                    else if (controlsVisible) seekBy(-10_000L)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (!isLive && controlsVisible) seekBy(10_000L)
                    else if (isLive) toggleChannelPanel(true)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                    if (controlsPanel?.findFocus() == null ||
                        event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                        event.keyCode == KeyEvent.KEYCODE_SPACE) {
                        togglePlayback()
                        return true
                    }
                }
            }
            if (!controlsVisible) setControlsVisible(true)
            scheduleHide()
        }
        return super.dispatchKeyEvent(event)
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
