
package br.com.streamingtv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStreamReader
import android.os.Bundle
import android.view.View
import android.view.KeyEvent
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private val splashHandler = Handler(Looper.getMainLooper())
    private var nativeSplashView: View? = null
    private var nativeSplashStartedAt = 0L
    private var webPageReady = false
    private var splashReleaseScheduled = false

    private fun nativeDp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    /** Splash nativa exibida imediatamente enquanto o WebView prepara a interface. */
    private fun createNativeSplash(): View {
        val root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(13, 39, 65), Color.rgb(5, 14, 25), Color.rgb(2, 6, 11))
            )
            setBackgroundColor(Color.rgb(5, 13, 23))
        }
        val stack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(nativeDp(20), nativeDp(20), nativeDp(20), nativeDp(20))
        }
        val mark = TextView(this).apply {
            text = "▶"
            textSize = 42f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(185, 225, 255))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(7, 27, 47))
                setStroke(nativeDp(2), Color.rgb(22, 139, 255))
            }
        }
        stack.addView(mark, LinearLayout.LayoutParams(nativeDp(88), nativeDp(88)).apply {
            bottomMargin = nativeDp(22)
        })
        val brand = TextView(this).apply {
            text = "NEO PLAYER 2"
            textSize = 30f
            letterSpacing = 0.07f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        stack.addView(brand)
        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(22, 139, 255))
        }
        stack.addView(divider, LinearLayout.LayoutParams(nativeDp(250), nativeDp(2)).apply {
            topMargin = nativeDp(18)
            bottomMargin = nativeDp(18)
        })
        val subtitle = TextView(this).apply {
            text = "ENTRETENIMENTO"
            textSize = 13f
            letterSpacing = 0.28f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(215, 235, 250))
        }
        stack.addView(subtitle)
        val version = TextView(this).apply {
            text = "VERSÃO 1.0.1"
            textSize = 11f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(126, 196, 245))
        }
        stack.addView(version, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = nativeDp(18) })
        root.addView(stack, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        return root
    }

    /** Só retira a splash nativa após a página estar pronta e 6,8s terem decorrido. */
    private fun releaseNativeSplashWhenReady() {
        if (!webPageReady || splashReleaseScheduled) return
        splashReleaseScheduled = true
        val remaining = (6800L - (System.currentTimeMillis() - nativeSplashStartedAt))
            .coerceAtLeast(0L)
        splashHandler.postDelayed({
            val splash = nativeSplashView ?: return@postDelayed
            splash.animate().alpha(0f).setDuration(250).withEndAction {
                (splash.parent as? ViewGroup)?.removeView(splash)
                nativeSplashView = null
            }.start()
        }, remaining)
    }
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var xtreamBase: String = ""
    @Volatile private var xtreamUsername: String = ""
    @Volatile private var xtreamPassword: String = ""
    private val credentialPrefs by lazy {
        getSharedPreferences("neon_play_connection", MODE_PRIVATE)
    }

    private fun credentialKey(): SecretKey {
        val alias = "neon_play_credentials_key"
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encryptCredential(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, credentialKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decryptCredential(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            require(bytes.size > 12) { "Credencial criptografada inválida" }
            val iv = bytes.copyOfRange(0, 12)
            val encrypted = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, credentialKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrElse {
            android.util.Log.e("StreamingTV", "Não foi possível recuperar uma credencial salva", it)
            ""
        }
    }

    private fun saveConnectionCredentials(server: String, username: String, password: String) {
        runCatching {
            credentialPrefs.edit()
                .putString("server", encryptCredential(server))
                .putString("username", encryptCredential(username))
                .putString("password", encryptCredential(password))
                .apply()
        }.onFailure {
            android.util.Log.e("StreamingTV", "Falha ao salvar os dados de conexão", it)
        }
    }

    private fun savedConnectionJson(): String {
        return JSONObject()
            .put("server", decryptCredential(credentialPrefs.getString("server", null)))
            .put("user", decryptCredential(credentialPrefs.getString("username", null)))
            .put("password", decryptCredential(credentialPrefs.getString("password", null)))
            .toString()
    }

    private fun dispatchBackToWebApp(): Boolean {
        if (!::webView.isInitialized || isFinishing) return false
        webView.post {
            if (!isFinishing && !isDestroyed) {
                webView.evaluateJavascript("if (window.handleSystemBack) window.handleSystemBack();", null)
            }
        }
        return true
    }

    // Alguns aparelhos Android TV não encaminham o botão VOLTAR para onBackPressed.
    // Intercepta o evento físico do controle e entrega ao fluxo de confirmação do app.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Ativa o item focado com um único toque no botão central/OK do controle remoto.
        if (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            event.keyCode == KeyEvent.KEYCODE_ENTER ||
            event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
                ::webView.isInitialized && !isFinishing) {
                webView.post {
                    if (!isFinishing && !isDestroyed) {
                        webView.evaluateJavascript(
                            "if (window.activateRemoteFocusedElement) window.activateRemoteFocusedElement();",
                            null
                        )
                    }
                }
            }
            return true
        }
        if ((event.keyCode == KeyEvent.KEYCODE_BACK ||
             event.keyCode == KeyEvent.KEYCODE_ESCAPE ||
             event.keyCode == KeyEvent.KEYCODE_BUTTON_B) &&
            event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) dispatchBackToWebApp()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Use the in-app confirmation flow for the Back action")
    override fun onBackPressed() {
        if (!dispatchBackToWebApp()) super.onBackPressed()
    }

    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Restaura a conexão salva para sobreviver ao encerramento e reabertura do aplicativo.
        runCatching {
            val saved = JSONObject(savedConnectionJson())
            xtreamBase = saved.optString("server")
            xtreamUsername = saved.optString("user")
            xtreamPassword = saved.optString("password")
        }.onFailure {
            android.util.Log.e("StreamingTV", "Falha ao restaurar conexão salva", it)
        }

        // Desenha o WebView de ponta a ponta, inclusive atrás das barras do sistema.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        }
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or
             View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
             View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
             View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
             View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
             View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)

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

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                webPageReady = true
                view?.evaluateJavascript(
                    "if (window.finishNeonSplash) window.finishNeonSplash();",
                    null
                )
                releaseNativeSplashWhenReady()
            }
        }
        webView.webChromeClient = WebChromeClient()

        webView.addJavascriptInterface(
            PlaylistBridge(),
            "StreamingBridge"
        )

        nativeSplashStartedAt = System.currentTimeMillis()
        val appRoot = FrameLayout(this)
        appRoot.addView(webView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val splash = createNativeSplash()
        nativeSplashView = splash
        appRoot.addView(splash, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(appRoot)

        // O WebView carrega por trás da splash nativa, sem exibir uma tela vazia.
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class PlaylistBridge {

        @JavascriptInterface
        fun closeApp() {
            runOnUiThread { finish() }
        }

        @JavascriptInterface
        fun getSavedConnection(): String = savedConnectionJson()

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
    @JavascriptInterface
    fun connectXtream(serverInput: String, username: String, password: String) {
        val normalized = serverInput.trim().trimEnd('/')
        val base = if (normalized.startsWith("http://", true) || normalized.startsWith("https://", true)) normalized else "http://$normalized"
        val parsed = runCatching { URL(base) }.getOrNull()
        if (parsed == null || parsed.host.isBlank() || (parsed.protocol != "http" && parsed.protocol != "https")) {
            notifyPage(false, "Endereço do servidor inválido. Informe domínio ou IP, com ou sem porta.", JSONArray())
            return
        }
        if (username.isBlank() || password.isBlank()) {
            notifyPage(false, "Informe usuário e senha do Xtream Codes.", JSONArray())
            return
        }

        // Persiste antes da chamada de rede para manter os campos mesmo se a conexão falhar.
        saveConnectionCredentials(base, username, password)
        xtreamBase = base
        xtreamUsername = username
        xtreamPassword = password

        worker.execute {
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}"
                val auth = requestJson(URL("$base/player_api.php?$query")) as? JSONObject
                    ?: throw IllegalStateException("Resposta de autenticação inválida.")
                val userInfo = auth.optJSONObject("user_info")
                if (userInfo == null || userInfo.optInt("auth", 0) != 1)
                    throw IllegalStateException("Usuário ou senha não aceitos pelo servidor.")

                val live = requestJson(URL("$base/player_api.php?$query&action=get_live_categories")) as? JSONArray ?: JSONArray()
                val movies = requestJson(URL("$base/player_api.php?$query&action=get_vod_categories")) as? JSONArray ?: JSONArray()
                val series = requestJson(URL("$base/player_api.php?$query&action=get_series_categories")) as? JSONArray ?: JSONArray()
                if (live.length() + movies.length() + series.length() == 0)
                    throw IllegalStateException("Login aceito, mas o servidor não retornou categorias.")

                xtreamBase = base
                xtreamUsername = username
                xtreamPassword = password
                val result = JSONObject()
                    .put("live", normalizeCategories(live))
                    .put("movie", normalizeCategories(movies))
                    .put("series", normalizeCategories(series))
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamCategories && window.onXtreamCategories(${JSONObject.quote(result.toString())});", null)
                }
            } catch (e: Exception) {
                android.util.Log.e("StreamingTV", "Falha na conexão Xtream Codes", e)
                val message = when (e) {
                    is java.net.SocketTimeoutException -> "Tempo limite esgotado. Confira o endereço e tente novamente."
                    is java.net.UnknownHostException -> "Servidor não encontrado. Confira o domínio ou IP."
                    else -> e.message ?: "Não foi possível conectar ao servidor."
                }
                notifyPage(false, message, JSONArray())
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
        if (base.isBlank() || username.isBlank() || password.isBlank() || categoryId.isBlank()) {
            val message = if (categoryId.isBlank()) "Categoria inválida. Escolha outra categoria." else "Conexão não encontrada. Reconecte ao servidor."
            runOnUiThread {
                if (!isFinishing && !isDestroyed && ::webView.isInitialized) {
                    webView.evaluateJavascript("window.onXtreamCategoryError && window.onXtreamCategoryError(${JSONObject.quote(section)}, ${JSONObject.quote(categoryId)}, ${JSONObject.quote(message)});", null)
                }
            }
            return
        }
        worker.execute {
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}&action=$action&category_id=${java.net.URLEncoder.encode(categoryId, "UTF-8")}"
                val response = requestJson(URL("$base/player_api.php?$query"), 1500)
                val streams = response as? JSONArray ?: run {
                    val details = response as? JSONObject
                    val reason = details?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: details?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "O servidor não retornou uma lista de conteúdos válida."
                    throw IllegalStateException(reason)
                }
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
                        entry.put("url", "$base/${if (section == "live") "live" else "movie"}/${java.net.URLEncoder.encode(username, "UTF-8")}/${java.net.URLEncoder.encode(password, "UTF-8")}/$id.$ext")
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
    fun getXtreamDetails(section: String, contentId: String) {
        if (section != "movie" && section != "series") return
        val base = xtreamBase
        val username = xtreamUsername
        val password = xtreamPassword
        if (base.isBlank() || username.isBlank() || password.isBlank()) return
        worker.execute {
            try {
                val action = if (section == "movie") "get_vod_info" else "get_series_info"
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}&action=$action&${if (section == "movie") "vod_id" else "series_id"}=${java.net.URLEncoder.encode(contentId, "UTF-8")}"
                val response = requestJson(URL("$base/player_api.php?$query")) as? JSONObject
                    ?: throw IllegalStateException("Resposta de detalhes inválida.")
                val info = response.optJSONObject("info") ?: JSONObject()
                val result = JSONObject().put("info", info)
                if (section == "movie") {
                    val movieData = response.optJSONObject("movie_data") ?: JSONObject()
                    val extension = movieData.optString("container_extension", "mp4").ifBlank { "mp4" }
                    result.put("url", "$base/movie/$username/$password/$contentId.$extension")
                } else {
                    val episodesOut = JSONArray()
                    val seasons = response.optJSONObject("episodes") ?: JSONObject()
                    val seasonKeys = seasons.keys()
                    while (seasonKeys.hasNext()) {
                        val seasonKey = seasonKeys.next()
                        val seasonEpisodes = seasons.optJSONArray(seasonKey) ?: continue
                        for (i in 0 until seasonEpisodes.length()) {
                            val episode = seasonEpisodes.optJSONObject(i) ?: continue
                            val episodeId = episode.optString("id")
                            if (episodeId.isBlank() || episodeId == "null") continue
                            val extension = episode.optString("container_extension", "mp4").ifBlank { "mp4" }
                            val episodeTitle = episode.optString("title", episode.optString("name", "Episódio"))
                            episodesOut.put(JSONObject()
                                .put("id", episodeId)
                                .put("name", episodeTitle)
                                .put("season", seasonKey)
                                .put("url", "$base/series/$username/$password/$episodeId.$extension"))
                        }
                    }
                    result.put("episodes", episodesOut)
                }
                val payload = JSONObject.quote(result.toString())
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamDetails && window.onXtreamDetails($payload);", null)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Não foi possível carregar os detalhes."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript("window.onXtreamDetails && window.onXtreamDetails(${JSONObject.quote(JSONObject().put("error", message).toString())});", null)
                }
            }
        }
    }


    @JavascriptInterface
    fun playStream(url: String, title: String) {
        val safeUrl = url.trim()
        if (!(safeUrl.startsWith("http://") || safeUrl.startsWith("https://"))) {
            runOnUiThread {
                android.widget.Toast.makeText(this@MainActivity, "Endereço de reprodução inválido.", android.widget.Toast.LENGTH_LONG).show()
            }
            return
        }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            startActivity(android.content.Intent(this@MainActivity, PlayerActivity::class.java).apply {
                putExtra(PlayerActivity.EXTRA_URL, safeUrl)
                putExtra(PlayerActivity.EXTRA_TITLE, title)
            })
        }
    }

    // Abre TV ao vivo levando a lista da categoria para permitir troca de canais no player.
    @JavascriptInterface
    fun playLiveChannel(url: String, title: String, channelsJson: String, channelIndex: Int) {
        val channels = runCatching { JSONArray(channelsJson) }.getOrNull() ?: JSONArray()
        val safeUrl = url.trim()
        if (!(safeUrl.startsWith("http://") || safeUrl.startsWith("https://"))) {
            runOnUiThread {
                android.widget.Toast.makeText(this@MainActivity, "Endereço de reprodução inválido.", android.widget.Toast.LENGTH_LONG).show()
            }
            return
        }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            startActivity(android.content.Intent(this@MainActivity, PlayerActivity::class.java).apply {
                putExtra(PlayerActivity.EXTRA_URL, safeUrl)
                putExtra(PlayerActivity.EXTRA_TITLE, title)
                putExtra(PlayerActivity.EXTRA_CHANNELS, channels.toString())
                putExtra(PlayerActivity.EXTRA_CHANNEL_INDEX, channelIndex)
            })
        }
    }

    @JavascriptInterface
    fun loadXtreamSeriesEpisodes(seriesId: String) {
        val base = xtreamBase
        val username = xtreamUsername
        val password = xtreamPassword
        if (base.isBlank() || username.isBlank() || password.isBlank()) return
        worker.execute {
            try {
                val query = "username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}&action=get_series_info&series_id=${java.net.URLEncoder.encode(seriesId, "UTF-8")}"
                val info = requestJson(URL("$base/player_api.php?$query")) as? JSONObject
                    ?: throw IllegalStateException("Resposta de episódios inválida.")
                val episodes = info.optJSONObject("episodes")
                val result = JSONArray()
                if (episodes != null) {
                    val seasons = episodes.keys()
                    while (seasons.hasNext()) {
                        val seasonKey = seasons.next()
                        val seasonEpisodes = episodes.optJSONArray(seasonKey) ?: continue
                        for (i in 0 until seasonEpisodes.length()) {
                            val episode = seasonEpisodes.optJSONObject(i) ?: continue
                            val id = episode.optString("id", episode.optString("stream_id"))
                            if (id.isBlank() || id == "null") continue
                            val ext = episode.optString("container_extension", "mp4").ifBlank { "mp4" }
                            val episodeName = episode.optString("title", episode.optString("name", "Episódio ${i + 1}"))
                            val season = episode.optString("season", seasonKey)
                            val number = episode.optString("episode_num", (i + 1).toString())
                            result.put(JSONObject()
                                .put("id", id)
                                .put("name", "T$season • E$number — $episodeName")
                                .put("url", "$base/series/$username/$password/$id.$ext"))
                        }
                    }
                }
                val payload = JSONObject.quote(result.toString())
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript(
                        "window.onXtreamSeriesEpisodes && window.onXtreamSeriesEpisodes(${JSONObject.quote(seriesId)}, $payload);",
                        null
                    )
                }
            } catch (e: Exception) {
                val message = e.message ?: "Não foi possível carregar os episódios."
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    webView.evaluateJavascript(
                        "window.onXtreamSeriesError && window.onXtreamSeriesError(${JSONObject.quote(seriesId)}, ${JSONObject.quote(message)});",
                        null
                    )
                }
            }
        }
    }

    // Fim da ponte JavaScript.
    }

    // Processa respostas JSON em fluxo para reduzir o uso de memória.
    private fun requestJson(url: URL, maxArrayItems: Int? = null): Any {
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20000
                readTimeout = 60000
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

    override fun onDestroy() {
        worker.shutdownNow()

        if (::webView.isInitialized) {
            webView.destroy()
        }

        super.onDestroy()
    }
}

