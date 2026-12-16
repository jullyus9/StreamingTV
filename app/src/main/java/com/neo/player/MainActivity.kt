package com.neo.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.widget.*
import java.net.HttpURLConnection
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
 private val bg=Color.rgb(5,10,18); private val panel=Color.rgb(15,26,40); private val blue=Color.rgb(0,166,255); private val muted=Color.rgb(155,174,195)
 private val handler=Handler(Looper.getMainLooper()); private val imageExecutor=Executors.newFixedThreadPool(2)
 private val cache=object:LruCache<String,android.graphics.Bitmap>((Runtime.getRuntime().maxMemory()/1024/12).toInt()) { override fun sizeOf(key:String,value:android.graphics.Bitmap)=value.byteCount/1024 }
 private var tab="INÍCIO"; private var category=""; private var selected:MediaEntry?=null; private var details=false
 private var hero=listOf<MediaEntry>(); private var heroIndex=0; private var heroImage:ImageView?=null; private var heroTitle:TextView?=null
 private var episodes=listOf<MediaEntry>(); private var busy=false; private var loadingRows=mutableMapOf<String,TextView>()
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun shape(c:Int,s:Int=Color.TRANSPARENT,r:Int=13)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat();if(s!=Color.TRANSPARENT)setStroke(dp(2),s)}
 private fun label(t:String,size:Float=14f,color:Int=Color.WHITE,bold:Boolean=false)=TextView(this).apply{text=t;textSize=size;setTextColor(color);if(bold)typeface=android.graphics.Typeface.DEFAULT_BOLD}
 private fun btn(t:String,active:Boolean=false,h:Int=46,click:()->Unit)=label(t,14f,if(active)Color.WHITE else muted,true).apply{gravity=Gravity.CENTER;isFocusable=true;isClickable=true;background=shape(if(active)Color.rgb(0,75,125) else panel,if(active)blue else Color.TRANSPARENT);setPadding(dp(12),dp(7),dp(12),dp(7));setOnFocusChangeListener{v,f->v.background=shape(if(f||active)Color.rgb(0,76,125) else panel,if(f)blue else Color.TRANSPARENT);v.scaleX=if(f)1.03f else 1f;v.scaleY=if(f)1.03f else 1f};setOnClickListener{click()}}
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=bg;window.navigationBarColor=bg;showSplash();handler.postDelayed({startEntryFlow()},900)}
 private fun showSplash(){val l=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setBackgroundColor(bg)};l.addView(ImageView(this).apply{setImageResource(R.drawable.neo_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(230),dp(150)));l.addView(label("NEON PLAY 2.1",16f,blue,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(42)));setContentView(l)}
 private fun startEntryFlow(){
  val (s,u,p)=XtreamStore.credentials(this)
  if(s.isNotBlank()&&u.isNotBlank()&&p.isNotBlank()){
   refreshInBackground(s,u,p)
  }else showConnectionScreen(s,u,p)
 }
 private fun showConnectionScreen(s0:String="",u0:String="",p0:String=""){
  val root=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setPadding(dp(36),dp(24),dp(36),dp(24));setBackgroundColor(bg)}
  root.addView(label("CONECTAR AO SERVIDOR",22f,Color.WHITE,true),LinearLayout.LayoutParams(-1,dp(52)))
  root.addView(label("Informe os dados da sua lista para iniciar.",13f,muted),LinearLayout.LayoutParams(-1,dp(34)))
  fun field(h:String,v:String,secret:Boolean=false)=EditText(this).apply{hint=h;setSingleLine();setText(v);setTextColor(Color.WHITE);setHintTextColor(muted);setPadding(dp(14),0,dp(14),0);background=shape(panel);if(secret)inputType=129}
  val server=field("Servidor (http://servidor:porta)",s0.ifBlank{XtreamServerConfig.TEMPORARY_SERVER})
  val user=field("Usuário",u0);val pass=field("Senha",p0,true)
  listOf(server,user,pass).forEach{root.addView(it,LinearLayout.LayoutParams(dp(430),dp(48)).apply{topMargin=dp(9)})}
  root.addView(btn("CONECTAR E CARREGAR CONTEÚDO",true){connect(server.text.toString().trim(),user.text.toString().trim(),pass.text.toString())},LinearLayout.LayoutParams(dp(430),dp(52)).apply{topMargin=dp(18)})
  setContentView(FrameLayout(this).apply{addView(root,FrameLayout.LayoutParams(-1,-1))})
 }
 private fun showLoadingScreen(){
  val root=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setPadding(dp(38),dp(25),dp(38),dp(25));setBackgroundColor(bg)}
  root.addView(ImageView(this).apply{setImageResource(R.drawable.neo_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(150),dp(94)))
  root.addView(label("PREPARANDO SEU NEON PLAY",20f,Color.WHITE,true),LinearLayout.LayoutParams(-1,dp(48)))
  root.addView(label("Carregando e organizando os conteúdos do servidor",13f,muted),LinearLayout.LayoutParams(-1,dp(32)))
  listOf("TV AO VIVO","FILMES","SÉRIES").forEach{key->
   val line=LinearLayout(this).apply{orientation=1;background=shape(panel);setPadding(dp(14),dp(9),dp(14),dp(9))}
   val row=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
   row.addView(label(key,14f,Color.WHITE,true),LinearLayout.LayoutParams(0,dp(28),1f))
   val status=label("Aguardando",12f,muted);loadingRows[key]=status;row.addView(status)
   line.addView(row);val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=0;tag=key}
   line.addView(bar,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(7)})
   root.addView(line,LinearLayout.LayoutParams(dp(450),dp(67)).apply{topMargin=dp(9)})
  }
  setContentView(FrameLayout(this).apply{addView(root,FrameLayout.LayoutParams(-1,-1))})
 }
 private fun updateLoading(stage:String,percent:Int){
  val key=when{stage.contains("TV",true)->"TV AO VIVO";stage.contains("FILME",true)->"FILMES";else->"SÉRIES"}
  val row=loadingRows[key]?:return
  row.text=if(percent>=100)"Concluído  ✓" else "Carregando  $percent%"
  val line=row.parent as? LinearLayout
  val bar=line?.let{it.getChildAt(1) as? ProgressBar}
  bar?.progress=percent
 }
 private fun connect(s:String,u:String,p:String){
  if(busy)return
  if(s.isBlank()||u.isBlank()||p.isBlank()){Toast.makeText(this,"Preencha servidor, usuário e senha.",Toast.LENGTH_LONG).show();return}
  busy=true;loadingRows.clear();showLoadingScreen()
  XtreamStore.load(this,s,u,p,{stage,percent->runOnUiThread{updateLoading(stage,percent)}}){ok,msg->runOnUiThread{
   busy=false
   if(ok){loadingRows.keys.toList().forEach{updateLoading(it,100)};handler.postDelayed({tab="INÍCIO";showHome()},650)}
   else{Toast.makeText(this,msg,Toast.LENGTH_LONG).show();showConnectionScreen(s,u,p)}
  }}
 }
 private fun refreshInBackground(s:String,u:String,p:String){
  if(busy)return
  busy=true
  XtreamStore.load(this,s,u,p,{_,_->}){ok,msg->runOnUiThread{busy=false;if(ok){if(tab=="INÍCIO"&&!details)showHome()}else showConnectionScreen(s,u,p)}}
 }
 private fun showHome(){
  details=false
  handler.removeCallbacks(rotate)
  val root=LinearLayout(this).apply{orientation=0;setBackgroundColor(bg)}
  val side=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(18),dp(12),dp(14));setBackgroundColor(Color.rgb(3,8,16))}
  side.addView(ImageView(this).apply{setImageResource(R.drawable.neo_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(-1,dp(82)))
  side.addView(label("NEON PLAY",17f,Color.WHITE,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(28)))
  side.addView(label("2.1  •  CINEMA PREMIUM",9f,blue,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(22)))
  side.addView(View(this),LinearLayout.LayoutParams(1,dp(18)))
  listOf("INÍCIO","TV AO VIVO","FILMES","SÉRIES").forEach{t->
   side.addView(btn(t,tab==t,48){tab=t;category="";showHome()},LinearLayout.LayoutParams(-1,dp(48)).apply{bottomMargin=dp(9)})
  }
  val spacer=View(this);side.addView(spacer,LinearLayout.LayoutParams(1,0,1f))
  side.addView(btn("⚙  CONFIGURAÇÕES",false,42){settings()},LinearLayout.LayoutParams(-1,dp(42)))
  root.addView(side,LinearLayout.LayoutParams(dp(168),-1))
  val host=FrameLayout(this)
  root.addView(host,LinearLayout.LayoutParams(0,-1,1f).apply{leftMargin=dp(12);rightMargin=dp(14);topMargin=dp(10);bottomMargin=dp(10)})
  setContentView(root)
  if(tab=="INÍCIO")dashboard(host)else catalog(host)
 }
 private fun addHomeShelf(page:LinearLayout,title:String,items:List<MediaEntry>){
  if(items.isEmpty())return
  page.addView(label(title,15f,Color.WHITE,true).apply{setPadding(dp(4),dp(20),0,dp(9))})
  val horizontal=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER}
  val row=LinearLayout(this).apply{orientation=0}
  items.forEach{entry->
   val card=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(4),dp(4),dp(4),dp(5));background=shape(panel);isFocusable=true;isClickable=true}
   val poster=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription=entry.name}
   image(entry.poster,poster);card.addView(poster,LinearLayout.LayoutParams(dp(112),dp(150)))
   card.addView(label(entry.name,11f,Color.WHITE,true).apply{gravity=Gravity.CENTER;setPadding(dp(2),dp(5),dp(2),dp(3))},LinearLayout.LayoutParams(dp(112),-2))
   card.setOnClickListener{openDetails(entry)}
   card.setOnFocusChangeListener{v,focused->v.background=shape(if(focused)Color.rgb(12,48,75) else panel,if(focused)blue else Color.TRANSPARENT)}
   row.addView(card,LinearLayout.LayoutParams(dp(122),-2).apply{marginEnd=dp(8)})
  }
  horizontal.addView(row);page.addView(horizontal,LinearLayout.LayoutParams(-1,-2))
 }
 private val rotate=object:Runnable{override fun run(){if(tab=="INÍCIO"&&!details&&hero.isNotEmpty()){heroIndex=(heroIndex+1)%hero.size;showHero();handler.postDelayed(this,6500)}}}
 private fun dashboard(host:FrameLayout){
  val scroller=ScrollView(this).apply{isFillViewport=true;overScrollMode=View.OVER_SCROLL_NEVER}
  val page=LinearLayout(this).apply{orientation=1;setPadding(0,dp(8),0,dp(16))}
  scroller.addView(page);host.addView(scroller)
  val all=PlaylistStore.items(this);val movies=all.filter{it.category=="Filmes"}.take(3);val shows=all.filter{it.category=="Séries"}.take(3)
  hero=movies+shows;heroIndex=0
  if(hero.isNotEmpty()){
   val banner=FrameLayout(this).apply{background=shape(panel,Color.rgb(28,52,75),18);clipToOutline=true}
   heroImage=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;alpha=.65f};banner.addView(heroImage,FrameLayout.LayoutParams(-1,-1))
   banner.addView(View(this).apply{background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(bg,0x55203040,Color.TRANSPARENT))},FrameLayout.LayoutParams(-1,-1))
   val copy=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(34),dp(18),dp(20),dp(18))}
   copy.addView(label("DESTAQUES",11f,blue,true));heroTitle=label("",27f,Color.WHITE,true);copy.addView(heroTitle,LinearLayout.LayoutParams(dp(560),-2).apply{topMargin=dp(8)})
   copy.addView(btn("VER DETALHES  ›",true){hero.getOrNull(heroIndex)?.let{openDetails(it)}},LinearLayout.LayoutParams(dp(190),dp(46)).apply{topMargin=dp(16)})
   banner.addView(copy,FrameLayout.LayoutParams(-1,-1));page.addView(banner,LinearLayout.LayoutParams(-1,dp(245)));showHero()
   addHomeShelf(page,"FILMES RECÉM-ADICIONADOS",all.filter{it.category=="Filmes"}.take(18))
   addHomeShelf(page,"SÉRIES EM DESTAQUE",all.filter{it.category=="Séries"}.take(18))
   handler.removeCallbacks(rotate);handler.postDelayed(rotate,6500)
  }else page.addView(label("Conecte-se para carregar seu conteúdo.",18f,muted,true))
 }
 private fun showHero(){val item=hero.getOrNull(heroIndex)?:return;heroTitle?.text=item.name;image(item.backdrop.ifBlank{item.poster},heroImage)}
 private fun normalizeCategory(value:String):String=when(value.trim().lowercase()){
  "filme","filmes","movie","movies","vod"->"filmes"
  "série","séries","serie","series","tv shows","shows"->"séries"
  "tv ao vivo","live","live tv","canais"->"tv ao vivo"
  else->value.trim().lowercase()
 }
 private fun catalog(host:FrameLayout){
  val all=PlaylistStore.items(this);val type=when(tab){"TV AO VIVO"->"TV ao vivo";"FILMES"->"Filmes";else->"Séries"}
  val entries=all.filter{normalizeCategory(it.category)==normalizeCategory(type)};val groups=listOf("Todos")+entries.map{it.group.ifBlank{"Sem categoria"}}.filter{it!="Todos"}.distinct().sorted()
  if(category !in groups)category=groups.firstOrNull().orEmpty()
  val body=LinearLayout(this).apply{orientation=0}
  val side=ScrollView(this);val cats=LinearLayout(this).apply{orientation=1;setPadding(0,dp(4),dp(8),0)}
  groups.forEach{g->cats.addView(btn(g,g==category,44){category=g;showHome()},LinearLayout.LayoutParams(-1,dp(44)).apply{bottomMargin=dp(6)})}
  side.addView(cats);body.addView(side,LinearLayout.LayoutParams(dp(132),-1))
  val sc=ScrollView(this);val content=LinearLayout(this).apply{orientation=1;setPadding(dp(8),dp(4),0,0)}
  val filtered=if(category=="Todos")entries else entries.filter{it.group.ifBlank{"Sem categoria"}==category}
  if(type=="TV ao vivo"){
   filtered.forEach{e->
    val row=btn(e.name,false,48){play(e,all)}
    row.gravity=Gravity.CENTER_VERTICAL;row.textSize=13f;row.maxLines=1;row.ellipsize=android.text.TextUtils.TruncateAt.END
    content.addView(row,LinearLayout.LayoutParams(dp(350),dp(48)).apply{bottomMargin=dp(6)})
   }
  }else{
   val hostWidth=if(host.width>0)host.width else resources.displayMetrics.widthPixels-dp(168)-dp(26)
   val availablePx=(hostWidth-dp(132)-dp(18)).coerceAtLeast(dp(240))
   val columns=(availablePx/dp(174)).coerceIn(2,7)
   val cardWidth=availablePx/columns
   val grid=GridLayout(this).apply{columnCount=columns;useDefaultMargins=false}
   filtered.forEach{e->
    val card=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(4),dp(4),dp(4),dp(6));background=shape(panel);isFocusable=true;isClickable=true}
    val poster=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription=e.name}
    image(e.poster,poster)
    val posterWidth=(cardWidth-dp(18)).coerceAtLeast(dp(82))
    card.addView(poster,LinearLayout.LayoutParams(posterWidth,(posterWidth*1.43f).toInt()))
    card.addView(label(e.name,11f,Color.WHITE,true).apply{gravity=Gravity.CENTER;setPadding(dp(2),dp(5),dp(2),dp(3))},LinearLayout.LayoutParams(-1,-2))
    card.setOnClickListener{openDetails(e)}
    card.setOnFocusChangeListener{v,focused->v.background=shape(if(focused)Color.rgb(12,48,75) else panel,if(focused)blue else Color.TRANSPARENT);v.scaleX=if(focused)1.035f else 1f;v.scaleY=if(focused)1.035f else 1f}
    val lp=GridLayout.LayoutParams().apply{width=cardWidth-dp(10);height=-2;setMargins(dp(3),dp(3),dp(7),dp(7))}
    grid.addView(card,lp)
   }
   content.addView(grid)
  }
  if(filtered.isEmpty())content.addView(label("Nenhum conteúdo encontrado nesta categoria.",15f,muted))
  sc.addView(content);body.addView(sc,LinearLayout.LayoutParams(0,-1,1f));host.addView(body)
  if(cats.childCount>0)cats.getChildAt(groups.indexOf(category).coerceAtLeast(0)).requestFocus()
 }
 private fun openDetails(e:MediaEntry){
  handler.removeCallbacks(rotate);selected=e;details=true
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(22),dp(14),dp(22),dp(14))}
  val banner=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription="Banner de "+e.name}
  image(e.backdrop.ifBlank{e.poster},banner)
  root.addView(banner,LinearLayout.LayoutParams(-1,dp(132)))
  val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.TOP;setPadding(dp(4),dp(14),dp(4),dp(8))}
  val poster=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription=e.name}
  image(e.poster,poster)
  row.addView(poster,LinearLayout.LayoutParams(dp(112),dp(158)))
  val info=LinearLayout(this).apply{orientation=1;setPadding(dp(18),0,0,0)}
  info.addView(label(e.name,22f,Color.WHITE,true))
  val meta=listOf(e.year,e.rating,e.duration).filter{it.isNotBlank()}.joinToString("  •  ")
  if(meta.isNotBlank())info.addView(label(meta,12f,blue))
  info.addView(label(e.plot.ifBlank{"Sinopse não fornecida pelo servidor."},13f,Color.LTGRAY).apply{maxLines=5;setPadding(0,dp(8),0,dp(8))})
  info.addView(btn(if(e.category=="Séries")"VER TEMPORADAS" else "▶  PLAY",true,46){if(e.category=="Séries")loadEpisodes(e)else play(e,PlaylistStore.items(this@MainActivity))},LinearLayout.LayoutParams(dp(190),dp(46)))
  info.addView(btn("‹  VOLTAR",false,42){showHome()},LinearLayout.LayoutParams(dp(190),dp(42)).apply{topMargin=dp(8)})
  row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
  root.addView(row,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root)
 }
 private fun loadEpisodes(e:MediaEntry){XtreamStore.episodes(this,e.url.substringAfter("xtream-series://")){ok,list,msg->runOnUiThread{if(!ok){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();return@runOnUiThread};episodes=list;val seasons=list.map{it.season.ifBlank{it.group.removePrefix("Temporada ")}}.distinct().sortedBy{it.toIntOrNull()?:0};showSeason(e,seasons,seasons.firstOrNull().orEmpty())}}}
 private fun showSeason(series:MediaEntry,seasons:List<String>,season:String){
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(18),dp(14),dp(18),dp(12))}
  root.addView(label(series.name,21f,Color.WHITE,true),LinearLayout.LayoutParams(-1,dp(34)))
  root.addView(label("TEMPORADAS E EPISÓDIOS",11f,blue,true).apply{setPadding(0,dp(7),0,dp(8))})
  val columns=LinearLayout(this).apply{orientation=0}
  val seasonScroll=ScrollView(this).apply{isVerticalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER}
  val seasonList=LinearLayout(this).apply{orientation=1;setPadding(0,0,dp(8),0)}
  seasons.forEach{s->
   seasonList.addView(btn("TEMP. "+s,s==season,42){showSeason(series,seasons,s)},LinearLayout.LayoutParams(-1,dp(42)).apply{bottomMargin=dp(7)})
  }
  seasonScroll.addView(seasonList)
  columns.addView(seasonScroll,LinearLayout.LayoutParams(dp(116),-1))
  val episodeScroll=ScrollView(this).apply{isVerticalScrollBarEnabled=true;overScrollMode=View.OVER_SCROLL_NEVER}
  val episodeList=LinearLayout(this).apply{orientation=1;setPadding(dp(10),0,0,dp(8))}
  val current=episodes.filter{(it.season.ifBlank{it.group.removePrefix("Temporada ")})==season}
  current.forEachIndexed{i,ep->
   val title=ep.name.substringAfter(" • ",ep.name).ifBlank{"Episódio "+(i+1)}
   val item=btn("EP. "+(i+1).toString().padStart(2,'0')+"  •  "+title,false,44){play(ep,PlaylistStore.items(this@MainActivity))}
   item.maxLines=2
   item.ellipsize=android.text.TextUtils.TruncateAt.END
   item.gravity=Gravity.CENTER_VERTICAL
   item.setPadding(dp(12),dp(6),dp(12),dp(6))
   episodeList.addView(item,LinearLayout.LayoutParams(-1,dp(52)).apply{bottomMargin=dp(7)})
  }
  if(current.isEmpty())episodeList.addView(label("Nenhum episódio nesta temporada.",13f,muted))
  episodeScroll.addView(episodeList)
  columns.addView(episodeScroll,LinearLayout.LayoutParams(0,-1,1f))
  root.addView(columns,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(btn("‹  VOLTAR À SÉRIE",false,42){openDetails(series)},LinearLayout.LayoutParams(dp(210),dp(42)).apply{topMargin=dp(8)})
  setContentView(root)
 }
 private fun image(url:String,target:ImageView?){
  if(url.isBlank()||target==null)return
  target.tag=url;cache[url]?.let{target.setImageBitmap(it);return}
  imageExecutor.execute{try{
   val conn=URL(url).openConnection() as HttpURLConnection;conn.connectTimeout=7000;conn.readTimeout=9000;conn.instanceFollowRedirects=true
   val bytes=conn.inputStream.use{stream->val out=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0;while(true){val n=stream.read(buffer);if(n<0)break;total+=n;if(total>4*1024*1024)throw IllegalStateException("Imagem acima do limite");out.write(buffer,0,n)};out.toByteArray()}
   conn.disconnect()
   val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
   val largest=maxOf(bounds.outWidth,bounds.outHeight)
   var sample=1;while(largest/sample>520)sample*=2
   val bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=android.graphics.Bitmap.Config.RGB_565})
   if(bmp!=null){cache.put(url,bmp);runOnUiThread{if(target.tag==url)target.setImageBitmap(bmp)}}
  }catch(_:Exception){} }
 }
 private fun play(e:MediaEntry,all:List<MediaEntry>){val live=all.filter{it.category=="TV ao vivo"};val idx=live.indexOfFirst{it.url==e.url}.coerceAtLeast(0);startActivity(Intent(this,PlayerActivity::class.java).apply{putExtra("name",e.name);putExtra("url",e.url);putExtra("category",e.category);putExtra("resume",ProgressStore.get(this@MainActivity,e.url));putStringArrayListExtra("live_urls",ArrayList(live.map{it.url}));putStringArrayListExtra("live_names",ArrayList(live.map{it.name}));putExtra("live_index",idx)})}
 private fun settings(){
  val(savedS,savedU,savedP)=XtreamStore.credentials(this)
  val s=EditText(this).apply{hint="http://servidor:porta";setSingleLine();setText(savedS)}
  val u=EditText(this).apply{hint="Usuário";setSingleLine();setText(savedU)}
  val p=EditText(this).apply{hint="Senha";setSingleLine();setText(savedP);inputType=129}
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(8),dp(20),0);addView(s);addView(u);addView(p)}
  AlertDialog.Builder(this).setTitle("Alterar conexão").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Conectar"){_,_->connect(s.text.toString().trim(),u.text.toString().trim(),p.text.toString())}.show()
 }
 override fun onBackPressed(){if(details){showHome();return};if(tab!="INÍCIO"){tab="INÍCIO";showHome();return};super.onBackPressed()}
 override fun onPause(){handler.removeCallbacks(rotate);super.onPause()}
 override fun onResume(){super.onResume();if(tab=="INÍCIO"&&!details&&hero.isNotEmpty())handler.postDelayed(rotate,6500)}
}