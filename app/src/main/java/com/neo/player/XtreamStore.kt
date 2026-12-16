package com.neo.player
import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import java.net.URL
object XtreamStore{
 private const val PREFS="neo_xtream"
 fun credentials(c:Context):Triple<String,String,String>{val p=c.getSharedPreferences(PREFS,0);return Triple(p.getString("server","").orEmpty(),p.getString("user","").orEmpty(),p.getString("pass","").orEmpty())}
 fun normalizeServer(value:String):String{
  var server=value.trim()
  if(server.isBlank())throw IllegalArgumentException("Informe o endereço do servidor.")
  if(!server.startsWith("http://",true)&&!server.startsWith("https://",true))server="http://"+server
  server=server.trimEnd('/')
  if(server.endsWith("/player_api.php",true))server=server.dropLast("/player_api.php".length).trimEnd('/')
  val uri=Uri.parse(server)
  if(uri.host.isNullOrBlank()||uri.scheme !in listOf("http","https"))throw IllegalArgumentException("Endereço inválido. Use http://servidor:porta ou https://servidor:porta.")
  if(!uri.query.isNullOrBlank()||!uri.fragment.isNullOrBlank())throw IllegalArgumentException("Informe somente o endereço base do servidor, sem parâmetros.")
  return server
 }
 private fun api(server:String,user:String,pass:String,action:String=""):String{
  val uri=Uri.parse(server.trimEnd('/')+"/player_api.php").buildUpon()
   .appendQueryParameter("username",user).appendQueryParameter("password",pass)
  if(action.isNotBlank())uri.appendQueryParameter("action",action)
  return uri.build().toString()
 }
 private fun request(url:String):String{
  val conn=URL(url).openConnection() as HttpURLConnection
  conn.connectTimeout=8000;conn.readTimeout=14000;conn.instanceFollowRedirects=true;conn.useCaches=false
  conn.setRequestProperty("User-Agent","NEON PLAY/2.1")
  conn.setRequestProperty("Accept","application/json, text/plain, */*")
  return try{
   val code=conn.responseCode
   val stream=if(code in 200..299)conn.inputStream else conn.errorStream
   val body=stream?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}.orEmpty()
   if(code !in 200..299)throw IllegalStateException("Servidor respondeu HTTP "+code+". Confira endereço, porta e acesso ao painel.")
   if(body.isBlank())throw IllegalStateException("O servidor respondeu vazio. Confira o endereço e a porta do painel.")
   body
  }finally{conn.disconnect()}
 }
 private fun json(url:String):JSONObject{
  val body=request(url).trim()
  if(body.startsWith("<"))throw IllegalStateException("O endereço respondeu uma página HTML, não a API Xtream. Confira o endereço base e a porta.")
  return try{JSONObject(body)}catch(e:JSONException){throw IllegalStateException("Resposta inválida do servidor. Confirme se o endereço aponta para um painel compatível com Xtream Codes.")}
 }
 private fun array(url:String):JSONArray{
  val body=request(url).trim()
  if(body.startsWith("<"))throw IllegalStateException("O servidor retornou uma página HTML no lugar da lista Xtream.")
  return try{JSONArray(body)}catch(e:JSONException){throw IllegalStateException("O servidor retornou uma lista em formato inesperado.")}
 }
 private fun authAccount(root:JSONObject):JSONObject {
  return root.optJSONObject("user_info") ?: root.optJSONObject("user")
   ?: throw IllegalStateException("O servidor respondeu, mas não retornou user_info/user. Confirme se a URL e a porta são da API Xtream.")
 }
 private fun isAuthenticated(account:JSONObject):Boolean {
  val value=account.opt("auth")
  return when(value) {
   is Boolean -> value
   is Number -> value.toInt()==1
   else -> value?.toString()?.trim()=="1"
  }
 }
 private fun categoryMap(url:String,errors:MutableList<String>):Map<String,String> {
  return try {
   val data=array(url)
   (0 until data.length()).mapNotNull { i ->
    val item=data.optJSONObject(i) ?: return@mapNotNull null
    val id=item.optString("category_id")
    if(id.isBlank()) null else id to item.optString("category_name")
   }.toMap()
  } catch(e:Exception) {
   errors += e.message ?: "Não foi possível carregar categorias."
   emptyMap()
  }
 }
 private fun loadArray(url:String,label:String,errors:MutableList<String>):JSONArray {
  return try { array(url) } catch(e:Exception) {
   errors += "$label: ${e.message ?: "falha na consulta"}"
   JSONArray()
  }
 }
 private fun errorMessage(e:Exception):String=when(e){
  is UnknownHostException->"Não foi possível localizar o servidor. Confira o endereço e sua conexão com a internet."
  is SocketTimeoutException->"Tempo esgotado ao conectar. Confira a porta do servidor ou tente novamente."
  is ConnectException->"Conexão recusada pelo servidor. Confira o endereço e a porta informada pelo provedor."
  is SSLException->"Falha na conexão segura HTTPS. Confirme com o provedor se esse endereço aceita HTTPS."
  else->e.message?: "Falha ao conectar com Xtream Codes."
 }
 fun load(c:Context,server:String,user:String,pass:String,progress:(String,Int)->Unit={_,_->},done:(Boolean,String)->Unit){Thread{
  try {
   val base=normalizeServer(server)
   val auth=json(api(base,user,pass))
   val account=authAccount(auth)
   if(!isAuthenticated(account)) {
    val state=account.optString("status").takeIf{it.isNotBlank()}.orEmpty()
    throw IllegalStateException(if(state.isBlank()) "Usuário/senha recusados ou conta inativa (auth diferente de 1)." else "A conta foi recusada pelo servidor. Status: $state. Confira usuário, senha e validade.")
   }

   // Alguns painéis Xtream não implementam todos os endpoints de categorias.
   // A autenticação válida não deve ser descartada por falha em uma categoria.
   val errors=mutableListOf<String>()
   val all=mutableListOf<MediaEntry>()
   progress("TV AO VIVO",5)
   val liveMap=categoryMap(api(base,user,pass,"get_live_categories"),errors)
   val live=loadArray(api(base,user,pass,"get_live_streams"),"TV ao vivo",errors)
   progress("TV AO VIVO",15)
   if(live.length()==0)progress("TV AO VIVO",100)
   for(i in 0 until live.length()) {
    val o=live.optJSONObject(i) ?: continue
    val id=o.optString("stream_id")
    if(id.isBlank()) continue
    val group=liveMap[o.optString("category_id")].orEmpty()
    val ext=o.optString("container_extension").ifBlank{"ts"}
    all+=MediaEntry(o.optString("name").ifBlank{"Canal"},base+"/live/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,group,"TV ao vivo")
    if(i%10==0||i==live.length()-1)progress("TV AO VIVO",15+((i+1)*85/live.length()))
   }

   progress("TV AO VIVO",100)
   progress("FILMES",5)
   val vodMap=categoryMap(api(base,user,pass,"get_vod_categories"),errors)
   val vod=loadArray(api(base,user,pass,"get_vod_streams"),"Filmes",errors)
   progress("FILMES",85)
   val vodItems=(0 until vod.length()).mapNotNull{vod.optJSONObject(it)}
   if(vodItems.isEmpty())progress("FILMES",100)
   for((index,o) in vodItems.withIndex()) {
    val id=o.optString("stream_id").ifBlank{o.optString("vod_id")}
    if(id.isBlank()) continue
    val group=vodMap[o.optString("category_id")].orEmpty()
    val ext=o.optString("container_extension").ifBlank{"mp4"}
    val poster=o.optString("stream_icon").ifBlank{o.optString("cover")}
    val plot=o.optString("plot").ifBlank{o.optString("description")}
    all+=MediaEntry(o.optString("name").ifBlank{"Filme"},base+"/movie/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,group,"Filmes",poster=poster,plot=plot,year=o.optString("year"),rating=o.optString("rating"),duration=o.optString("duration"))
    if(index%8==0||index==vodItems.lastIndex)progress("FILMES",15+((index+1)*85/vodItems.size))
   }

   progress("FILMES",100)
   // Persistir filmes antes de consultar séries evita perder o catálogo quando esse endpoint falha ou demora.
   PlaylistStore.saveEntries(c,"Xtream Codes: "+base,all.toList())
   c.getSharedPreferences(PREFS,0).edit().putString("server",base).putString("user",user).putString("pass",pass).apply()
   progress("SÉRIES",5)
   val seriesMap=categoryMap(api(base,user,pass,"get_series_categories"),errors)
   val series=loadArray(api(base,user,pass,"get_series"),"Séries",errors)
   progress("SÉRIES",85)
   val seriesItems=(0 until series.length()).mapNotNull{series.optJSONObject(it)}
   if(seriesItems.isEmpty())progress("SÉRIES",100)
   for((index,o) in seriesItems.withIndex()) {
    val id=o.optString("series_id")
    if(id.isBlank()) continue
    val group=seriesMap[o.optString("category_id")].orEmpty()
    all+=MediaEntry(o.optString("name").ifBlank{"Série"},"xtream-series://"+id,group,"Séries",poster=o.optString("cover"),backdrop=o.optJSONArray("backdrop_path")?.optString(0).orEmpty(),plot=o.optString("plot"),year=o.optString("releaseDate"),rating=o.optString("rating"))
    if(index%8==0||index==seriesItems.lastIndex)progress("SÉRIES",15+((index+1)*85/seriesItems.size))
   }

   if(all.isEmpty()) {
    val detail=errors.distinct().take(3).joinToString(" | ")
    throw IllegalStateException("Login aceito pelo servidor, mas nenhuma lista de conteúdo foi retornada. Verifique se a conta tem canais/filmes/séries liberados. "+detail)
   }
   progress("SÉRIES",100)
   PlaylistStore.saveEntries(c,"Xtream Codes: "+base,all)
   c.getSharedPreferences(PREFS,0).edit().putString("server",base).putString("user",user).putString("pass",pass).apply()
   val partial=if(errors.isEmpty()) "" else " (alguns endpoints indisponíveis)"
   done(true,"Conexão Xtream concluída$partial • "+all.size+" itens")
  } catch(e:Exception) {
   done(false,errorMessage(e))
  }
 }.start()}
 fun episodes(c:Context,seriesId:String,done:(Boolean,List<MediaEntry>,String)->Unit){Thread{
  try{
   val (savedServer,user,pass)=credentials(c);val server=normalizeServer(savedServer)
   val root=json(api(server,user,pass,"get_series_info")+"&series_id="+Uri.encode(seriesId))
   val info=root.optJSONObject("info");val seriesName=info?.optString("name").orEmpty()
   val eps=root.optJSONObject("episodes")?:JSONObject();val out=mutableListOf<MediaEntry>()
   val keys=eps.keys();while(keys.hasNext()){val season=keys.next();val arr=eps.optJSONArray(season)?:JSONArray()
    for(i in 0 until arr.length()){val ep=arr.getJSONObject(i);val id=ep.optString("id");val ext=ep.optString("container_extension","mp4").ifBlank{"mp4"};val name=ep.optString("title","Episódio "+(i+1));out+=MediaEntry(if(seriesName.isBlank())name else seriesName+" • "+name,server+"/series/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,"Temporada "+season,"Séries",season=season,plot=ep.optJSONObject("info")?.optString("plot").orEmpty())}
   }
   done(true,out,if(out.isEmpty())"Nenhum episódio disponível" else out.size.toString()+" episódios carregados")
  }catch(e:Exception){done(false,emptyList(),errorMessage(e))}
 }.start()}
}