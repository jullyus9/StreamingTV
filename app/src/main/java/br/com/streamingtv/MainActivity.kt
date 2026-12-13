
package br.com.streamingtv

import android.app.Activity
import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStreamReader
import android.os.Bundle
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private val worker = Executors.newSingleThreadExecutor()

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

        webView.addJavascriptInterface(
            PlaylistBridge(),
            "StreamingBridge"
        )

        setContentView(webView)

        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class PlaylistBridge {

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
        worker.execute {
            try {
                fun api(action: String? = null, categoryId: String? = null, maxArrayItems: Int? = null): Any {
                    val query = StringBuilder("username=${java.net.URLEncoder.encode(username, "UTF-8")}&password=${java.net.URLEncoder.encode(password, "UTF-8")}")
                    if (action != null) query.append("&action=").append(java.net.URLEncoder.encode(action, "UTF-8"))
                    if (!categoryId.isNullOrBlank()) query.append("&category_id=").append(java.net.URLEncoder.encode(categoryId, "UTF-8"))
                    return requestJson(URL("$base/player_api.php?$query"), maxArrayItems)
                }
                val auth = api() as? JSONObject ?: throw IllegalStateException("Resposta de autenticação inválida.")
                val userInfo = auth.optJSONObject("user_info")
                if (userInfo == null || userInfo.optInt("auth", 0) != 1) throw IllegalStateException("Usuário ou senha não aceitos pelo servidor.")
                val items = JSONArray()
                fun appendStreams(action: String, type: String, categories: JSONArray, prefix: String, path: String) {
                    val names = mutableMapOf<String, String>()
                    for (i in 0 until categories.length()) {
                        val c = categories.optJSONObject(i) ?: continue
                        names[c.optString("category_id")] = c.optString("category_name", "Outros")
                    }
                    // Busca por categoria: evita pedir ao servidor um JSON gigantesco
                    // com todo o catálogo de uma só vez. Mantém no máximo 400 itens por seção.
                    val categoryIds = (0 until categories.length()).mapNotNull { index ->
                        categories.optJSONObject(index)?.optString("category_id")?.takeIf { it.isNotBlank() && it != "null" }
                    }
                    val batches: List<Pair<String?, JSONArray>> = if (categoryIds.isEmpty()) {
                        listOf(null to (api(action, null, 400) as? JSONArray
                            ?: throw IllegalStateException("O servidor não retornou a lista de $prefix.")))
                    } else {
                        categoryIds.map { categoryId ->
                            categoryId to (api(action, categoryId, 400) as? JSONArray
                                ?: JSONArray())
                        }
                    }
                    var loadedInSection = 0
                    for ((requestedCategory, streams) in batches) {
                        for (i in 0 until streams.length()) {
                            if (loadedInSection >= 400) break
                            val s = streams.optJSONObject(i) ?: continue
                            val id = s.optString(if (type == "series") "series_id" else "stream_id")
                            if (id.isBlank() || id == "null") continue
                            val categoryId = s.optString("category_id").ifBlank { requestedCategory ?: "" }
                            val category = names[categoryId] ?: "Outros"
                            val item = JSONObject()
                                .put("name", s.optString("name", prefix))
                                .put("group", if (type == "live") category else "$prefix • $category")
                                .put("logo", s.optString(if (type == "series") "cover" else "stream_icon"))
                                .put("type", type)
                            if (type != "series") {
                                val ext = if (type == "live") "ts" else s.optString("container_extension", "mp4").ifBlank { "mp4" }
                                item.put("url", "$base/$path/$username/$password/$id.$ext")
                            }
                            items.put(item)
                            loadedInSection++
                        }
                        if (loadedInSection >= 400) break
                    }
                }
                val liveCats = api("get_live_categories") as? JSONArray ?: JSONArray()
                appendStreams("get_live_streams", "live", liveCats, "Canais", "live")
                val movieCats = api("get_vod_categories") as? JSONArray ?: JSONArray()
                appendStreams("get_vod_streams", "movie", movieCats, "Filmes", "movie")
                val seriesCats = api("get_series_categories") as? JSONArray ?: JSONArray()
                appendStreams("get_series", "series", seriesCats, "Séries", "series")
                if (items.length() == 0) throw IllegalStateException("Login aceito, mas o servidor não retornou conteúdos.")
                notifyPage(true, "Conectado! ${items.length()} itens carregados.", items)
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

    }

    // Processa listas grandes de forma incremental, mantendo somente 400 streams por categoria.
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

