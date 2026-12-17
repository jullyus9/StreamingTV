package br.com.verticeplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Entry(val id:String, val name:String, val url:String = "")
object XtreamApi {
 private fun enc(s:String) = URLEncoder.encode(s,"UTF-8").replace("+","%20")
 private fun base(h:String) = h.trim().trimEnd('/')
 suspend fun request(h:String,u:String,p:String,action:String="", extra:String=""):String = withContext(Dispatchers.IO) {
  val host=base(h)
  require(host.startsWith("http://") || host.startsWith("https://")) { "Endereço inválido" }
  val c=URL(host+"/player_api.php?username="+enc(u)+"&password="+enc(p)+(if(action.isEmpty()) "" else "&action="+action)+extra).openConnection() as HttpURLConnection
  c.connectTimeout=15000; c.readTimeout=30000
  try { if(c.responseCode !in 200..299) error("Servidor HTTP "+c.responseCode)
   c.inputStream.bufferedReader().use { it.readText() }
  } finally { c.disconnect() }
 }
 suspend fun authenticate(h:String,u:String,p:String):Pair<Boolean,String> = try {
  val info=JSONObject(request(h,u,p)).optJSONObject("user_info")
  val ok=info!=null && info.optString("auth")=="1" && info.optString("status","Active").equals("Active",true)
  ok to if(ok) "Conectado" else "Acesso não autorizado"
 } catch(e:kotlinx.coroutines.CancellationException){ throw e } catch(e:Exception){ false to "Falha ao conectar ao servidor" }
 fun entries(raw:String,kind:String,h:String,u:String,p:String):List<Entry> {
  val a=JSONArray(raw)
  return (0 until a.length()).mapNotNull { i ->
   val o=a.optJSONObject(i) ?: return@mapNotNull null
   val id=o.optString(if(kind=="series") "series_id" else "stream_id")
   if(id.isBlank() || id=="null") return@mapNotNull null
   val ext=o.optString("container_extension",if(kind=="live") "ts" else "mp4")
   val url=if(kind=="series") "" else base(h)+"/"+(if(kind=="live") "live" else "movie")+"/"+enc(u)+"/"+enc(p)+"/"+id+"."+ext
   Entry(id,o.optString("name","Sem nome"),url)
  }
 }
 fun episodes(raw:String,h:String,u:String,p:String):List<Entry> {
  val obj=JSONObject(raw).optJSONObject("episodes") ?: return emptyList()
  val out=mutableListOf<Entry>()
  val keys=obj.keys()
  while(keys.hasNext()){
   val season=keys.next(); val a=obj.optJSONArray(season) ?: continue
   for(i in 0 until a.length()){
    val e=a.optJSONObject(i) ?: continue
    val id=e.optString("id"); if(id.isBlank()) continue
    val ext=e.optString("container_extension","mp4")
    out.add(Entry(id,"T"+season+" • "+e.optString("title","Episódio "+(i+1)),base(h)+"/series/"+enc(u)+"/"+enc(p)+"/"+id+"."+ext))
   }
  }
  return out
 }
}
