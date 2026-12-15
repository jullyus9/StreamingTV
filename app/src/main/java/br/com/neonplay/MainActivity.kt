package br.com.neonplay

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

@UnstableApi
class MainActivity : Activity() {
    private val bg=Color.rgb(5,8,13); private val panel=Color.rgb(15,22,33)
    private val blue=Color.rgb(22,139,255); private val white=Color.WHITE; private val muted=Color.rgb(160,174,192)
    private val io=Executors.newSingleThreadExecutor()
    private lateinit var prefs: android.content.SharedPreferences
    private var server=""; private var user=""; private var pass=""
    private var player:ExoPlayer?=null; private var playerView:PlayerView?=null
    private var currentSection="TV ao vivo"; private var currentType="live"
    private var categories=JSONArray(); private var streams=JSONArray()
    private var catalogRoot:LinearLayout?=null; private var catalogList:LinearLayout?=null
    private var currentItem:JSONObject?=null

    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs=try {
            val key=MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(this,"neon_credentials",key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        } catch(_:Exception) { getSharedPreferences("neon_credentials",MODE_PRIVATE) }
        server=prefs.getString("server","")?: ""; user=prefs.getString("user","")?: ""; pass=prefs.getString("pass","")?: ""
        if(server.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) connect(true) else login()
    }
    private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
    private fun api(action:String)= "$server/player_api.php?username=${enc(user)}&password=${enc(pass)}"+if(action.isBlank()) "" else "&action=${enc(action)}"
    private fun http(url:String):String {
        val c=URL(url).openConnection() as HttpURLConnection
        c.connectTimeout=10000; c.readTimeout=18000; c.setRequestProperty("User-Agent","NeonPlay/3.0")
        return try { if(c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            c.inputStream.bufferedReader().use{it.readText()} } finally { c.disconnect() }
    }
    private fun root():LinearLayout=LinearLayout(this).apply { orientation=1; setPadding(dp(20),dp(16),dp(20),dp(16)); setBackgroundColor(bg); layoutParams=ViewGroup.LayoutParams(-1,-1) }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun txt(s:String,size:Float=16f,color:Int=white,bold:Boolean=false)=TextView(this).apply {
        text=s; textSize=size; setTextColor(color); if(bold) setTypeface(null,android.graphics.Typeface.BOLD)
    }
    private fun btn(s:String,action:()->Unit)=Button(this).apply { text=s; isAllCaps=false; setTextColor(white); setBackgroundColor(blue); isFocusable=true; setOnClickListener{action()} }
    private fun edit(h:String,v:String="",secret:Boolean=false)=EditText(this).apply {
        hint=h; setText(v); setTextColor(white); setHintTextColor(muted); setSingleLine(true); setPadding(dp(12),dp(8),dp(12),dp(8)); setBackgroundColor(panel)
        if(secret) inputType=129
    }
    private fun login(message:String="") {
        val r=root().apply{gravity=Gravity.CENTER}
        val box=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(22),dp(22),dp(22));setBackgroundColor(panel)}
        box.addView(txt("NEON PLAY 3.0",30f,blue,true))
        box.addView(txt("Entre para acessar sua programação",14f,muted))
        val s=edit("Endereço do servidor (https://...)",server); val u=edit("Usuário",user); val p=edit("Senha",pass,true)
        listOf(s,u,p).forEach{box.addView(it,LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(10)})}
        if(message.isNotBlank()) box.addView(txt(message,13f,Color.RED))
        box.addView(btn("CONECTAR"){
            server=s.text.toString().trim().trimEnd('/'); user=u.text.toString().trim(); pass=p.text.toString()
            if(server.isBlank()||user.isBlank()||pass.isBlank()) login("Preencha os três campos.") else connect(false)
        },LinearLayout.LayoutParams(-1,dp(50)).apply{topMargin=dp(14)})
        r.addView(box,LinearLayout.LayoutParams(-1,-2).apply{width=dp(440);gravity=Gravity.CENTER})
        setContentView(r)
    }
    private fun splash(message:String) {
        val r=root().apply{gravity=Gravity.CENTER}
        r.addView(txt("NEON",40f,blue,true)); r.addView(txt("PLAY 3.0",22f,white,true))
        r.addView(ProgressBar(this)); r.addView(txt(message,14f,muted)); setContentView(r)
    }
    private fun connect(automatic:Boolean) {
        splash("Conectando ao servidor...")
        io.execute { try {
            val result=JSONObject(http(api(""))); val info=result.optJSONObject("user_info")
            if(info==null || info.optInt("auth",0)!=1) error("Acesso não autorizado.")
            prefs.edit().putString("server",server).putString("user",user).putString("pass",pass).apply()
            runOnUiThread { home() }
        } catch(e:Exception) { runOnUiThread{login(if(automatic) "Reconexão falhou. Confira os dados do servidor." else "Não foi possível conectar: ${e.message}")} } }
    }
    private fun home() {
        val r=root()
        val header=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
        header.addView(txt("NEON PLAY",26f,blue,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(btn("⚙ Configurações"){settings()}); r.addView(header)
        r.addView(txt("Entretenimento do seu jeito",14f,muted))
        val body=LinearLayout(this).apply{orientation=0}
        val menu=LinearLayout(this).apply{orientation=1}
        val area=LinearLayout(this).apply{orientation=1}
        val scroll=ScrollView(this); scroll.addView(area)
        body.addView(menu,LinearLayout.LayoutParams(dp(145),-1))
        body.addView(scroll,LinearLayout.LayoutParams(0,-1,1f)); r.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        listOf("TV ao vivo","Filmes","Séries").forEach { name ->
            menu.addView(btn(name){currentSection=name;currentType=when(name){"Filmes"->"movie";"Séries"->"series";else->"live"}; loadCatalog(area)})
        }
        catalogRoot=area; setContentView(r); currentType="live"; loadCatalog(area)
    }
    private fun loadCatalog(area:LinearLayout) {
        area.removeAllViews(); area.addView(txt(currentSection.uppercase(),22f,white,true)); area.addView(txt("Carregando categorias e programação...",14f,muted))
        io.execute { try {
            val ca=when(currentType){"live"->"get_live_categories";"movie"->"get_vod_categories";else->"get_series_categories"}
            val ac=when(currentType){"live"->"get_live_streams";"movie"->"get_vod_streams";else->"get_series"}
            val cats=JSONArray(http(api(ca))); val items=JSONArray(http(api(ac)))
            runOnUiThread { categories=cats; streams=items; renderCatalog(area) }
        } catch(e:Exception) { runOnUiThread{area.removeAllViews();area.addView(txt("Falha ao carregar: ${e.message}",14f,Color.RED))} } }
    }
    private fun renderCatalog(area:LinearLayout) {
        area.removeAllViews()
        val catScroll=HorizontalScrollView(this); val row=LinearLayout(this).apply{orientation=0}
        row.addView(btn("Todos"){renderItems(area,null)})
        for(i in 0 until categories.length()) { val c=categories.optJSONObject(i)?:continue
            row.addView(btn(c.optString("category_name")){renderItems(area,c.optString("category_id"))})
        }
        catScroll.addView(row); area.addView(catScroll)
        renderItems(area,null)
    }
    private fun renderItems(area:LinearLayout,category:String?) {
        while(area.childCount>1) area.removeViewAt(1)
        val list=LinearLayout(this).apply{orientation=1}; val scroll=ScrollView(this); scroll.addView(list)
        area.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        var count=0
        for(i in 0 until streams.length()) {
            val item=streams.optJSONObject(i)?:continue
            if(category!=null && item.optString("category_id")!=category) continue
            count++
            val name=item.optString("name","Conteúdo")
            list.addView(txt("▶   $name",16f,white).apply {
                setPadding(dp(12),dp(15),dp(12),dp(15));setBackgroundColor(if(count%2==0)panel else bg);isFocusable=true
                setOnClickListener{if(currentType=="series") seriesInfo(item) else play(item,currentType)}
            })
        }
        if(count==0) list.addView(txt("Nenhum conteúdo nesta categoria.",14f,muted))
    }
    private fun seriesInfo(item:JSONObject) {
        val id=item.optString("series_id")
        splash("Carregando episódios...")
        io.execute { try {
            val data=JSONObject(http(api("get_series_info&series_id=$id")))
            val eps=data.optJSONObject("episodes")?:JSONObject()
            val choices=ArrayList<JSONObject>()
            val seasons=eps.keys()
            while(seasons.hasNext()) { val season=eps.optJSONArray(seasons.next())?:continue
                for(i in 0 until season.length()) season.optJSONObject(i)?.let{choices.add(it)}
            }
            runOnUiThread {
                val names=choices.map{ "T${it.optString("season","?")} • E${it.optString("episode_num","?")} • ${it.optString("title","Episódio")}" }.toTypedArray()
                AlertDialog.Builder(this).setTitle(item.optString("name")).setItems(names){_,which->play(choices[which],"series")}.setNegativeButton("Fechar"){_,_->home()}.show()
            }
        } catch(e:Exception) { runOnUiThread{home();Toast.makeText(this,"Não foi possível carregar episódios.",Toast.LENGTH_LONG).show()} } }
    }
    private fun play(item:JSONObject,type:String) {
        currentItem=item
        val id=item.optString(if(type=="series")"id" else "stream_id")
        val ext=item.optString("container_extension","mp4").ifBlank{"mp4"}
        val url=when(type) {
            "live"->"$server/live/${enc(user)}/${enc(pass)}/$id.ts"
            "movie"->"$server/movie/${enc(user)}/${enc(pass)}/$id.$ext"
            else->"$server/series/${enc(user)}/${enc(pass)}/$id.$ext"
        }
        val key="resume_${type}_$id"; val saved=prefs.getLong(key,0L)
        if(type!="live" && saved>15000L) {
            AlertDialog.Builder(this).setTitle("Continuar reprodução?")
                .setMessage("Deseja continuar de onde parou em ${item.optString("name","este conteúdo")}?")
                .setPositiveButton("Continuar"){_,_->openPlayer(url,item.optString("name"),key,saved)}
                .setNegativeButton("Voltar ao início"){_,_->prefs.edit().remove(key).apply();openPlayer(url,item.optString("name"),key,0L)}
                .show()
        } else openPlayer(url,item.optString("name"),key,0L)
    }
    private fun openPlayer(url:String,title:String,key:String,startAt:Long) {
        val r=root(); r.addView(txt(title,18f,white,true))
        playerView=PlayerView(this).apply{useController=true;setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)}
        r.addView(playerView,LinearLayout.LayoutParams(-1,0,1f))
        r.addView(btn("VOLTAR AO CATÁLOGO"){releasePlayer();home()})
        setContentView(r)
        releasePlayer()
        val httpFactory=DefaultHttpDataSource.Factory().setUserAgent("NeonPlay/3.0")
            .setConnectTimeoutMs(10000).setReadTimeoutMs(20000).setAllowCrossProtocolRedirects(true)
        val load=DefaultLoadControl.Builder().setBufferDurationsMs(
            12000,45000,1500,3000).setPrioritizeTimeOverSizeThresholds(true).build()
        player=ExoPlayer.Builder(this).setLoadControl(load)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory))
            .build().also { exo ->
                playerView?.player=exo
                exo.addListener(object:Player.Listener {
                    override fun onIsPlayingChanged(isPlaying:Boolean) { if(isPlaying && key.contains("resume_live").not()) savePosition(key,exo.currentPosition) }
                    override fun onPlaybackStateChanged(state:Int) { if(state==Player.STATE_ENDED) prefs.edit().remove(key).apply() }
                })
                exo.setMediaItem(MediaItem.fromUri(url),startAt); exo.prepare(); exo.playWhenReady=true
            }
    }
    private fun savePosition(key:String,pos:Long) { if(pos>0) prefs.edit().putLong(key,pos).apply() }
    private fun releasePlayer() { playerView?.player=null; player?.let{savePosition("resume_unused",0);it.release()};player=null;playerView=null }
    private fun settings() {
        val r=root();r.addView(txt("CONFIGURAÇÕES",24f,white,true));r.addView(txt("Servidor: $server",14f,muted))
        r.addView(btn("ALTERAR SERVIDOR / LOGIN"){login()})
        r.addView(btn("LIMPAR DADOS DE ACESSO"){prefs.edit().clear().apply();server="";user="";pass="";login()})
        r.addView(btn("VOLTAR"){home()});setContentView(r)
    }
    override fun onKeyDown(keyCode:Int,event:KeyEvent?):Boolean {
        if(keyCode==KeyEvent.KEYCODE_BACK && player!=null){releasePlayer();home();return true}
        return super.onKeyDown(keyCode,event)
    }
    override fun onDestroy(){releasePlayer();io.shutdown();super.onDestroy()}
}
