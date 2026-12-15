package br.com.neonplay

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.Executors

@UnstableApi
class MainActivity : Activity() {
 private val bg=Color.rgb(5,9,16); private val panel=Color.rgb(13,23,37); private val blue=Color.rgb(0,151,255); private val white=Color.WHITE; private val muted=Color.rgb(157,177,198)
 private val io=Executors.newSingleThreadExecutor(); private val preload=Executors.newFixedThreadPool(3); private val handler=Handler(Looper.getMainLooper())
 private lateinit var prefs:android.content.SharedPreferences
 private var server=""; private var user=""; private var pass=""; private var player:ExoPlayer?=null; private var playerView:PlayerView?=null; private var resumeKey:String?=null
 private var currentType="live"; private var section="Início"; private var area:LinearLayout?=null
 private val cache=java.util.concurrent.ConcurrentHashMap<String,Pair<JSONArray,JSONArray>>(); private val categoryCache=java.util.concurrent.ConcurrentHashMap<String,JSONArray>(); private val allCache=java.util.concurrent.ConcurrentHashMap<String,JSONArray>(); private val loading=java.util.concurrent.ConcurrentHashMap.newKeySet<String>(); private var categories=JSONArray(); private var streams=JSONArray()
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  prefs=try{val k=MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();EncryptedSharedPreferences.create(this,"neon_credentials",k,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)}catch(_:Exception){getSharedPreferences("neon_credentials",MODE_PRIVATE)}
  server=prefs.getString("server","")?: "";user=prefs.getString("user","")?: "";pass=prefs.getString("pass","")?: ""
  splash();window.decorView.post{if(server.isNotBlank()&&user.isNotBlank()&&pass.isNotBlank())connect(true)else login()}
 }
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
 private fun api(a:String,extra:String="")=server+"/player_api.php?username="+enc(user)+"&password="+enc(pass)+(if(a.isNotEmpty())"&action="+enc(a)else"")+extra
 private fun http(u:String):String{val c=URL(u).openConnection() as HttpURLConnection;c.connectTimeout=12000;c.readTimeout=22000;c.setRequestProperty("User-Agent","NeonPlay/3.1");return try{if(c.responseCode !in 200..299)error("HTTP "+c.responseCode);c.inputStream.bufferedReader().use{it.readText()}}finally{c.disconnect()}}
 private fun bgd(c:Int,r:Int=12,stroke:Int=0)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
 private fun root()=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(16),dp(18),dp(16));setBackgroundColor(bg);layoutParams=ViewGroup.LayoutParams(-1,-1)}
 private fun label(s:String,z:Float=16f,c:Int=white,b:Boolean=false)=TextView(this).apply{text=s;textSize=z;setTextColor(c);if(b)setTypeface(null,Typeface.BOLD)}
 private fun btn(s:String,action:()->Unit)=TextView(this).apply{text=s;textSize=if(resources.configuration.smallestScreenWidthDp<600)12f else 14f;gravity=Gravity.CENTER;setTextColor(white);isFocusable=true;setPadding(dp(12),dp(13),dp(12),dp(13));background=bgd(Color.rgb(18,34,52),12,Color.rgb(35,57,79));setOnClickListener{action()};setOnFocusChangeListener{v,f->v.background=bgd(if(f)Color.rgb(0,75,132)else Color.rgb(18,34,52),12,if(f)blue else Color.rgb(35,57,79))}}
 private fun input(h:String,v:String="",secret:Boolean=false)=EditText(this).apply{hint=h;setText(v);setTextColor(white);setHintTextColor(muted);textSize=15f;setSingleLine(true);setPadding(dp(14),dp(12),dp(14),dp(12));background=bgd(Color.rgb(7,14,23),12,Color.rgb(42,67,91));if(secret)inputType=129}
 private fun splash(){val f=FrameLayout(this).apply{setBackgroundColor(bg)};val center=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER}
  center.addView(label("N",68f,white,true).apply{gravity=Gravity.CENTER;background=bgd(Color.rgb(0,103,180),26,blue)},LinearLayout.LayoutParams(dp(124),dp(124)))
  center.addView(label("NEON PLAY",30f,white,true).apply{gravity=Gravity.CENTER;letterSpacing=.16f},LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(20)})
  center.addView(label("ENTRETENIMENTO EM UM SÓ LUGAR",10f,muted,true).apply{gravity=Gravity.CENTER;letterSpacing=.12f},LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(8)})
  f.addView(center,FrameLayout.LayoutParams(-1,-1));setContentView(f)}
 private fun login(msg:String=""){val r=root().apply{gravity=Gravity.CENTER};val card=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(24),dp(22),dp(24));background=bgd(panel,22,Color.rgb(30,65,98))}
  card.addView(label("NEON",32f,white,true));card.addView(label("Conecte-se para acessar seu conteúdo",14f,muted).apply{setPadding(0,dp(5),0,dp(18))})
  card.addView(label("ENDEREÇO DO SERVIDOR",11f,muted,true));val s=input("https://servidor:porta",server);val u=input("Seu usuário",user);val p=input("Sua senha",pass,true)
  listOf(s,u,p).forEach{card.addView(it,LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(10)})}
  if(msg.isNotBlank())card.addView(label(msg,12f,Color.rgb(255,130,130)))
  card.addView(btn("CONECTAR AO NEON PLAY"){server=s.text.toString().trim().trimEnd('/');user=u.text.toString().trim();pass=p.text.toString();if(server.isBlank()||user.isBlank()||pass.isBlank())login("Preencha os três campos.")else connect(false)},LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(18)})
  card.addView(label("Acesso salvo neste aparelho para as próximas conexões.",11f,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(14),0,0)})
  r.addView(card,LinearLayout.LayoutParams(-1,-2).apply{width=dp(460);gravity=Gravity.CENTER});setContentView(r);s.requestFocus()
 }
 private fun connect(auto:Boolean){if(auto)splash()
  io.execute{
   try{
    val info=JSONObject(http(api(""))).optJSONObject("user_info")
    if(info==null||info.optInt("auth",0)!=1)error("Acesso não autorizado.")
    prefs.edit().putString("server",server).putString("user",user).putString("pass",pass).apply()
    runOnUiThread{cache.clear();categoryCache.clear();allCache.clear();loading.clear();home()}
    preloadInitial()
   }catch(e:Exception){
    runOnUiThread{login(if(auto)"Não foi possível reconectar. Entre novamente." else e.message?:"Falha na conexão.")}
   }
  }
 }
 private fun preloadInitial(){
  listOf("live","movie","series").forEach{t->
   val metaKey="meta:$t"
   if(!loading.add(metaKey))return@forEach
   preload.execute{
    try{
     val ca=if(t=="live")"get_live_categories" else if(t=="movie")"get_vod_categories" else "get_series_categories"
     val ac=if(t=="live")"get_live_streams" else if(t=="movie")"get_vod_streams" else "get_series"
     val cats=JSONArray(http(api(ca)))
     cache[t]=cats to JSONArray()
     runOnUiThread{if(area!=null&&currentType==t&&section!="Início")showCatalog(area!!,sections.firstOrNull{it.name==section}?:return@runOnUiThread)}
     val firstId=cats.optJSONObject(0)?.optString("category_id").orEmpty()
     if(firstId.isNotBlank()){
      val key="$t:$firstId"
      if(loading.add(key)){
       try{
        val data=JSONArray(http(api(ac,"&category_id="+enc(firstId))))
        categoryCache[key]=data
        cache[t]=cats to data
       }finally{loading.remove(key)}
      }
     }
     runOnUiThread{if(area!=null&&currentType==t&&section!="Início")showCatalog(area!!,sections.firstOrNull{it.name==section}?:return@runOnUiThread)}
    }catch(_:Exception){
     // O pré-carregamento não bloqueia a entrada nem a navegação.
    }finally{loading.remove(metaKey)}
   }
  }
 }
 private data class Sec(val name:String,val type:String)
 private val sections=listOf(Sec("Início","home"),Sec("TV ao vivo","live"),Sec("Filmes","movie"),Sec("Séries","series"),Sec("Animes","anime"),Sec("Documentários","docs"),Sec("Infantil","kids"),Sec("Minha lista","favorites"),Sec("Buscar","search"))
 private fun home(){section="Início";val r=root();val h=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL};h.addView(label("NEON PLAY",26f,white,true),LinearLayout.LayoutParams(0,-2,1f));h.addView(label("3.0",12f,blue,true));h.addView(btn("⚙"){settings()},LinearLayout.LayoutParams(-2,dp(44)).apply{leftMargin=dp(8)});r.addView(h);r.addView(label("SEU UNIVERSO DE ENTRETENIMENTO",10f,muted,true).apply{setPadding(0,dp(8),0,dp(14))})
  val body=LinearLayout(this).apply{orientation=0};val menu=LinearLayout(this).apply{orientation=1};val ms=ScrollView(this).apply{addView(menu)};val a=LinearLayout(this).apply{orientation=1};val cs=ScrollView(this).apply{addView(a)}
  body.addView(ms,LinearLayout.LayoutParams(dp(155),-1));body.addView(cs,LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(12)});r.addView(body,LinearLayout.LayoutParams(-1,0,1f))
  sections.forEach{sec->menu.addView(btn(sec.name){open(sec)},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})};menu.addView(btn("Configurações"){settings()});area=a;setContentView(r);renderHome(a)}
 private fun open(s:Sec){section=s.name;currentType=if(s.type in listOf("anime","docs","kids"))"movie" else s.type;val a=area?:return;when(s.type){"home"->renderHome(a);"favorites"->{a.removeAllViews();a.addView(label("MINHA LISTA",22f,white,true));a.addView(label("Sua lista pessoal será habilitada em uma próxima atualização.",14f,muted))};"search"->search(a);else->catalog(a,s)}}
 private fun renderHome(a:LinearLayout){
  a.removeAllViews()
  val hero=LinearLayout(this).apply{
   orientation=1;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(22),dp(20),dp(22),dp(20))
   background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(0,91,157),Color.rgb(8,34,59),Color.rgb(7,17,29))).apply{cornerRadius=dp(20).toFloat()}
  }
  hero.addView(label("NEON PLAY  •  BLACK PREMIUM",10f,Color.rgb(177,224,255),true))
  hero.addView(label("Seu entretenimento\nem um só lugar",27f,white,true).apply{setPadding(0,dp(8),0,dp(6))})
  hero.addView(label("Filmes, séries e canais com acesso simples e navegação fluida.",12f,Color.rgb(220,235,248)))
  hero.addView(btn("EXPLORAR FILMES  ›"){open(sections.first{it.type=="movie"})},LinearLayout.LayoutParams(dp(190),dp(44)).apply{topMargin=dp(13)})
  a.addView(hero,LinearLayout.LayoutParams(-1,dp(190)).apply{bottomMargin=dp(14)})
  val status=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(14),dp(11),dp(14),dp(11));background=bgd(Color.rgb(9,27,43),12,Color.rgb(23,67,99))}
  status.addView(label("●  CONECTADO",11f,Color.rgb(73,190,255),true),LinearLayout.LayoutParams(0,-2,1f))
  status.addView(label(if(user.isBlank())"Servidor ativo" else "Conta: "+user,10f,muted))
  a.addView(status,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(18)})
  a.addView(label("EXPLORE O NEON PLAY",12f,muted,true).apply{setPadding(dp(2),0,0,dp(8))})
  val grid=GridLayout(this).apply{columnCount=if(resources.configuration.smallestScreenWidthDp<400)1 else 2}
  val cards=listOf(
   Triple("TV ao vivo","Canais e programação","◉"),Triple("Filmes","Novidades e catálogo","▶"),
   Triple("Séries","Temporadas e episódios","▣"),Triple("Animes","Animações e aventuras","✦"),
   Triple("Documentários","Conhecimento e histórias","◎"),Triple("Infantil","Conteúdo para crianças","★"),
   Triple("Minha lista","Seus conteúdos salvos","♡"),Triple("Buscar","Encontre um título","⌕")
  )
  cards.forEach{(name,sub,icon)->
   val sec=sections.first{it.name==name}
   grid.addView(homeCard(icon,name,sub){open(sec)},GridLayout.LayoutParams().apply{
    width=0;height=dp(104);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);setMargins(dp(4),dp(4),dp(4),dp(6))
   })
  }
  a.addView(grid)
 }
 private fun homeCard(icon:String,title:String,subtitle:String,action:()->Unit)=LinearLayout(this).apply{
  orientation=1;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(14),dp(11),dp(12),dp(11))
  background=bgd(Color.rgb(12,27,42),15,Color.rgb(29,58,82));isFocusable=true;isClickable=true
  addView(label(icon,22f,blue,true))
  addView(label(title,14f,white,true).apply{setPadding(0,dp(4),0,dp(2))})
  addView(label(subtitle,10f,muted))
  setOnClickListener{action()}
  setOnFocusChangeListener{v,focused->v.background=bgd(if(focused)Color.rgb(13,58,91)else Color.rgb(12,27,42),15,if(focused)blue else Color.rgb(29,58,82))}
 }
 private fun catalog(a:LinearLayout,s:Sec){
  val t=if(s.type in listOf("anime","docs","kids"))"movie" else s.type
  val cached=cache[t]
  if(cached!=null&&cached.first.length()>0){categories=cached.first;streams=cached.second;showCatalog(a,s);return}
  a.removeAllViews();a.addView(label("Preparando "+s.name+"...",16f,white,true))
  val metaKey="meta:$t"
  if(!loading.add(metaKey))return
  preload.execute{
   try{
    val ca=if(t=="live")"get_live_categories" else if(t=="movie")"get_vod_categories" else "get_series_categories"
    val cats=JSONArray(http(api(ca)));cache[t]=cats to JSONArray()
    runOnUiThread{if(area===a&&section==s.name)showCatalog(a,s)}
   }catch(_:Exception){
    runOnUiThread{if(area===a&&section==s.name){a.removeAllViews();a.addView(label("Não foi possível carregar as categorias. Tente novamente.",14f,muted))}}
   }finally{loading.remove(metaKey)}
  }
 }
 private fun showCatalog(a:LinearLayout,s:Sec){
  val t=if(s.type in listOf("anime","docs","kids"))"movie" else s.type
  val cached=cache[t]?:return
  categories=cached.first;streams=cached.second
  a.removeAllViews()
  a.addView(label(s.name.uppercase(),21f,white,true).apply{setPadding(0,0,0,dp(10))})
  val row=LinearLayout(this).apply{orientation=0}
  val hs=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(row)}
  row.addView(btn("Todas"){items(a,s,null)})
  for(i in 0 until categories.length()){
   val c=categories.optJSONObject(i)?:continue
   row.addView(btn(c.optString("category_name")){items(a,s,c.optString("category_id"))},LinearLayout.LayoutParams(-2,-2).apply{leftMargin=dp(6)})
  }
  a.addView(hs,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
  val firstId=categories.optJSONObject(0)?.optString("category_id").orEmpty()
  items(a,s,firstId.ifBlank{null})
 }
 private fun matches(it:JSONObject,s:Sec):Boolean{val n=it.optString("name").lowercase();return when(s.type){"anime"->n.contains("anime")||n.contains("animação japonesa");"docs"->n.contains("document")||n.contains("documentário")||n.contains("documentario");"kids"->n.contains("kids")||n.contains("infantil")||n.contains("desenho")||n.contains("cartoon");else->true}}
 private fun items(a:LinearLayout,s:Sec,cat:String?){
  val t=if(s.type in listOf("anime","docs","kids"))"movie" else s.type
  val categoryId=cat.orEmpty()
  val key="$t:\${if(categoryId.isBlank())"all" else categoryId}"
  val data=if(categoryId.isBlank())allCache[t] else categoryCache[key]?:cache[t]?.second?.takeIf{it.length()>0&&it.optJSONObject(0)?.optString("category_id")==categoryId}
  if(data==null){
   while(a.childCount>2)a.removeViewAt(2)
   a.addView(label(if(categoryId.isBlank())"Carregando catálogo..." else "Carregando categoria...",13f,muted).apply{setPadding(dp(8),dp(18),0,0)})
   if(loading.add(key)){
    preload.execute{
     try{
      val ac=if(t=="live")"get_live_streams" else if(t=="movie")"get_vod_streams" else "get_series"
      val extra=if(categoryId.isBlank())"" else "&category_id="+enc(categoryId)
      val result=JSONArray(http(api(ac,extra)))
      if(categoryId.isBlank())allCache[t]=result else categoryCache[key]=result
      runOnUiThread{if(area===a&&section==s.name)items(a,s,cat)}
     }catch(_:Exception){
      runOnUiThread{if(area===a&&section==s.name){while(a.childCount>2)a.removeViewAt(2);a.addView(label("Falha ao carregar. Verifique a conexão e tente novamente.",13f,muted))}}
     }finally{loading.remove(key)}
    }
   }
   return
  }
  while(a.childCount>2)a.removeViewAt(2)
  val l=LinearLayout(this).apply{orientation=1}
  val sc=ScrollView(this);sc.addView(l);a.addView(sc,LinearLayout.LayoutParams(-1,0,1f));var n=0
  for(i in 0 until data.length()){
   val obj=data.optJSONObject(i)?:continue
   if(!matches(obj,s))continue
   n++
   val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),dp(14),dp(12),dp(14));background=bgd(panel,10);isFocusable=true}
   row.addView(label(obj.optString("name","Conteúdo"),15f,white,true),LinearLayout.LayoutParams(0,-2,1f))
   row.addView(label("›",24f,blue,true))
   row.setOnClickListener{if(currentType=="series")seriesInfo(obj)else play(obj,currentType)}
   l.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(6)})
  }
  if(n==0)l.addView(label("Nenhum conteúdo encontrado.",14f,muted))
 }
 private fun search(a:LinearLayout){a.removeAllViews();a.addView(label("BUSCAR CONTEÚDO",21f,white,true));val q=input("Digite o nome");a.addView(q);val res=LinearLayout(this).apply{orientation=1};val sc=ScrollView(this);sc.addView(res);a.addView(sc,LinearLayout.LayoutParams(-1,0,1f));a.addView(btn("PESQUISAR"){res.removeAllViews();val term=q.text.toString().lowercase();listOf("live","movie","series").forEach{t->val data=allCache[t]?:cache[t]?.second?:JSONArray();for(i in 0 until data.length()){val item=data.optJSONObject(i)?:continue;if(item.optString("name").lowercase().contains(term))res.addView(btn(item.optString("name")){if(t=="series")seriesInfo(item)else play(item,t)})}}})}
 private fun seriesInfo(item:JSONObject){val id=item.optString("series_id");splash();io.execute{try{val data=JSONObject(http(api("get_series_info","&series_id="+enc(id))));val eps=data.optJSONObject("episodes")?:JSONObject();val choices=ArrayList<JSONObject>();val keys=eps.keys().asSequence().toList().sortedBy{it.toIntOrNull()?:0};keys.forEach{k->val ar=eps.optJSONArray(k)?:return@forEach;for(i in 0 until ar.length())ar.optJSONObject(i)?.let{if(!it.has("season"))it.put("season",k);choices.add(it)}};runOnUiThread{val names=choices.map{"T"+it.optString("season","?")+" • E"+it.optString("episode_num","?")+" • "+it.optString("title","Episódio")}.toTypedArray();AlertDialog.Builder(this).setTitle(item.optString("name")).setItems(names){_,w->play(choices[w],"series")}.setNegativeButton("Voltar"){_,_->home()}.show()}}catch(_:Exception){runOnUiThread{home();Toast.makeText(this,"Falha ao carregar episódios.",Toast.LENGTH_LONG).show()}}}}
 private fun key(t:String,id:String):String{val raw=server.lowercase()+"|"+user.lowercase()+"|"+t+"|"+id;return "resume_"+MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString(""){"%02x".format(it)}}
 private fun play(obj:JSONObject,t:String){
  val id=obj.optString(if(t=="series")"id" else "stream_id")
  val ext=obj.optString("container_extension","mp4").ifBlank{"mp4"}
  val url=when(t){"live"->server+"/live/"+enc(user)+"/"+enc(pass)+"/"+id+".ts";"movie"->server+"/movie/"+enc(user)+"/"+enc(pass)+"/"+id+"."+ext;else->server+"/series/"+enc(user)+"/"+enc(pass)+"/"+id+"."+ext}
  val k=key(t,id);val pos=prefs.getLong(k,0L)
  if(t!="live"&&pos>15000L){
   val season=if(t=="series")"Temporada "+obj.optString("season","?")+" • Episódio "+obj.optString("episode_num","?")+" - " else ""
   val message=season+obj.optString("name")+" - posição "+(pos/60000)+" min e "+((pos/1000)%60)+" s"
   AlertDialog.Builder(this).setTitle("Deseja continuar de onde parou?").setMessage(message)
    .setPositiveButton("Continuar"){_,_->openPlayer(url,obj.optString("name"),k,pos)}
    .setNegativeButton("Voltar ao início"){_,_->prefs.edit().remove(k).apply();openPlayer(url,obj.optString("name"),k,0L)}.show()
  }else openPlayer(url,obj.optString("name"),if(t=="live")"" else k,0L)
 }
 private val save=object:Runnable{override fun run(){player?.let{p->resumeKey?.let{k->if(p.currentPosition>0)prefs.edit().putLong(k,p.currentPosition).apply()}};if(player!=null)handler.postDelayed(this,5000)}}
 private fun openPlayer(url:String,title:String,k:String,pos:Long){releasePlayer();resumeKey=k.ifBlank{null};val r=root();r.addView(label(title,18f,white,true));playerView=PlayerView(this).apply{useController=true;setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)};r.addView(playerView,LinearLayout.LayoutParams(-1,0,1f));r.addView(btn("VOLTAR AO CATÁLOGO"){releasePlayer();home()});setContentView(r)
  val factory=DefaultHttpDataSource.Factory().setUserAgent("NeonPlay/3.1").setConnectTimeoutMs(12000).setReadTimeoutMs(22000).setAllowCrossProtocolRedirects(true);val load=DefaultLoadControl.Builder().setBufferDurationsMs(12000,45000,1500,3000).setPrioritizeTimeOverSizeThresholds(true).build()
  player=ExoPlayer.Builder(this).setLoadControl(load).setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(factory)).build().also{p->playerView?.player=p;p.addListener(object:Player.Listener{override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED)resumeKey?.let{prefs.edit().remove(it).apply()}}});p.setMediaItem(MediaItem.fromUri(url),pos);p.prepare();p.playWhenReady=true};handler.postDelayed(save,5000)}
 private fun releasePlayer(){handler.removeCallbacks(save);player?.let{p->resumeKey?.let{k->if(p.currentPosition>0)prefs.edit().putLong(k,p.currentPosition).apply()};p.release()};playerView?.player=null;player=null;playerView=null;resumeKey=null}
 private fun settings(){val r=root();r.addView(label("CONFIGURAÇÕES",24f,white,true));r.addView(label("Servidor: "+server,14f,muted));r.addView(btn("ALTERAR SERVIDOR / LOGIN"){login()});r.addView(btn("LIMPAR DADOS DE ACESSO"){prefs.edit().clear().apply();server="";user="";pass="";cache.clear();login()});r.addView(btn("VOLTAR AO INÍCIO"){home()});setContentView(r)}
 override fun onKeyDown(code:Int,event:KeyEvent?):Boolean{if(code==KeyEvent.KEYCODE_BACK){if(player!=null){releasePlayer();home();return true};if(section!="Início"){home();return true}};return super.onKeyDown(code,event)}
 override fun onDestroy(){releasePlayer();io.shutdown();preload.shutdownNow();super.onDestroy()}
}