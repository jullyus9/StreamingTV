
package br.com.streamingtv

import android.app.Activity
import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStreamReader
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var rootLayout: FrameLayout
    private lateinit var nativePlayerView: PlayerView
    private var exoPlayer: ExoPlayer? = null
    private var activeContentKey = ""
    private var activeIsLive = false
    private var playbackRetryCount = 0
    private val playbackPrefs by lazy { getSharedPreferences("neon_playback_progress", MODE_PRIVATE) }
    private val playbackHandler = Handler(Looper.getMainLooper())
    private val progressSaver = object : Runnable {
        override fun run() {
            saveCurrentPlaybackPosition()
            if (exoPlayer?.isPlaying == true) playbackHandler.postDelayed(this, 5000)
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val connectionWorker = Executors.newFixedThreadPool(4)
    private val connectionAttemptGeneration = AtomicLong(0)
    private val credentialPrefs by lazy { getSharedPreferences("neonplay_secure_credentials", MODE_PRIVATE) }
    private val credentialKeyAlias = "neonplay_server_credentials_v1"

    private fun getOrCreateCredentialKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(credentialKeyAlias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                credentialKeyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun saveCredentialsSecurely(server: String, username: String, password: String) {
        val json = JSONObject().put("server", server).put("user", username).put("password", password).toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateCredentialKey())
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val payload = cipher.iv + encrypted
        credentialPrefs.edit().putString("credentials", Base64.encodeToString(payload, Base64.NO_WRAP)).apply()
    }

    private fun readCredentialsSecurely(): JSONObject? {
        return runCatching {
            val encoded = credentialPrefs.getString("credentials", null) ?: return null
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            if (payload.size <= 12) return null
            val iv = payload.copyOfRange(0, 12)
            val encrypted = payload.copyOfRange(12, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateCredentialKey(), GCMParameterSpec(128, iv))
            JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
        }.getOrNull()
    }

    @OptIn(UnstableApi::class)
    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or
             View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
             View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.rgb(5, 9, 13)))
        window.decorView.setBackgroundColor(android.graphics.Color.rgb(5, 9, 13))
        webView = WebView(this)
        webView.setBackgroundColor(android.graphics.Color.rgb(5, 9, 13))

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = false
        webView.settings.mediaPlaybackRequiresUserGesture = false

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()

        webView.addJavascriptInterface(PlaylistBridge(), "StreamingBridge")
        rootLayout = FrameLayout(this)
        rootLayout.addView(webView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        nativePlayerView = PlayerView(this).apply {
            visibility = View.GONE
            useController = true
            controllerAutoShow = true
            controllerHideOnTouch = true
            setControllerShowTimeoutMs(6000)
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        rootLayout.addView(nativePlayerView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(rootLayout)
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class PlaylistBridge {

        @JavascriptInterface
        fun getSavedXtreamCredentials(): String {
            return readCredentialsSecurely()?.toString() ?: "{}"
        }
        @JavascriptInterface
        fun getPlaybackPosition(contentKey: String): Long = if (contentKey.isBlank()) 0L else playbackPrefs.getLong(contentKey, 0L)
        @JavascriptInterface
        fun playNativeMedia(url: String, title: String, contentKey: String, isLive: Boolean, resumePositionMs: Long) {
            runOnUiThread { startNativePlayback(url, title, contentKey, isLive, resumePositionMs) }
        }
        @JavascriptInterface
        fun closeNativePlayer() { runOnUiThread { closeNativePlayback() } }

        @JavascriptInterface
        fun loadPlaylist(address: String) {

            val parsed = runCatching { URL(address) }.getOrNull()

            if (parsed == null ||
                (parsed.protocol != "http" && parsed.protocol != "https")) {
                notifyPage(
                    false,
                    "Informe um endereço HTTP ou HTTPS válido.",
                    JSONArray()
                )
                return
            }

            worker.execute {
                var connection: HttpURLConnection? = null

                try {
                    val activeConnection =
                        parsed.openConnection() as HttpURLConnection

                    connection = activeConnection

                    activeConnection.connectTimeout = 30000
                    activeConnection.readTimeout = 90000
                    activeConnection.requestMethod = "GET"
                    activeConnection.setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android) StreamingTV/1.0"
                    )
                    activeConnection.setRequestProperty(
                        "Accept",
                        "audio/mpeg, audio/x-mpegurl, application/vnd.apple.mpegurl, */*"
                    )
                    activeConnection.instanceFollowRedirects = true

                    val status = activeConnection.responseCode

                    if (status !in 200..299) {
                        throw IllegalStateException(
                            "O servidor respondeu HTTP $status."
                        )
                    }

                    val body = activeConnection.inputStream
                        .bufferedReader(Charsets.UTF_8)
                        .use { reader ->
                            val out = StringBuilder()
                            val buffer = CharArray(8192)

                            while (true) {
                                val count = reader.read(buffer)
                                if (count < 0) break

                                out.append(buffer, 0, count)

                                // Não impor limite artificial de 20 MB à lista do servidor.
                                // A leitura continua em blocos para evitar carregar o fluxo de uma só vez.
                            }

                            out.toString()
                        }

                    val items = parseM3u(body)

                    if (items.length() == 0) {
                        throw IllegalStateException(
                            "Nenhum canal encontrado. Confira a lista M3U."
                        )
                    }

                    notifyPage(
                        true,
                        "${items.length()} canais carregados.",
                        items
                    )

                } catch (e: Exception) {

                    notifyPage(
                        false,
                        e.message ?: "Não foi possível carregar a lista.",
                        JSONArray()
                    )

                } finally {
                    connection?.disconnect()
                }
            }
        }
    @Volatile private var xtreamBase: String = ""
    @Volatile private var xtreamUsername: String = ""
    @Volatile private var xtreamPassword: String = ""

    @JavascriptInterface
    fun cancelXtreamConnection() {
        connectionAttemptGeneration.incrementAndGet()
    }

    @JavascriptInterface
    fun connectXtream(serverInput: String, username: String, password: String) {
        val attemptId = connectionAttemptGeneration.incrementAndGet()
        val raw = serverInput.trim()
        if (raw.isBlank() || username.isBlank() || password.isBlank()) {
            notifyXtreamError("Preencha servidor, usuário e senha.")
            return
        }

        val withScheme = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "http://$raw"
        val parsed = runCatching { URL(withScheme) }.getOrNull()
        if (parsed == null || parsed.host.isBlank() || (parsed.protocol != "http" && parsed.protocol != "https")) {
            notifyXtreamError("Endereço inválido. Informe o domínio ou IP do servidor, incluindo a porta quando houver.")
            return
        }

        val cleanPath = parsed.path.orEmpty()
            .replace(Regex("/(player_api|get|xmltv)\\.php/?$", RegexOption.IGNORE_CASE), "")
            .trimEnd('/')
        val base = URL(parsed.protocol, parsed.host, parsed.port, cleanPath).toString().trimEnd('/')
        val origin = URL(parsed.protocol, parsed.host, parsed.port, "").toString().trimEnd('/')
        val bases = listOf(base, origin).distinct()

        connectionWorker.execute {
            var lastError = "Não foi possível validar o acesso."
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}"
                var acceptedBase: String? = null
                var auth: JSONObject? = null

                for (candidate in bases) {
                    if (attemptId != connectionAttemptGeneration.get()) return@execute
                    try {
                        val response = requestJson(
                            URL("$candidate/player_api.php?$query"),
                            connectTimeoutMs = 8000,
                            readTimeoutMs = 12000
                        ) as? JSONObject
                            ?: throw IllegalStateException("O servidor não retornou os dados de acesso.")
                        val info = response.optJSONObject("user_info")
                            ?: throw IllegalStateException("Resposta incompatível: não foi encontrado user_info.")
                        val authValue = info.opt("auth")
                        val isAuthorized = when (authValue) {
                            is Boolean -> authValue
                            is Number -> authValue.toInt() == 1
                            else -> authValue?.toString()?.let { it == "1" || it.equals("true", true) || it.equals("yes", true) } == true
                        }
                        if (!isAuthorized) {
                            val status = info.optString("status", "")
                            throw IllegalStateException(
                                if (status.isNotBlank()) "Acesso recusado pelo servidor (status: $status)."
                                else "Usuário ou senha não aceitos pelo servidor."
                            )
                        }
                        acceptedBase = candidate
                        auth = response
                        break
                    } catch (e: Exception) {
                        if (attemptId != connectionAttemptGeneration.get()) return@execute
                        lastError = e.message ?: "Falha ao consultar o servidor."
                    }
                }

                val finalBase = acceptedBase ?: throw IllegalStateException(lastError)
                if (attemptId != connectionAttemptGeneration.get()) return@execute

                // A autenticação bem-sucedida libera a entrada imediatamente. O catálogo
                // é carregado depois, para que uma categoria lenta não bloqueie o login.
                runCatching { saveCredentialsSecurely(finalBase, username, password) }
                    .onFailure { android.util.Log.w("StreamingTV", "Não foi possível salvar as credenciais com segurança", it) }
                xtreamBase = finalBase
                xtreamUsername = username
                xtreamPassword = password
                val account = auth?.optJSONObject("user_info")?.optString("username", username)
                    ?.takeIf { it.isNotBlank() } ?: username

                runOnUiThread {
                    if (attemptId != connectionAttemptGeneration.get() || isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript(
                        "window.onXtreamAuthenticated && window.onXtreamAuthenticated(${JSONObject.quote(account)});",
                        null
                    )
                }

                // Cada conjunto de categorias é opcional: se um deles falhar, as outras
                // áreas continuam disponíveis e o usuário permanece conectado.
                val live = runCatching {
                    requestJson(URL("$finalBase/player_api.php?$query&action=get_live_categories"), connectTimeoutMs = 10000, readTimeoutMs = 20000) as? JSONArray ?: JSONArray()
                }.getOrElse {
                    android.util.Log.w("StreamingTV", "Falha ao carregar categorias de TV", it)
                    JSONArray()
                }
                val movies = runCatching {
                    requestJson(URL("$finalBase/player_api.php?$query&action=get_vod_categories"), connectTimeoutMs = 10000, readTimeoutMs = 20000) as? JSONArray ?: JSONArray()
                }.getOrElse {
                    android.util.Log.w("StreamingTV", "Falha ao carregar categorias de filmes", it)
                    JSONArray()
                }
                val series = runCatching {
                    requestJson(URL("$finalBase/player_api.php?$query&action=get_series_categories"), connectTimeoutMs = 10000, readTimeoutMs = 20000) as? JSONArray ?: JSONArray()
                }.getOrElse {
                    android.util.Log.w("StreamingTV", "Falha ao carregar categorias de séries", it)
                    JSONArray()
                }

                if (attemptId != connectionAttemptGeneration.get()) return@execute
                val result = JSONObject()
                    .put("live", normalizeCategories(live))
                    .put("movie", normalizeCategories(movies))
                    .put("series", normalizeCategories(series))
                    .put("account", account)

                runOnUiThread {
                    if (attemptId != connectionAttemptGeneration.get() || isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript(
                        "window.onXtreamCategories && window.onXtreamCategories(${JSONObject.quote(result.toString())});",
                        null
                    )
                }
            } catch (e: Exception) {
                if (attemptId != connectionAttemptGeneration.get()) return@execute
                android.util.Log.e("StreamingTV", "Falha na conexão Xtream Codes", e)
                val message = when (e) {
                    is java.net.SocketTimeoutException -> "Tempo limite esgotado. Confira o servidor e tente novamente."
                    is java.net.UnknownHostException -> "Servidor não encontrado. Confira o domínio ou IP."
                    is javax.net.ssl.SSLHandshakeException -> "Falha no certificado HTTPS do servidor. Confira o endereço informado."
                    else -> e.message ?: "Não foi possível conectar ao servidor."
                }
                notifyXtreamError(message)
            }
        }
    }

    private fun normalizeCategories(source: JSONArray): JSONArray {
        val output = JSONArray()
        for (i in 0 until source.length()) {
            val category = source.optJSONObject(i) ?: continue
            val id = category.optString("category_id")
            if (id.isBlank() || id == "null") continue
            output.put(JSONObject().put("id", id).put("name", category.optString("category_name", "Categoria")))
        }
        return output
    }

    @JavascriptInterface
    fun loadXtreamCategory(section: String, categoryId: String) {
        val action = when (section) {
            "live" -> "get_live_streams"
            "movie" -> "get_vod_streams"
            "series" -> "get_series"
            else -> return
        }
        val base = xtreamBase
        val username = xtreamUsername
        val password = xtreamPassword
        if (base.isBlank() || username.isBlank() || password.isBlank()) return
        worker.execute {
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}&action=$action&category_id=${java.net.URLEncoder.encode(categoryId, "UTF-8")}"
                val streams = requestJson(URL("$base/player_api.php?$query"), 500) as? JSONArray ?: JSONArray()
                val items = JSONArray()
                for (i in 0 until streams.length()) {
                    val item = streams.optJSONObject(i) ?: continue
                    val id = item.optString(if (section == "series") "series_id" else "stream_id")
                    if (id.isBlank() || id == "null") continue
                    val entry = JSONObject()
                        .put("id", id)
                        .put("name", item.optString("name", "Conteúdo"))
                        .put("group", item.optString("category_name", ""))
                        .put("logo", item.optString(if (section == "series") "cover" else "stream_icon"))
                        .put("type", section)
                    if (section != "series") {
                        val ext = if (section == "live") "ts" else item.optString("container_extension", "mp4").ifBlank { "mp4" }
                        entry.put("url", "$base/${if (section == "live") "live" else "movie"}/${android.net.Uri.encode(username)}/${android.net.Uri.encode(password)}/${android.net.Uri.encode(id)}.$ext")
                    }
                    items.put(entry)
                }
                val payload = JSONObject.quote(items.toString())
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamCategoryItems && window.onXtreamCategoryItems(${JSONObject.quote(section)}, ${JSONObject.quote(categoryId)}, $payload);", null)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Não foi possível carregar esta categoria."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamCategoryError && window.onXtreamCategoryError(${JSONObject.quote(section)}, ${JSONObject.quote(categoryId)}, ${JSONObject.quote(message)});", null)
                }
            }
        }

    }

    @JavascriptInterface
    fun loadXtreamSeries(seriesId: String) {
        val base = xtreamBase
        val username = xtreamUsername
        val password = xtreamPassword
        if (base.isBlank() || username.isBlank() || password.isBlank() || seriesId.isBlank()) return
        worker.execute {
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}&action=get_series_info&series_id=${java.net.URLEncoder.encode(seriesId, "UTF-8")}"
                val response = requestJson(URL("$base/player_api.php?$query")) as? JSONObject
                    ?: throw IllegalStateException("Resposta de episódios inválida.")
                val info = response.optJSONObject("info") ?: JSONObject()
                val seasons = response.optJSONObject("episodes") ?: JSONObject()
                val episodes = JSONArray()
                val seasonKeys = seasons.keys()
                while (seasonKeys.hasNext()) {
                    val seasonKey = seasonKeys.next()
                    val seasonItems = seasons.optJSONArray(seasonKey) ?: continue
                    for (i in 0 until seasonItems.length()) {
                        val ep = seasonItems.optJSONObject(i) ?: continue
                        val episodeId = ep.optString("id")
                        if (episodeId.isBlank() || episodeId == "null") continue
                        val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                        episodes.put(JSONObject()
                            .put("id", episodeId)
                            .put("name", ep.optString("title", "Episódio ${i + 1}"))
                            .put("season", ep.optString("season", seasonKey))
                            .put("episode", ep.optString("episode_num", (i + 1).toString()))
                            .put("url", "$base/series/${android.net.Uri.encode(username)}/${android.net.Uri.encode(password)}/${android.net.Uri.encode(episodeId)}.$ext"))
                    }
                }
                val result = JSONObject()
                    .put("name", info.optString("name", "Série"))
                    .put("plot", info.optString("plot", ""))
                    .put("episodes", episodes)
                val payload = JSONObject.quote(result.toString())
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamSeriesInfo && window.onXtreamSeriesInfo($payload);", null)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Não foi possível carregar os episódios."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamSeriesError && window.onXtreamSeriesError(${JSONObject.quote(message)});", null)
                }
            }
        }
    }
    }


    @OptIn(UnstableApi::class)
    private fun startNativePlayback(url: String, title: String, contentKey: String, isLive: Boolean, resumePositionMs: Long) {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri == null || (uri.scheme != "http" && uri.scheme != "https")) {
            Toast.makeText(this, "Endereço de reprodução inválido.", Toast.LENGTH_LONG).show(); return
        }
        closeNativePlayback()
        activeContentKey = contentKey; activeIsLive = isLive; playbackRetryCount = 0
        if (!isLive && resumePositionMs <= 0L) playbackPrefs.edit().remove(contentKey).apply()
        val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 50_000, 1_500, 3_000).setPrioritizeTimeOverSizeThresholds(true).build()
        val player = ExoPlayer.Builder(this).setLoadControl(loadControl).build()
        exoPlayer = player; nativePlayerView.player = player; nativePlayerView.visibility = View.VISIBLE
        nativePlayerView.requestFocus(); rootLayout.keepScreenOn = true
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && !isLive) {
                    playbackRetryCount = 0; playbackHandler.removeCallbacks(progressSaver); playbackHandler.postDelayed(progressSaver, 5000)
                } else if (state == Player.STATE_ENDED && !isLive) {
                    playbackPrefs.edit().remove(contentKey).apply(); playbackHandler.removeCallbacks(progressSaver)
                    webView.evaluateJavascript("window.onNativePlaybackEnded && window.onNativePlaybackEnded();", null)
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (playbackRetryCount < 3) {
                    playbackRetryCount++; val retryAt = player.currentPosition; val delay = 1200L * playbackRetryCount
                    Toast.makeText(this@MainActivity, "Sinal interrompido. Reconectando (" + playbackRetryCount + "/3)...", Toast.LENGTH_SHORT).show()
                    playbackHandler.postDelayed({ if (exoPlayer === player) { player.seekTo(retryAt); player.prepare(); player.playWhenReady = true } }, delay)
                } else { saveCurrentPlaybackPosition(); Toast.makeText(this@MainActivity, "Não foi possível recuperar a transmissão. Verifique sua conexão ou o servidor.", Toast.LENGTH_LONG).show() }
            }
        })
        val item = MediaItem.Builder().setUri(uri)
        if (isLive) item.setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(5_000).setMinOffsetMs(2_000).setMaxOffsetMs(15_000).build())
        player.setMediaItem(item.build())
        if (!isLive && resumePositionMs > 0L) player.seekTo(resumePositionMs)
        player.prepare(); player.playWhenReady = true
    }
    private fun saveCurrentPlaybackPosition() {
        val p = exoPlayer ?: return
        if (activeIsLive || activeContentKey.isBlank()) return
        val pos = p.currentPosition.coerceAtLeast(0L); val duration = p.duration
        if (duration > 0L && duration - pos < 15_000L) playbackPrefs.edit().remove(activeContentKey).apply()
        else if (pos > 0L) playbackPrefs.edit().putLong(activeContentKey, pos).apply()
    }
    private fun closeNativePlayback() {
        saveCurrentPlaybackPosition(); playbackHandler.removeCallbacks(progressSaver)
        if (::nativePlayerView.isInitialized) { nativePlayerView.player = null; nativePlayerView.visibility = View.GONE }
        exoPlayer?.release(); exoPlayer = null
        if (::rootLayout.isInitialized) rootLayout.keepScreenOn = false
        activeContentKey = ""; activeIsLive = false
    }

    private fun notifyXtreamError(message: String) {
        runOnUiThread {
            if (isFinishing || isDestroyed || !::webView.isInitialized) return@runOnUiThread
            webView.evaluateJavascript(
                "window.onXtreamConnectionError && window.onXtreamConnectionError(${JSONObject.quote(message)});",
                null
            )
        }
    }

    // Processa respostas JSON em fluxo para reduzir o uso de memória.
    private fun requestJson(url: URL, maxArrayItems: Int? = null, connectTimeoutMs: Int = 20000, readTimeoutMs: Int = 60000): Any {
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "StreamingTV/1.2 (Android)")
                setRequestProperty("Accept", "application/json")
            }
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("Servidor respondeu HTTP $status.")
            val reader = JsonReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
            reader.isLenient = true
            val result: Any = when (reader.peek()) {
                JsonToken.BEGIN_ARRAY -> {
                    val array = JSONArray()
                    var kept = 0
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (maxArrayItems != null && kept >= maxArrayItems) reader.skipValue()
                        else { array.put(readJsonValue(reader)); kept++ }
                    }
                    reader.endArray()
                    array
                }
                JsonToken.BEGIN_OBJECT -> readJsonValue(reader)
                    ?: throw IllegalStateException("Resposta JSON vazia do servidor.")
                else -> throw IllegalStateException("Resposta inesperada do servidor Xtream Codes.")
            }
            reader.close()
            return result
        } finally { connection?.disconnect() }
    }

    private fun readJsonValue(reader: JsonReader): Any? = when (reader.peek()) {
        JsonToken.BEGIN_OBJECT -> {
            val obj = JSONObject()
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                obj.put(key, readJsonValue(reader) ?: JSONObject.NULL)
            }
            reader.endObject()
            obj
        }
        JsonToken.BEGIN_ARRAY -> {
            val array = JSONArray()
            reader.beginArray()
            while (reader.hasNext()) array.put(readJsonValue(reader) ?: JSONObject.NULL)
            reader.endArray()
            array
        }
        JsonToken.STRING -> reader.nextString()
        JsonToken.NUMBER -> {
            val value = reader.nextString()
            value.toLongOrNull() ?: value.toDoubleOrNull() ?: value
        }
        JsonToken.BOOLEAN -> reader.nextBoolean()
        JsonToken.NULL -> { reader.nextNull(); JSONObject.NULL }
        else -> throw IllegalStateException("Valor JSON inválido recebido do servidor.")
    }

    private fun parseM3u(text: String): JSONArray {

        val result = JSONArray()

        var name = ""
        var group = "Outros"
        var logo = ""

        for (raw in text.lineSequence()) {

            val line = raw.trim()

            if (line.startsWith("#EXTINF", ignoreCase = true)) {

                val comma = line.lastIndexOf(',')

                name = if (comma >= 0 && comma < line.length - 1) {
                    line.substring(comma + 1).trim()
                } else {
                    "Canal"
                }

                group = Regex(
                    "group-title=\"([^\"]*)\"",
                    RegexOption.IGNORE_CASE
                ).find(line)?.groupValues?.get(1)?.ifBlank {
                    "Outros"
                } ?: "Outros"

                logo = Regex(
                    "tvg-logo=\"([^\"]*)\"",
                    RegexOption.IGNORE_CASE
                ).find(line)?.groupValues?.get(1) ?: ""

            } else if (line.startsWith("#EXTGRP:", ignoreCase = true)) {

                group = line.substringAfter(':').trim().ifBlank {
                    "Outros"
                }

            } else if (
                line.isNotEmpty() &&
                !line.startsWith("#") &&
                (line.startsWith("http://") || line.startsWith("https://"))
            ) {

                result.put(
                    JSONObject()
                        .put("name", name.ifBlank {
                            "Canal ${result.length() + 1}"
                        })
                        .put("group", group)
                        .put("logo", logo)
                        .put("url", line)
                )

                name = ""
                group = "Outros"
                logo = ""
            }
        }

        return result
    }

    private fun notifyPage(
        ok: Boolean,
        message: String,
        items: JSONArray
    ) {
        runOnUiThread {
            if (isFinishing || isDestroyed || !::webView.isInitialized) return@runOnUiThread
            if (!ok) {
                runCatching {
                    webView.evaluateJavascript(
                        "window.onPlaylistComplete && window.onPlaylistComplete(false, ${JSONObject.quote(message)});",
                        null
                    )
                }
                return@runOnUiThread
            }

            runCatching {
                webView.evaluateJavascript(
                    "window.onPlaylistStart && window.onPlaylistStart(${JSONObject.quote("Recebendo catálogo...")});",
                    null
                )
            }.onFailure {
                android.util.Log.e("StreamingTV", "Falha ao iniciar envio do catálogo", it)
                return@runOnUiThread
            }

            // Envia um lote por vez. Evita enfileirar milhares de chamadas no WebView
            // e reduz o risco de travamento/encerramento em celulares com pouca memória.
            val batchSize = 40
            fun sendNext(start: Int) {
                if (isFinishing || isDestroyed || !::webView.isInitialized) return
                if (start >= items.length()) {
                    runCatching {
                        webView.evaluateJavascript(
                            "window.onPlaylistComplete && window.onPlaylistComplete(true, ${JSONObject.quote(message)});",
                            null
                        )
                    }.onFailure {
                        android.util.Log.e("StreamingTV", "Falha ao concluir catálogo", it)
                    }
                    return
                }

                val batch = JSONArray()
                val end = minOf(start + batchSize, items.length())
                for (index in start until end) {
                    val item = items.optJSONObject(index) ?: continue
                    batch.put(item)
                }
                val encoded = JSONObject.quote(batch.toString())
                runCatching {
                    webView.evaluateJavascript(
                        "window.onPlaylistChunk && window.onPlaylistChunk($encoded);"
                    ) {
                        webView.post { sendNext(end) }
                    }
                }.onFailure {
                    android.util.Log.e("StreamingTV", "Falha ao enviar lote do catálogo", it)
                    runCatching {
                        webView.evaluateJavascript(
                            "window.onPlaylistComplete && window.onPlaylistComplete(false, ${JSONObject.quote("Falha ao exibir o catálogo. Tente novamente.")});",
                            null
                        )
                    }
                }
            }
            sendNext(0)
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (!::webView.isInitialized || isFinishing || isDestroyed) {
            super.onBackPressed()
            return
        }
        webView.evaluateJavascript(
            "(function(){return window.handleNativeBack ? window.handleNativeBack() : false;})();"
        ) { handled ->
            if (handled != "true" && !isFinishing) super.onBackPressed()
        }
    }

    override fun onPause() { saveCurrentPlaybackPosition(); exoPlayer?.pause(); super.onPause() }

    override fun onDestroy() {
        closeNativePlayback()
        worker.shutdownNow()
        connectionAttemptGeneration.incrementAndGet()
        connectionWorker.shutdownNow()

        if (::webView.isInitialized) {
            webView.destroy()
        }

        super.onDestroy()
    }
}

