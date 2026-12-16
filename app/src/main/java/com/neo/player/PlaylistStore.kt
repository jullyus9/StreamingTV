package com.neo.player
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
object PlaylistStore{
 private const val PREFS="neo_playlist"
 @Volatile private var cachedItems:List<MediaEntry>?=null
 fun source(c:Context)=c.getSharedPreferences(PREFS,0).getString("source","").orEmpty()
 fun items(c:Context):List<MediaEntry>{cachedItems?.let{return it};return try{val a=JSONArray(c.getSharedPreferences(PREFS,0).getString("items","[]"));val parsed=(0 until a.length()).map{i->val o=a.getJSONObject(i);MediaEntry(o.optString("name"),o.optString("url"),o.optString("group"),o.optString("category"),o.optString("poster"),o.optString("backdrop"),o.optString("plot"),o.optString("year"),o.optString("rating"),o.optString("duration"),o.optString("season"))};cachedItems=parsed;parsed}catch(_:Exception){emptyList()}}
 fun saveEntries(c:Context,address:String,entries:List<MediaEntry>){cachedItems=entries.toList();val a=JSONArray();entries.forEach{e->a.put(JSONObject().put("name",e.name).put("url",e.url).put("group",e.group).put("category",e.category).put("poster",e.poster).put("backdrop",e.backdrop).put("plot",e.plot).put("year",e.year).put("rating",e.rating).put("duration",e.duration).put("season",e.season))};c.getSharedPreferences(PREFS,0).edit().putString("source",address).putString("items",a.toString()).apply()}
 fun load(c:Context,address:String,done:(Boolean,String)->Unit){Thread{var conn:HttpURLConnection?=null;try{conn=URL(address).openConnection() as HttpURLConnection;conn.connectTimeout=15000;conn.readTimeout=25000;val parsed=M3uParser.parse(conn.inputStream.bufferedReader().use{it.readText()});if(parsed.isEmpty())throw IllegalStateException("Lista M3U sem itens válidos");saveEntries(c,address,parsed);done(true,parsed.size.toString()+" itens carregados")}catch(e:Exception){done(false,e.message?:"Falha ao carregar lista")}finally{conn?.disconnect()}}.start()}
}