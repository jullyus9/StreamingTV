package com.neo.player
import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
object XtreamStore{
 private const val PREFS="neo_xtream"
 fun credentials(c:Context):Triple<String,String,String>{val p=c.getSharedPreferences(PREFS,0);return Triple(p.getString("server","").orEmpty(),p.getString("user","").orEmpty(),p.getString("pass","").orEmpty())}
 private fun api(server:String,user:String,pass:String,action:String=""):String{
  val base=server.trimEnd('/')+"/player_api.php?username="+Uri.encode(user)+"&password="+Uri.encode(pass)
  return if(action.isBlank())base else base+"&action="+Uri.encode(action)
 }
 private fun request(url:String):String{val conn=URL(url).openConnection() as HttpURLConnection;conn.connectTimeout=15000;conn.readTimeout=30000;conn.setRequestProperty("User-Agent","NEO PLAYER/1.1.0");return try{if(conn.responseCode !in 200..299)throw IllegalStateException("Servidor respondeu HTTP "+conn.responseCode);conn.inputStream.bufferedReader().use{it.readText()}}finally{conn.disconnect()}}
 private fun array(url:String)=JSONArray(request(url))
 fun load(c:Context,server:String,user:String,pass:String,done:(Boolean,String)->Unit){Thread{
  try{
   val auth=JSONObject(request(api(server,user,pass)))
   if(auth.optJSONObject("user")?.optInt("auth",0)!=1)throw IllegalStateException("Usuário ou senha inválidos, ou conta inativa.")
   val all=mutableListOf<MediaEntry>()
   val liveCats=array(api(server,user,pass,"get_live_categories"));val liveMap=(0 until liveCats.length()).associate{val o=liveCats.getJSONObject(it);o.optString("category_id") to o.optString("category_name")}
   val live=array(api(server,user,pass,"get_live_streams"))
   for(i in 0 until live.length()){val o=live.getJSONObject(i);val id=o.optString("stream_id");val group=liveMap[o.optString("category_id")].orEmpty();val ext=o.optString("container_extension","ts").ifBlank{"ts"};all+=MediaEntry(o.optString("name","Canal"),server.trimEnd('/')+"/live/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,group,"TV ao vivo")}
   val vodCats=array(api(server,user,pass,"get_vod_categories"));val vodMap=(0 until vodCats.length()).associate{val o=vodCats.getJSONObject(it);o.optString("category_id") to o.optString("category_name")}
   val vod=array(api(server,user,pass,"get_vod_streams"))
   for(i in 0 until vod.length()){val o=vod.getJSONObject(i);val id=o.optString("stream_id");val group=vodMap[o.optString("category_id")].orEmpty();val ext=o.optString("container_extension","mp4").ifBlank{"mp4"};all+=MediaEntry(o.optString("name","Filme"),server.trimEnd('/')+"/movie/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,group,"Filmes")}
   val seriesCats=array(api(server,user,pass,"get_series_categories"));val seriesMap=(0 until seriesCats.length()).associate{val o=seriesCats.getJSONObject(it);o.optString("category_id") to o.optString("category_name")}
   val series=array(api(server,user,pass,"get_series"))
   for(i in 0 until series.length()){val o=series.getJSONObject(i);val group=seriesMap[o.optString("category_id")].orEmpty();all+=MediaEntry(o.optString("name","Série"),"xtream-series://"+o.optString("series_id"),group,"Séries")}
   if(all.isEmpty())throw IllegalStateException("A conta conectou, mas não retornou conteúdo.")
   PlaylistStore.saveEntries(c,"Xtream Codes: "+server,all)
   c.getSharedPreferences(PREFS,0).edit().putString("server",server).putString("user",user).putString("pass",pass).apply()
   done(true,"Conexão Xtream concluída • "+all.size+" itens")
  }catch(e:Exception){done(false,e.message?: "Falha ao conectar com Xtream Codes")}
 }.start()}
 fun episodes(c:Context,seriesId:String,done:(Boolean,List<MediaEntry>,String)->Unit){Thread{
  try{
   val (server,user,pass)=credentials(c);val root=JSONObject(request(api(server,user,pass,"get_series_info")+"&series_id="+Uri.encode(seriesId)))
   val info=root.optJSONObject("info");val seriesName=info?.optString("name").orEmpty()
   val eps=root.optJSONObject("episodes")?:JSONObject();val out=mutableListOf<MediaEntry>()
   val keys=eps.keys();while(keys.hasNext()){val season=keys.next();val arr=eps.optJSONArray(season)?:JSONArray()
    for(i in 0 until arr.length()){val ep=arr.getJSONObject(i);val id=ep.optString("id");val ext=ep.optString("container_extension","mp4").ifBlank{"mp4"};val name=ep.optString("title","Episódio "+(i+1));out+=MediaEntry(if(seriesName.isBlank())name else seriesName+" • "+name,server.trimEnd('/')+"/series/"+Uri.encode(user)+"/"+Uri.encode(pass)+"/"+id+"."+ext,"Temporada "+season,"Séries")}
   }
   done(true,out,if(out.isEmpty())"Nenhum episódio disponível" else out.size.toString()+" episódios carregados")
  }catch(e:Exception){done(false,emptyList(),e.message?:"Falha ao carregar episódios")}
 }.start()}
}
