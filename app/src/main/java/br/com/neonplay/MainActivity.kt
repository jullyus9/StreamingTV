package br.com.neonplay
import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.view.animation.AccelerateDecelerateInterpolator
import android.app.Activity
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.util.LruCache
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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@UnstableApi
class MainActivity : Activity() {
 private val bg=Color.rgb(3,8,15); private val panel=Color.rgb(10,20,33); private val blue=Color.rgb(0,174,255); private val white=Color.WHITE; private val muted=Color.rgb(151,174,197)
 private val io=Executors.newSingleThreadExecutor(); private val workers=Executors.newFixedThreadPool(2); private val imageWorkers=Executors.newFixedThreadPool(3); private val handler=Handler(Looper.getMainLooper())
 private lateinit var prefs:android.content.SharedPreferences
 private var server=""; private var user=""; private var pass=""; private var player:ExoPlayer?=null; private var playerView:PlayerView?=null; private var channelOverlay:TextView?=null; private var resumeKey:String?=null
 private var currentType="live"; private var section="Início"; private var selectedCategory=""; private var selectedCategoryName=""; private var liveItems=JSONArray(); private var liveIndex=-1; private var lastLiveChannelId=""; private var isLivePlayback=false; private val cache=ConcurrentHashMap<String,JSONArray>(); private val loading=ConcurrentHashMap.newKeySet<String>(); private val posters=object : LruCache<String,android.graphics.Bitmap>(20*1024*1024) { override fun sizeOf(key:String,value:android.graphics.Bitmap):Int = value.byteCount }; private val imageLoads=ConcurrentHashMap.newKeySet<String>()
 private data class Sec(val name:String,val type:String)
 private val sections=listOf(Sec("INÍCIO","home"),Sec("TV AO VIVO","live"),Sec("FILMES","movie"),Sec("SÉRIES","series"),Sec("KIDS","kids"))
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);prefs=try{val k=MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();EncryptedSharedPreferences.create(this,"neon_credentials",k,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)}catch(_:Exception){getSharedPreferences("neon_credentials",MODE_PRIVATE)};server=prefs.getString("server","")?: "";user=prefs.getString("user","")?: "";pass=prefs.getString("pass","")?: "";splash();window.decorView.post{if(server.isNotBlank()&&user.isNotBlank()&&pass.isNotBlank())connect(true)else login()}}
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
 private fun api(a:String,extra:String="")=server+"/player_api.php?username="+enc(user)+"&password="+enc(pass)+(if(a.isNotEmpty())"&action="+enc(a)else"")+extra
 private fun http(u:String):String{
  val c=URL(u).openConnection() as HttpURLConnection
  c.connectTimeout=10000;c.readTimeout=18000;c.instanceFollowRedirects=true
  c.setRequestProperty("User-Agent","NewPlayer/3.6")
  c.setRequestProperty("Accept","application/json, text/plain, */*")
  return try{
   val code=c.responseCode
   val stream=if(code in 200..299)c.inputStream else c.errorStream
   val body=stream?.use{input->
    val out=java.io.ByteArrayOutputStream()
    val buffer=ByteArray(8192);var total=0;var n:Int
    while(input.read(buffer).also{n=it}!=-1){
     total+=n
     if(total>32*1024*1024)throw IllegalStateException("A resposta do servidor ultrapassou o limite de 32 MB.")
     out.write(buffer,0,n)
    }
    String(out.toByteArray(),Charsets.UTF_8)
   }.orEmpty()
   if(code !in 200..299)throw IllegalStateException("O servidor respondeu HTTP $code.")
   if(body.isBlank())throw IllegalStateException("O servidor respondeu vazio.")
   if(body.trimStart().startsWith("<"))throw IllegalStateException("O servidor retornou uma página HTML em vez de dados Xtream. Confira o endereço e a porta.")
   body
  }finally{c.disconnect()}
 }
 private fun normalizeServer(value:String):String{
  var base=value.trim().trimEnd('/')
  if(base.isBlank())throw IllegalArgumentException("Informe o endereço do servidor.")
  if(!base.startsWith("http://",true)&&!base.startsWith("https://",true))base="http://$base"
  if(base.endsWith("/player_api.php",true))base=base.dropLast("/player_api.php".length).trimEnd('/')
  val parsed=Uri.parse(base)
  if(parsed.host.isNullOrBlank()||parsed.scheme !in listOf("http","https"))throw IllegalArgumentException("Endereço do servidor inválido.")
  if(!parsed.query.isNullOrBlank()||!parsed.fragment.isNullOrBlank())throw IllegalArgumentException("Informe somente o endereço base do servidor, sem parâmetros.")
  return base
 }
 private fun isAuthenticated(info:JSONObject?):Boolean{
  val value=info?.opt("auth")
  return when(value){is Boolean->value;is Number->value.toInt()==1;else->value?.toString()?.trim()=="1"}
 }
 private fun bgd(c:Int,r:Int=12,stroke:Int=0)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
 private fun root()=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(10),dp(14),dp(10));setBackgroundColor(bg);layoutParams=ViewGroup.LayoutParams(-1,-1)}
 private fun label(s:String,z:Float=16f,c:Int=white,b:Boolean=false)=TextView(this).apply{text=s;textSize=z;setTextColor(c);if(b)setTypeface(null,Typeface.BOLD)}
 private fun btn(s:String,action:()->Unit)=TextView(this).apply{text=s;textSize=if(resources.configuration.smallestScreenWidthDp<600)12f else 14f;gravity=Gravity.CENTER;setTextColor(white);isFocusable=true;setPadding(dp(12),dp(10),dp(12),dp(10));background=bgd(Color.rgb(18,34,52),10,Color.rgb(35,57,79));setOnClickListener{action()};setOnFocusChangeListener{v,f->v.background=bgd(if(f)Color.rgb(0,75,132)else Color.rgb(18,34,52),10,if(f)blue else Color.rgb(35,57,79))}}
 private fun input(h:String,v:String="",secret:Boolean=false)=EditText(this).apply{hint=h;setText(v);setTextColor(white);setHintTextColor(muted);textSize=15f;setSingleLine(true);setPadding(dp(14),dp(12),dp(14),dp(12));background=bgd(Color.rgb(7,14,23),12,Color.rgb(42,67,91));if(secret)inputType=129}
 private fun splash(){val f=FrameLayout(this).apply{setBackgroundColor(Color.rgb(3,8,15))};val glow=View(this).apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(0,83,150),Color.TRANSPARENT,Color.TRANSPARENT)).apply{cornerRadius=dp(220).toFloat()}};f.addView(glow,FrameLayout.LayoutParams(dp(420),dp(420),Gravity.CENTER));val center=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER};val logo=ImageView(this).apply{setImageResource(R.drawable.new_player_logo);scaleType=ImageView.ScaleType.FIT_CENTER};center.addView(logo,LinearLayout.LayoutParams(dp(148),dp(148)));center.addView(label("NEW PLAYER",32f,white,true).apply{gravity=Gravity.CENTER;letterSpacing=.2f},LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(18)});center.addView(label("YOUR SCREEN. YOUR UNIVERSE.",10f,muted,true).apply{gravity=Gravity.CENTER;letterSpacing=.16f},LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(8)});val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{isIndeterminate=true;indeterminateTintList=android.content.res.ColorStateList.valueOf(blue)};center.addView(progress,LinearLayout.LayoutParams(dp(116),dp(3)).apply{topMargin=dp(26)});f.addView(center,FrameLayout.LayoutParams(-1,-1));setContentView(f);val pulse=ObjectAnimator.ofFloat(logo,View.ALPHA,.72f,1f).apply{duration=1250;repeatCount=ObjectAnimator.INFINITE;repeatMode=ObjectAnimator.REVERSE;interpolator=AccelerateDecelerateInterpolator()};pulse.start()}
 private fun login(msg:String=""){val r=root().apply{gravity=Gravity.CENTER};val card=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(24),dp(22),dp(24));background=bgd(panel,22,Color.rgb(30,65,98))};card.addView(ImageView(this).apply{setImageResource(R.drawable.new_player_logo)},LinearLayout.LayoutParams(dp(66),dp(66)));card.addView(label("NEW PLAYER",27f,white,true));card.addView(label("Conecte-se para acessar seu conteúdo",14f,muted).apply{setPadding(0,dp(5),0,dp(18))});card.addView(label("ENDEREÇO DO SERVIDOR",11f,muted,true));val s=input("https://servidor:porta",server);val u=input("Seu usuário",user);val p=input("Sua senha",pass,true);listOf(s,u,p).forEach{card.addView(it,LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(10)})};if(msg.isNotBlank())card.addView(label(msg,12f,Color.rgb(255,130,130)));card.addView(btn("CONECTAR AO NEW PLAYER"){server=s.text.toString().trim().trimEnd('/');user=u.text.toString().trim();pass=p.text.toString();if(server.isBlank()||user.isBlank()||pass.isBlank())login("Preencha os três campos.")else connect(false)},LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(18)});card.addView(label("Acesso salvo neste aparelho para as próximas conexões.",11f,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(14),0,0)});r.addView(card,LinearLayout.LayoutParams(-1,-2).apply{width=dp(460);gravity=Gravity.CENTER});setContentView(r);s.requestFocus()}
 private fun connect(auto:Boolean){if(auto)splash();io.execute{try{server=normalizeServer(server);val info=JSONObject(http(api(""))).optJSONObject("user_info");if(!isAuthenticated(info))error("Acesso não autorizado. Confira usuário, senha e validade da conta.");prefs.edit().putString("server",server).putString("user",user).putString("pass",pass).apply();runOnUiThread{cache.clear();loading.clear();home()}}catch(e:Exception){runOnUiThread{login(if(auto)"Não foi possível reconectar. Entre novamente." else e.message?:"Falha na conexão.")}}}}
 private fun endpoint(t:String)=when(t){"live"->"get_live_categories";"series"->"get_series_categories";else->"get_vod_categories"}
 private fun streamEndpoint(t:String)=when(t){"live"->"get_live_streams";"series"->"get_series";else->"get_vod_streams"}
 private fun ckey(t:String,id:String)="items:$t:$id"
 private fun loadCategories(t:String,done:(JSONArray)->Unit){val k="cats:$t";cache[k]?.let{done(it);return};if(!loading.add(k)){handler.postDelayed({loadCategories(t,done)},180);return};workers.execute{try{val a=JSONArray(http(api(endpoint(t))));cache[k]=a;runOnUiThread{done(a)}}catch(e:Exception){runOnUiThread{Toast.makeText(this,"Falha ao carregar categorias: "+(e.message?:"erro desconhecido"),Toast.LENGTH_LONG).show();done(JSONArray())}}finally{loading.remove(k)}}}
 private fun loadItems(t:String,id:String,done:(JSONArray)->Unit){val k=ckey(t,id);cache[k]?.let{done(it);return};if(!loading.add(k)){handler.postDelayed({loadItems(t,id,done)},180);return};workers.execute{try{val extra=if(id.isBlank())"" else "&category_id="+enc(id);val a=JSONArray(http(api(streamEndpoint(t),extra)));cache[k]=a;runOnUiThread{done(a)}}catch(e:Exception){runOnUiThread{Toast.makeText(this,"Falha ao carregar conteúdo: "+(e.message?:"erro desconhecido"),Toast.LENGTH_LONG).show();done(JSONArray())}}finally{loading.remove(k)}}}
 private fun topBar():LinearLayout{val bar=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(3),dp(2),dp(3),dp(5))};bar.addView(ImageView(this).apply{setImageResource(R.drawable.new_player_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(38),dp(38)));bar.addView(label("NEW PLAYER",18f,white,true),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(8)});bar.addView(btn("⚙"){settings()},LinearLayout.LayoutParams(dp(42),dp(38)));return bar}
 private fun topNavigation():LinearLayout{
  val nav=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(2),dp(3),dp(2),dp(8));descendantFocusability=ViewGroup.FOCUS_AFTER_DESCENDANTS;isFocusable=false}
  sections.forEachIndexed{index,sec->
   val active=sec.type==currentType
   val item=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;isFocusable=true;isFocusableInTouchMode=false;isClickable=true;setPadding(dp(6),0,dp(6),0)}
   item.addView(label(sec.name,if(resources.configuration.smallestScreenWidthDp<600)10.5f else 13f,if(active)blue else Color.rgb(202,216,232),active).apply{gravity=Gravity.CENTER;setPadding(dp(3),dp(9),dp(3),dp(9));letterSpacing=.025f})
   item.addView(View(this).apply{setBackgroundColor(if(active)blue else Color.TRANSPARENT)},LinearLayout.LayoutParams(if(active)dp(42) else dp(12),dp(3)))
   item.setOnClickListener{openSection(sec)}
   item.setOnFocusChangeListener{v,focused->v.alpha=if(focused)1f else .78f;v.scaleX=if(focused)1.07f else 1f;v.scaleY=if(focused)1.07f else 1f;v.background=if(focused)bgd(Color.rgb(9,35,59),9,blue)else bgd(bg,9)}
   if(index>0)item.nextFocusLeftId=View.NO_ID
   nav.addView(item,LinearLayout.LayoutParams(0,-2,1f))
  }
  nav.post{if(nav.childCount>0&&nav.getChildAt(0).hasFocusable())nav.getChildAt(0).requestFocus()}
  return nav
 }
 private fun home(){section="Início";currentType="home";val r=root();r.addView(topBar());r.addView(topNavigation());val sc=ScrollView(this);val body=LinearLayout(this).apply{orientation=1;setPadding(dp(4),dp(8),dp(4),dp(18))};sc.addView(body);r.addView(sc,LinearLayout.LayoutParams(-1,0,1f));val intro=LinearLayout(this).apply{orientation=1;setPadding(dp(8),dp(8),dp(8),dp(16))};intro.addView(label("A SUA PRÓXIMA HISTÓRIA COMEÇA AQUI",if(resources.configuration.smallestScreenWidthDp<600)16f else 23f,white,true));intro.addView(label("Descubra. Escolha. Aproveite.",12f,muted).apply{setPadding(0,dp(6),0,0)});body.addView(intro);addFeaturedSection(body,"movie","FILMES PARA DESCOBRIR");addFeaturedSection(body,"series","SÉRIES PARA MARATONAR");}
 private fun addFeaturedSection(body:LinearLayout,t:String,title:String){
  val strip=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  val scroller=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;clipToPadding=false;addView(strip)}
  body.addView(scroller,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(13);topMargin=dp(5)})
  loadCategories(t){categories->
   if(categories.length()==0){body.removeView(scroller);return@loadCategories}
   val first=(0 until categories.length()).asSequence().mapNotNull{categories.optJSONObject(it)}.firstOrNull{it.optString("category_id").isNotBlank()}
   if(first==null){body.removeView(scroller);return@loadCategories}
   loadItems(t,first.optString("category_id")){items->
    val chosen=(0 until items.length()).mapNotNull{items.optJSONObject(it)}.take(5)
    if(chosen.isEmpty()){body.removeView(scroller);return@loadItems}
    chosen.forEach{item->
     val banner=FrameLayout(this).apply{background=bgd(Color.rgb(13,23,37),14,Color.rgb(28,58,88));isFocusable=true;isClickable=true;clipToOutline=true}
     val image=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription=item.optString("name","Destaque");background=bgd(Color.rgb(13,23,37),14)}
     banner.addView(image,FrameLayout.LayoutParams(-1,-1));loadPoster(item,image,900,520)
     banner.setOnFocusChangeListener{v,focused->v.background=bgd(Color.rgb(13,23,37),14,if(focused)blue else Color.rgb(28,58,88));v.scaleX=if(focused)1.025f else 1f;v.scaleY=if(focused)1.025f else 1f}
     banner.setOnClickListener{showDetails(item,t)}
     strip.addView(banner,LinearLayout.LayoutParams(dp(300),dp(168)).apply{rightMargin=dp(12)})
    }
   }
  }
 }

 private fun openSection(sec:Sec){section=sec.name;currentType=sec.type;if(sec.type=="home"){home();return};showBrowser(sec)}
 private fun typeFor(sec:Sec)=if(sec.type in listOf("kids","anime","docs"))"movie" else sec.type
 private val selectedCategories=ConcurrentHashMap<String,String>()
 private fun showBrowser(sec:Sec){
  val t=typeFor(sec);section=sec.name;currentType=sec.type
  val r=root();r.addView(topBar());r.addView(topNavigation())
  val body=LinearLayout(this).apply{orientation=0}
  val catScroll=ScrollView(this).apply{isFillViewport=true;isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER}
  val catList=LinearLayout(this).apply{orientation=1;setPadding(dp(2),dp(5),dp(4),dp(8))}
  catScroll.addView(catList)
  val right=FrameLayout(this)
  val leftWidth=if(resources.configuration.smallestScreenWidthDp<400)dp(94) else dp(116)
  body.addView(catScroll,LinearLayout.LayoutParams(leftWidth,-1))
  body.addView(right,LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(6)})
  r.addView(body,LinearLayout.LayoutParams(-1,0,1f));setContentView(r)
  right.addView(label("CARREGANDO CATEGORIAS",11f,muted).apply{gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1))
  loadCategories(t){cats->
   catList.removeAllViews()
   val valid=(0 until cats.length()).mapNotNull{cats.optJSONObject(it)}.filter{it.optString("category_id").isNotBlank()}
   if(valid.isEmpty()){
    right.removeAllViews();right.addView(label("Não foi possível carregar as categorias. Verifique a conexão com o servidor.",13f,muted).apply{gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1));return@loadCategories
   }
   fun selectCategory(c:JSONObject){
    val id=c.optString("category_id");val name=c.optString("category_name","Categoria")
    selectedCategory=id;selectedCategoryName=name;selectedCategories[t]=id
    for(j in 0 until catList.childCount){
     val v=catList.getChildAt(j);val active=v.tag==id
     v.background=bgd(if(active)Color.rgb(0,91,157)else Color.rgb(13,25,39),8,if(active)blue else Color.rgb(27,47,67))
     if(v is TextView)v.setTextColor(if(active)white else Color.rgb(184,202,220))
    }
    showCategoryContents(sec,t,id,name,right)
   }
   valid.forEach{c->
    val id=c.optString("category_id")
    val item=TextView(this).apply{
     text=c.optString("category_name","Categoria");tag=id
     textSize=if(resources.configuration.smallestScreenWidthDp<400)10.5f else 12f
     setTextColor(Color.rgb(184,202,220));gravity=Gravity.CENTER_VERTICAL;maxLines=2
     ellipsize=android.text.TextUtils.TruncateAt.END;isFocusable=true;isClickable=true
     setPadding(dp(8),dp(10),dp(5),dp(10));background=bgd(Color.rgb(13,25,39),8,Color.rgb(27,47,67))
     setOnClickListener{selectCategory(c)}
     setOnFocusChangeListener{v,focused->
      if(focused){v.background=bgd(Color.rgb(0,91,157),8,blue);(v as TextView).setTextColor(white)}
      else if(v.tag!=selectedCategory){v.background=bgd(Color.rgb(13,25,39),8,Color.rgb(27,47,67));(v as TextView).setTextColor(Color.rgb(184,202,220))}
     }
     setOnKeyListener{_,key,event->if(event.action==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_RIGHT){right.requestFocus();true}else false}
    }
    catList.addView(item,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(5)})
   }
   val chosen=valid.firstOrNull{it.optString("category_id")==selectedCategories[t]}?:valid.first()
   selectCategory(chosen)
   catList.post{(0 until catList.childCount).map{catList.getChildAt(it)}.firstOrNull{it.tag==chosen.optString("category_id")}?.requestFocus()}
  }
 }
 private fun showCategoryContents(sec:Sec,t:String,id:String,name:String,right:FrameLayout){
  right.removeAllViews()
  right.addView(label(name.uppercase(),11f,blue,true).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(dp(7),0,0,dp(5))},FrameLayout.LayoutParams(-1,dp(30),Gravity.TOP))
  val content=FrameLayout(this);right.addView(content,FrameLayout.LayoutParams(-1,-1).apply{topMargin=dp(30)})
  content.addView(label("CARREGANDO CONTEÚDO",11f,muted).apply{gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1))
  loadItems(t,id){items->
   if(section!=sec.name||selectedCategories[t]!=id)return@loadItems
   content.removeAllViews()
   if(t=="live"){
    liveItems=items
    if(items.length()==0){content.addView(label("Nenhum canal nesta categoria.",13f,muted).apply{gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1));return@loadItems}
    val list=ListView(this).apply{
     divider=android.graphics.drawable.ColorDrawable(Color.rgb(28,48,67));dividerHeight=dp(1)
     isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER
     adapter=object:BaseAdapter(){
      override fun getCount()=items.length()
      override fun getItem(position:Int):Any=items.optJSONObject(position)?:JSONObject()
      override fun getItemId(position:Int)=position.toLong()
      override fun getView(position:Int,convertView:View?,parent:ViewGroup?):View{
       val o=items.optJSONObject(position)?:JSONObject()
       return TextView(this@MainActivity).apply{
        text=o.optString("name","Canal");textSize=if(resources.configuration.smallestScreenWidthDp<400)11f else 13f
        setTextColor(white);gravity=Gravity.CENTER_VERTICAL;setPadding(dp(9),dp(10),dp(5),dp(10))
        maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END;isFocusable=true
        background=bgd(Color.rgb(13,25,39),7,Color.rgb(27,47,67))
        setOnFocusChangeListener{v,f->v.background=bgd(if(f)Color.rgb(0,91,157)else Color.rgb(13,25,39),7,if(f)blue else Color.rgb(27,47,67))}
       }
      }
     }
     setOnItemClickListener{_,_,position,_->val o=items.optJSONObject(position)?:return@setOnItemClickListener;liveIndex=position;lastLiveChannelId=o.optString("stream_id");play(o,"live")}
    }
    content.addView(list,FrameLayout.LayoutParams(-1,-1));list.post{list.setSelection(0);list.requestFocus()}
   }else{
    val visible=ArrayList<JSONObject>()
    for(i in 0 until items.length()){val o=items.optJSONObject(i)?:continue;if(matchesContent(o,sec.type))visible.add(o)}
    if(visible.isEmpty()){content.addView(label("Nenhum conteúdo encontrado nesta categoria.",13f,muted).apply{gravity=Gravity.CENTER},FrameLayout.LayoutParams(-1,-1));return@loadItems}
    val grid=GridView(this).apply{
     numColumns=if(resources.configuration.smallestScreenWidthDp<400)3 else 5
     verticalSpacing=dp(8);horizontalSpacing=dp(5);stretchMode=GridView.STRETCH_COLUMN_WIDTH
     isVerticalScrollBarEnabled=false
     adapter=object:BaseAdapter(){
      override fun getCount()=visible.size
      override fun getItem(position:Int):Any=visible[position]
      override fun getItemId(position:Int)=visible[position].optString("stream_id",position.toString()).hashCode().toLong()
      override fun getView(position:Int,convertView:View?,parent:ViewGroup?):View=posterCard(visible[position],t)
     }
     setOnItemClickListener{_,_,position,_->showDetails(visible[position],t)}
    }
    content.addView(grid,FrameLayout.LayoutParams(-1,-1));grid.post{grid.getChildAt(0)?.requestFocus()}
   }
  }
 }
 private fun matchesContent(o:JSONObject,t:String):Boolean=true
 private fun posterCard(o:JSONObject,t:String,showTitle:Boolean=true,direct:Boolean=false):View{val card=LinearLayout(this).apply{orientation=1;setPadding(dp(4),dp(4),dp(4),dp(7));background=bgd(Color.rgb(9,18,29),13,Color.rgb(35,62,86));isFocusable=true;isFocusableInTouchMode=false;isClickable=true;clipToOutline=true};val image=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;background=bgd(Color.rgb(20,39,57),9,Color.rgb(48,83,112));clipToOutline=true;contentDescription=if(showTitle)o.optString("name","Conteúdo") else "Destaque"};card.addView(image,LinearLayout.LayoutParams(-1,dp(if(showTitle){if(resources.configuration.smallestScreenWidthDp<400)132 else 166}else 150)));if(showTitle)card.addView(label(o.optString("name","Sem título"),if(resources.configuration.smallestScreenWidthDp<400)9.5f else 11f,white,true).apply{maxLines=3;ellipsize=null;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(3),dp(7),dp(3),dp(2))});card.setOnFocusChangeListener{v,focused->v.animate().scaleX(if(focused)1.075f else 1f).scaleY(if(focused)1.075f else 1f).setDuration(150).start();v.elevation=if(focused)dp(12).toFloat() else dp(1).toFloat();v.background=bgd(Color.rgb(9,18,29),13,if(focused)blue else Color.rgb(35,62,86))};card.setOnClickListener{if(direct&&t=="movie")play(o,t)else showDetails(o,t)};loadPoster(o,image,if(showTitle)360 else 300,if(showTitle)540 else 450);return card}
 private fun loadPoster(o:JSONObject,image:ImageView,maxWidth:Int=280,maxHeight:Int=400){
  val url=o.optString("stream_icon").ifBlank{o.optString("cover")}.ifBlank{o.optString("movie_image")}
  if(url.isBlank())return
  val cacheKey="$url#$maxWidth"
  synchronized(posters){posters.get(cacheKey)?.let{image.setImageBitmap(it);return}}
  if(!imageLoads.add(cacheKey))return
  imageWorkers.execute{
   var connection:HttpURLConnection?=null
   try{
    connection=URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout=5000;connection.readTimeout=7000;connection.instanceFollowRedirects=true
    connection.setRequestProperty("User-Agent","NewPlayer/3.3")
    if(connection.contentLengthLong>8L*1024*1024)throw IllegalStateException("Imagem muito grande")
    val bytes=connection.inputStream.use{input->
     val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0;var n:Int
     while(input.read(buffer).also{n=it}!=-1){total+=n;if(total>8*1024*1024)throw IllegalStateException("Imagem excede o limite");out.write(buffer,0,n)}
     out.toByteArray()
    }
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
    var sample=1
    while(bounds.outWidth/sample>maxWidth||bounds.outHeight/sample>maxHeight)sample*=2
    val options=BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=android.graphics.Bitmap.Config.RGB_565}
    val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
    if(bitmap!=null){
     synchronized(posters){posters.put(cacheKey,bitmap)}
     runOnUiThread{if(!isFinishing&&!isDestroyed&&image.parent!=null)image.setImageBitmap(bitmap)}
    }
   }catch(_:Exception){}finally{connection?.disconnect();imageLoads.remove(cacheKey)}
  }
 }
 private fun showDetails(item:JSONObject,t:String){val id=item.optString(if(t=="series")"series_id" else "stream_id");val r=root();r.addView(topBar());r.addView(topNavigation());val sc=ScrollView(this);val body=LinearLayout(this).apply{orientation=1;setPadding(dp(12),dp(8),dp(12),dp(18))};val cover=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;setBackgroundColor(panel)};body.addView(cover,LinearLayout.LayoutParams(-1,dp(270)));cover.foreground=GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,intArrayOf(Color.rgb(5,9,16),Color.TRANSPARENT,Color.TRANSPARENT));loadPoster(item,cover,1400,850);body.addView(label(item.optString("name","Conteúdo"),26f,white,true).apply{setPadding(dp(2),dp(16),dp(2),dp(10))});val info=label("Carregando informações...",14f,Color.rgb(190,207,224)).apply{setPadding(dp(15),dp(14),dp(15),dp(16));background=bgd(Color.rgb(12,24,38),14,Color.rgb(30,59,84));gravity=Gravity.CENTER_VERTICAL};body.addView(info);val actions=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL};actions.addView(btn(if(t=="series")"▶  TEMPORADAS E EPISÓDIOS" else "▶  ASSISTIR"){if(t=="series")loadSeriesDetails(item,body)else play(item,t)},LinearLayout.LayoutParams(-2,dp(40)).apply{topMargin=dp(12);rightMargin=dp(9)});actions.addView(btn("VOLTAR"){showBrowser(sections.first{it.name==section})},LinearLayout.LayoutParams(-2,dp(40)).apply{topMargin=dp(12)});body.addView(actions);sc.addView(body);r.addView(sc,LinearLayout.LayoutParams(-1,0,1f));setContentView(r);val action=if(t=="series")"get_series_info" else "get_vod_info";val param=if(t=="series")"series_id" else "vod_id";workers.execute{try{val data=JSONObject(http(api(action,"&$param="+enc(id))));val d=data.optJSONObject("info")?:data;val plot=d.optString("plot").ifBlank{item.optString("plot")}.ifBlank{"Sinopse não fornecida pelo servidor."};val meta=listOf(d.optString("genre"),d.optString("releasedate"),d.optString("rating"),d.optString("duration")).filter{it.isNotBlank()&&it!="0"}.joinToString(" • ");runOnUiThread{info.text=(if(meta.isNotBlank())"$meta\n\n"else"")+plot}}catch(_:Exception){runOnUiThread{info.text=item.optString("plot","Informações adicionais não disponíveis.")}}}}
 private fun loadSeriesDetails(item:JSONObject,body:LinearLayout){val id=item.optString("series_id");body.removeViews(body.childCount-2,2);body.addView(label("TEMPORADAS",14f,blue,true).apply{setPadding(0,dp(16),0,dp(8))});workers.execute{try{val data=JSONObject(http(api("get_series_info","&series_id="+enc(id))));val eps=data.optJSONObject("episodes")?:JSONObject();val seasons=eps.keys().asSequence().toList().sortedBy{it.toIntOrNull()?:0};runOnUiThread{seasons.forEach{season->val group=LinearLayout(this).apply{orientation=1};body.addView(btn("TEMPORADA $season  ▾"){group.visibility=if(group.visibility==View.VISIBLE)View.GONE else View.VISIBLE},LinearLayout.LayoutParams(-2,dp(38)).apply{topMargin=dp(5)});group.visibility=View.GONE;body.addView(group);val arr=eps.optJSONArray(season)?:JSONArray();for(i in 0 until arr.length()){val ep=arr.optJSONObject(i)?:continue;if(!ep.has("season"))ep.put("season",season);group.addView(btn("EP "+ep.optString("episode_num",(i+1).toString())+" • "+ep.optString("title",ep.optString("name","Episódio"))){play(ep,"series")},LinearLayout.LayoutParams(-1,dp(38)).apply{topMargin=dp(3)})}}}}catch(_:Exception){runOnUiThread{Toast.makeText(this,"Não foi possível carregar as temporadas.",Toast.LENGTH_LONG).show()}}}}
 private fun key(t:String,id:String):String{val raw=server.lowercase()+"|"+user.lowercase()+"|"+t+"|"+id;return "resume_"+MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString(""){"%02x".format(it)}}
 private fun play(o:JSONObject,t:String){
  if(t=="live"){val id0=o.optString("stream_id");for(i in 0 until liveItems.length())if(liveItems.optJSONObject(i)?.optString("stream_id")==id0){liveIndex=i;break};lastLiveChannelId=id0}
  isLivePlayback=t=="live"
  val id=if(t=="series")o.optString("id").ifBlank{o.optString("stream_id")}else o.optString("stream_id")
  if(id.isBlank()){Toast.makeText(this,"Não foi possível identificar este conteúdo no servidor.",Toast.LENGTH_LONG).show();return}
  val rawExt=o.optString("container_extension").trim().trimStart('.').lowercase()
  val extensions=if(t=="live")listOf("ts")else (listOf(rawExt).filter{it.matches(Regex("[a-z0-9]{2,6}"))}+listOf("m3u8","mp4","mkv","ts")).distinct()
  val base=when(t){"live"->"live";"movie"->"movie";else->"series"}
  val urls=extensions.map{ext->server+"/"+base+"/"+enc(user)+"/"+enc(pass)+"/"+id+"."+ext}.distinct()
  val url=urls.first();val k=key(t,id);val pos=prefs.getLong(k,0L);val title=o.optString("name","Conteúdo")
  if(t!="live"&&pos>15000L)AlertDialog.Builder(this).setTitle("Continuar assistindo?").setMessage("Deseja continuar de onde parou?").setPositiveButton("Continuar"){_,_->openPlayer(url,title,k,pos,urls)}.setNegativeButton("Do início"){_,_->prefs.edit().remove(k).apply();openPlayer(url,title,k,0L,urls)}.show()
  else openPlayer(url,title,if(t=="live")""else k,0L,urls)
 }
 private val save=object:Runnable{override fun run(){player?.let{p->resumeKey?.let{k->if(p.currentPosition>0)prefs.edit().putLong(k,p.currentPosition).apply()}};if(player!=null)handler.postDelayed(this,5000)}}
 private fun openPlayer(url:String,title:String,k:String,pos:Long,candidates:List<String> = listOf(url)){
  releasePlayer();resumeKey=k.ifBlank{null}
  val r=FrameLayout(this).apply{setBackgroundColor(Color.BLACK)}
  playerView=PlayerView(this).apply{useController=true;setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)}
  r.addView(playerView,FrameLayout.LayoutParams(-1,-1))
  channelOverlay=label(title,15f,white,true).apply{setPadding(dp(13),dp(9),dp(15),dp(9));background=bgd(Color.argb(205,5,12,22),9,Color.rgb(0,111,190));maxWidth=dp(330)}
  r.addView(channelOverlay,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.LEFT).apply{leftMargin=dp(18);topMargin=dp(18)})
  setContentView(r);showChannelName(title)
  val factory=DefaultHttpDataSource.Factory().setUserAgent("NewPlayer/1.0").setConnectTimeoutMs(15000).setReadTimeoutMs(25000).setAllowCrossProtocolRedirects(true)
  val load=DefaultLoadControl.Builder().setBufferDurationsMs(if(isLivePlayback)20000 else 12000,if(isLivePlayback)70000 else 45000,if(isLivePlayback)4000 else 1500,if(isLivePlayback)7000 else 3000).setPrioritizeTimeOverSizeThresholds(true).build()
  val mediaFactory=DefaultMediaSourceFactory(this).setDataSourceFactory(factory).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
  var candidateIndex=0
  val safeCandidates=candidates.distinct().ifEmpty{listOf(url)}
  player=ExoPlayer.Builder(this).setLoadControl(load).setMediaSourceFactory(mediaFactory).build().also{p->
   playerView?.player=p
   p.addListener(object:Player.Listener{
    override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED)resumeKey?.let{prefs.edit().remove(it).apply()}}
    override fun onPlayerError(error:androidx.media3.common.PlaybackException){
     if(candidateIndex+1<safeCandidates.size){
      candidateIndex++
      val next=safeCandidates[candidateIndex]
      Toast.makeText(this@MainActivity,"Tentando outro formato de reprodução (${candidateIndex+1}/${safeCandidates.size})…",Toast.LENGTH_SHORT).show()
      p.setMediaItem(MediaItem.fromUri(next),p.currentPosition);p.prepare();p.playWhenReady=true
     }else Toast.makeText(this@MainActivity,"Não foi possível reproduzir este conteúdo. Verifique a disponibilidade do link no servidor.",Toast.LENGTH_LONG).show()
    }
   })
   p.setHandleAudioBecomingNoisy(true);p.setMediaItem(MediaItem.fromUri(url),pos);p.prepare();p.playWhenReady=true
  }
  handler.postDelayed(save,5000)
 }
 private fun showChannelName(title:String){val overlay=channelOverlay?:return;overlay.text=title;overlay.visibility=View.VISIBLE;handler.removeCallbacks(hideChannelName);handler.postDelayed(hideChannelName,5000)}
 private val hideChannelName=Runnable{channelOverlay?.animate()?.alpha(0f)?.setDuration(350)?.withEndAction{channelOverlay?.visibility=View.GONE}?.start()}
 private fun releasePlayer(){handler.removeCallbacks(save);handler.removeCallbacks(hideChannelName);player?.let{p->resumeKey?.let{k->if(p.currentPosition>0)prefs.edit().putLong(k,p.currentPosition).apply()};p.release()};playerView?.player=null;player=null;playerView=null;channelOverlay=null;resumeKey=null}
 private fun settings(){val r=root();r.addView(topBar());r.addView(label("CONFIGURAÇÕES",24f,white,true));r.addView(label("Servidor: "+server,14f,muted));r.addView(btn("ALTERAR SERVIDOR / LOGIN"){login()});r.addView(btn("LIMPAR DADOS DE ACESSO"){prefs.edit().clear().apply();server="";user="";pass="";cache.clear();login()});r.addView(btn("VOLTAR AO INÍCIO"){home()});setContentView(r)}
 private fun zapLive(delta:Int){if(!isLivePlayback||liveItems.length()==0)return;var next=liveIndex+delta;if(next<0)next=liveItems.length()-1;if(next>=liveItems.length())next=0;val item=liveItems.optJSONObject(next)?:return;liveIndex=next;lastLiveChannelId=item.optString("stream_id");val id=lastLiveChannelId;val url=server+"/live/"+enc(user)+"/"+enc(pass)+"/"+id+".ts";openPlayer(url,item.optString("name","Canal"),"",0L)}
 override fun onKeyDown(code:Int,event:KeyEvent?):Boolean{if(player!=null&&isLivePlayback){if(code==KeyEvent.KEYCODE_DPAD_UP){zapLive(-1);return true};if(code==KeyEvent.KEYCODE_DPAD_DOWN){zapLive(1);return true}};if(code==KeyEvent.KEYCODE_BACK){if(player!=null){releasePlayer();if(section=="Início")home()else showBrowser(sections.first{it.name==section});return true};if(section!="Início"){home();return true}};return super.onKeyDown(code,event)}
 override fun onTrimMemory(level:Int){super.onTrimMemory(level);if(level>=TRIM_MEMORY_RUNNING_LOW){synchronized(posters){posters.evictAll()};if(level>=TRIM_MEMORY_BACKGROUND){cache.clear()}}}
 override fun onDestroy(){releasePlayer();synchronized(posters){posters.evictAll()};io.shutdownNow();workers.shutdownNow();imageWorkers.shutdownNow();super.onDestroy()}
}