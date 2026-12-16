package com.nova.tv

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    data class Channel(val name: String, val id: String, val extension: String)

    private val executor = Executors.newSingleThreadExecutor()
    private val channels = mutableListOf<Channel>()
    private var selected = 0
    private var player: ExoPlayer? = null
    private var server = ""
    private var username = ""
    private var password = ""
    private lateinit var root: LinearLayout

    private val bg = 0xFF080D18.toInt()
    private val blue = 0xFF168BFF.toInt()
    private val white = 0xFFFFFFFF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        showSplash()
    }

    private fun baseLayout(): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 24, 32, 24)
            setBackgroundColor(bg)
        }
        setContentView(root)
        return root
    }

    private fun label(text: String, size: Float = 20f): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(white)
            setPadding(12, 10, 12, 10)
        }

    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            setTextColor(white)
            setBackgroundColor(blue)
            setOnClickListener { action() }
        }

    private fun showSplash() {
        baseLayout()
        root.addView(label("NOVA", 38f))
        root.addView(label("Player para Android TV"))
        root.addView(button("Continuar") { showLogin() })
    }

    private fun showLogin(message: String = "Informe os dados da sua conta autorizada") {
        baseLayout()
        root.addView(label("NOVA • Conexão Xtream Codes", 25f))
        root.addView(label(message, 16f))

        val serverInput = EditText(this).apply {
            hint = "Endereço do servidor (HTTPS)"
            setSingleLine(true)
            setTextColor(white)
            setHintTextColor(0xFFAAAAAA.toInt())
        }
        val userInput = EditText(this).apply {
            hint = "Usuário"
            setSingleLine(true)
            setTextColor(white)
            setHintTextColor(0xFFAAAAAA.toInt())
        }
        val passInput = EditText(this).apply {
            hint = "Senha"
            setSingleLine(true)
            inputType = 129
            setTextColor(white)
            setHintTextColor(0xFFAAAAAA.toInt())
        }

        root.addView(serverInput)
        root.addView(userInput)
        root.addView(passInput)
        root.addView(button("Conectar") {
            server = serverInput.text.toString().trim().trimEnd('/')
            username = userInput.text.toString().trim()
            password = passInput.text.toString()
            if (!server.startsWith("https://") || username.isBlank() || password.isBlank()) {
                showLogin("Preencha os campos e use um endereço HTTPS válido.")
            } else {
                loadChannels()
            }
        })
    }

    private fun encoded(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun apiUrl(action: String = ""): String =
        "$server/player_api.php?username=${encoded(username)}&password=${encoded(password)}$action"

    private fun loadChannels() {
        baseLayout()
        root.addView(label("Conectando e carregando canais…"))
        root.addView(ProgressBar(this))

        executor.execute {
            try {
                val auth = getJson(apiUrl())
                val userInfo = auth.optJSONObject("user_info")
                if (userInfo == null || userInfo.optString("auth") != "1") {
                    throw Exception("Autenticação recusada. Verifique os dados da conta.")
                }

                val list = getJsonArray(apiUrl("&action=get_live_streams"))
                val loaded = mutableListOf<Channel>()
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val id = item.optString("stream_id")
                    if (id.isNotBlank() && id != "null") {
                        loaded.add(
                            Channel(
                                item.optString("name", "Canal"),
                                id,
                                item.optString("container_extension", "ts")
                            )
                        )
                    }
                }

                runOnUiThread {
                    channels.clear()
                    channels.addAll(loaded)
                    if (channels.isEmpty()) {
                        showLogin("A conta conectou, mas não retornou canais ao vivo.")
                    } else {
                        showHome()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showLogin("Falha ao conectar: ${e.message ?: "erro de rede ou resposta inválida"}")
                }
            }
        }
    }

    private fun getConnection(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")
        return connection
    }

    private fun getJson(url: String): JSONObject {
        val connection = getConnection(url)
        try {
            if (connection.responseCode !in 200..299) {
                throw Exception("Servidor respondeu HTTP ${connection.responseCode}")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun getJsonArray(url: String): JSONArray {
        val connection = getConnection(url)
        try {
            if (connection.responseCode !in 200..299) {
                throw Exception("Servidor respondeu HTTP ${connection.responseCode}")
            }
            return JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun showHome() {
        baseLayout()
        root.addView(label("NOVA", 32f))
        root.addView(label("Conteúdo disponível", 23f))
        root.addView(label("Canais ao vivo: ${channels.size} • Filmes: demonstração • Séries: demonstração"))
        root.addView(button("Abrir canais") { showChannels() })
        root.addView(button("Filmes — demonstração") { showDemo("Filmes") })
        root.addView(button("Séries — demonstração") { showDemo("Séries") })
    }

    private fun showDemo(section: String) {
        baseLayout()
        root.addView(label(section, 28f))
        root.addView(label("Esta área é demonstrativa. A listagem real ainda não foi implementada."))
        root.addView(button("Voltar ao início") { showHome() })
    }

    private fun showChannels() {
        baseLayout()
        root.gravity = Gravity.TOP
        root.addView(label("Canais ao vivo", 26f))
        val list = ListView(this).apply {
            setBackgroundColor(bg)
            isFocusable = true
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_list_item_1,
                channels.map { it.name }
            )
            setOnItemClickListener { _, _, position, _ -> play(position) }
        }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(button("Voltar ao início") { showHome() })
    }

    private fun streamUrl(channel: Channel): String =
        "$server/live/${encoded(username)}/${encoded(password)}/${channel.id}.${encoded(channel.extension)}"

    private fun play(index: Int) {
        if (channels.isEmpty()) return
        selected = ((index % channels.size) + channels.size) % channels.size
        val view = PlayerView(this)
        view.useController = true
        setContentView(view)

        player?.release()
        player = ExoPlayer.Builder(this).build().also { exo ->
            view.player = exo
            exo.setMediaItem(MediaItem.fromUri(streamUrl(channels[selected])))
            exo.prepare()
            exo.playWhenReady = true
        }

        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && player != null) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    play(selected - 1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    play(selected + 1)
                    return true
                }
                KeyEvent.KEYCODE_BACK -> {
                    player?.release()
                    player = null
                    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                    showChannels()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (player != null) {
            player?.release()
            player = null
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            showChannels()
        } else if (channels.isNotEmpty()) {
            showHome()
        } else {
            showLogin()
        }
    }

    override fun onDestroy() {
        player?.release()
        player = null
        password = ""
        executor.shutdownNow()
        super.onDestroy()
    }
}
