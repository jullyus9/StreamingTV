package br.com.verticeplay

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object XtreamApi {
 suspend fun authenticate(hostInput: String, username: String, password: String): Pair<Boolean,String> = withContext(Dispatchers.IO) {
  try {
   val host = hostInput.trim().trimEnd('/')
   require(host.startsWith("http://") || host.startsWith("https://")) { "Informe http:// ou https:// no endereço." }
   val url = URL(host + "/player_api.php?username=" + URLEncoder.encode(username,"UTF-8") + "&password=" + URLEncoder.encode(password,"UTF-8"))
   val conn = url.openConnection() as HttpURLConnection
   conn.connectTimeout = 12000; conn.readTimeout = 12000
   try {
    val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
    val info = json.optJSONObject("user_info")
    val ok = info != null && info.optInt("auth",0) == 1 && info.optString("status").equals("Active",true)
    if (ok) true to "Servidor validado. Dados salvos neste dispositivo."
    else false to "Servidor respondeu, mas o acesso não está ativo."
   } finally { conn.disconnect() }
  } catch (e: Exception) { false to ("Falha na conexão: " + (e.message ?: "verifique os dados.")) }
 }
}
