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
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

class MainActivity : Activity() {
 private val bg=Color.rgb(5,10,18); private val panel=Color.rgb(15,26,40); private val blue=Color.rgb(0,166,255); private val muted=Color.rgb(155,174,195)
 private val handler=Handler(Looper.getMainLooper()); private val cache=ConcurrentHashMap<String,android.graphics.Bitmap>()
 private var tab="INÍCIO"; private var category=""; private var selected:MediaEntry?=null; private var details=false
 private var hero=listOf<MediaEntry>(); private var heroIndex=0; private var heroImage:ImageView?=null; private var heroTitle:TextView?=null
 private var episodes=listOf<MediaEntry>(); private var busy=false; private var savedCategory=""; private var savedIndex=0
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun shape(c:Int,s:Int=Color.TRANSPARENT,r:Int=13)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat();if(s!=Color.TRANSPARENT)setStroke(dp(2),s)}
 private fun label(t:String,size:Float=14f,color:Int=Color.WHITE,bold:Boolean=false)=TextView(this).apply{text=t;textSize=size;setTextColor(color);if(bold)typeface=android.graphics.Typeface.DEFAULT_BOLD}
 private fun btn(t:String,active:Boolean=false,h:Int=46,click:()->Unit)=label(t,14f,if(active)Color.WHITE else muted,true).apply{gravity=Gravity.CENTER;isFocusable=true;isClickable=true;background=shape(if(active)Color.rgb(0,75,125) else panel,if(active)blue else Color.TRANSPARENT);setPadding(dp(12),dp(7),dp(12),dp(7));setOnFocusChangeListener{v,f->v.background=shape(if(f||active)Color.rgb(0,76,125) else panel,if(f)blue else Color.TRANSPARENT);v.scaleX=if(f)1.03f else 1f;v.scaleY=if(f)1.03f else 1f};setOnClickListener{click()}}
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=bg;window.navigationBarColor=bg;showSplash();val(s,u,p)=XtreamStore.credentials(this);if(s.isNotBlank()&&u.isNotBlank()&&p.isNotBlank())connect(s,u,p)else showHome()}
 private fun showSplash(){val l=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setBackgroundColor(bg)};l.addView(ImageView(this).apply{setImageResource(R.drawable.neo_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(230),dp(150)));l.addView(label("NEON PLAY 1.5",16f,blue,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,dp(42)));setContentView(l)}
 private fun showHome(){
  details=false;val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(26),dp(14),dp(26),dp(14))}
  val head=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
  head.addView(ImageView(this).apply{setImageResource(R.drawable.neo_logo);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(100),dp(58)))
  val nav=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(22),0,0,0)}
  listOf("INÍCIO","TV AO VIVO","FILMES","SÉRIES").forEach{t->nav.addView(btn(t,tab==t){tab=t;showHome()},LinearLayout.LayoutParams(dp(if(t=="TV AO VIVO")150 else 120),dp(44)).apply{marginEnd=dp(9)})}
  head.addView(nav,LinearLayout.LayoutParams(0,dp(56),1f));head.addView(btn("⚙",false){settings()},LinearLayout.LayoutParams(dp(48),dp(44)));root.addView(head,LinearLayout.LayoutParams(-1,dp(62)))
  val source=label("Seu entretenimento em um só lugar",11f,muted);root.addView(source,LinearLayout.LayoutParams(-1,dp(25)))
  val host=FrameLayout(this);root.addView(host,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
  if(tab=="INÍCIO")dashboard(host) else catalog(host)
 }
 private val rotate=object:Runnable{override fun run(){if(tab=="INÍCIO"&&!details&&hero.isNotEmpty()){heroIndex=(heroIndex+1)%hero.size;showHero();handler.postDelayed(this,6500)}}}
 private fun dashboard(host:FrameLayout){
  val sc=ScrollView(this);val page=LinearLayout(this).apply{orientation=1;setPadding(0,dp(8),0,dp(16))};sc.addView(page);host.addView(sc)
  val all=PlaylistStore.items(this);val movies=all.filter{it.category=="Filmes"};val shows=all.filter{it.category=="Séries"}
  hero=(movies.take(3)+shows.take(3));heroIndex=0
  if(hero.isNotEmpty()){
   val banner=FrameLayout(this).apply{background=shape(panel,Color.rgb(28,52,75),18);clipToOutline=true}
   heroImage=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;alpha=.65f};banner.addView(heroImage,FrameLayout.LayoutParams(-1,-1))
   banner.addView(View(this).apply{background=GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(bg,0x55203040,Color.TRANSPARENT))},FrameLayout.LayoutParams(-1,-1))
   val copy=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(34),dp(18),dp(20),dp(18))}
   copy.addView(label("DESTAQUES",11f,blue,true));heroTitle=label("",27f,Color.WHITE,true);copy.addView(heroTitle,LinearLayout.LayoutParams(dp(560),-2).apply{topMargin=dp(8)})
   copy.addView(label("Filmes e séries em destaque",13f,Color.LTGRAY),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
   copy.addView(btn("VER DETALHES  ›",true){hero.getOrNull(heroIndex)?.let{openDetails(it)}},LinearLayout.LayoutParams(dp(190),dp(46)).apply{topMargin=dp(16)})
   banner.addView(copy,FrameLayout.LayoutParams(-1,-1));page.addView(banner,LinearLayout.LayoutParams(-1,dp(285)));showHero();handler.removeCallbacks(rotate);handler.postDelayed(rotate,6500)
  }else{page.addView(label("Bem-vindo ao Neon Play",26f,Color.WHITE,true));page.addView(btn("CONECTAR AO SERVIDOR",true){settings()},LinearLayout.LayoutParams(dp(240),dp(48)))}
  posterRow(page,"FILMES EM DESTAQUE",movies.take(3));posterRow(page,"SÉRIES EM DESTAQUE",shows.take(3))
 }
 private fun showHero(){val item=hero.getOrNull(heroIndex)?:return;heroTitle?.text=item.name;image(item.backdrop.ifBlank{item.poster},heroImage)}
 private fun posterRow(parent:LinearLayout,title:String,items:List<MediaEntry>){if(items.isEmpty())return;parent.addView(label(title,12f,blue,true),LinearLayout.LayoutParams(-1,dp(34)).apply{topMargin=dp(17)});val row=LinearLayout(this).apply{orientation=0};items.forEach{e->val card=LinearLayout(this).apply{orientation=1;background=shape(panel);isFocusable=true;setPadding(dp(6),dp(6),dp(6),dp(8))};val im=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP};image(e.poster,im);card.addView(im,LinearLayout.LayoutParams(dp(174),dp(112)));card.addView(label(e.name,12f,Color.WHITE,true).apply{maxLines=2;setPadding(dp(4),dp(7),dp(4),0)});card.setOnClickListener{openDetails(e)};card.setOnFocusChangeListener{v,f->v.background=shape(if(f)Color.rgb(12,48,75) else panel,if(f)blue else Color.TRANSPARENT)};row.addView(card,LinearLayout.LayoutParams(dp(190),dp(170)).apply{marginEnd=dp(12)})};parent.addView(row)}
 private fun catalog(host:FrameLayout){
  val all=PlaylistStore.items(this);val type=when(tab){"TV AO VIVO"->"TV ao vivo";"FILMES"->"Filmes";else->"Séries"};val entries=all.filter{it.category==type};val groups=entries.map{it.group.ifBlank{"Todos"}}.distinct().sorted();if(category !in groups)category=groups.firstOrNull().orEmpty()
  val body=LinearLayout(this).apply{orientation=0};val side=ScrollView(this);val cats=LinearLayout(this).apply{orientation=1;setPadding(0,dp(4),dp(12),0)}
  groups.forEach{g->cats.addView(btn(g,g==category,48){category=g;savedCategory=g;showHome()},LinearLayout.LayoutParams(-1,dp(48)).apply{bottomMargin=dp(7)})};side.addView(cats);body.addView(side,LinearLayout.LayoutParams(dp(225),-1))
  val sc=ScrollView(this);val list=LinearLayout(this).apply{orientation=1;setPadding(dp(10),dp(4),0,0)};val filtered=entries.filter{it.group.ifBlank{"Todos"}==category}
  filtered.forEachIndexed{index,e->val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;background=shape(panel);isFocusable=true;setPadding(dp(10),dp(6),dp(12),dp(6))}
   if(type!="TV ao vivo"){val poster=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP};image(e.poster,poster);row.addView(poster,LinearLayout.LayoutParams(dp(72),dp(86)))}
   row.addView(label(e.name,14f,Color.WHITE,true).apply{setPadding(dp(12),0,0,0);maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
   row.setOnClickListener{savedIndex=index;if(type=="TV ao vivo")play(e,all)else openDetails(e)}
   row.setOnFocusChangeListener{v,f->v.background=shape(if(f)Color.rgb(12,48,75) else panel,if(f)blue else Color.TRANSPARENT)}
   list.addView(row,LinearLayout.LayoutParams(-1,dp(if(type=="TV ao vivo")58 else 100)).apply{bottomMargin=dp(7)})}
  if(filtered.isEmpty())list.addView(label("Nenhum conteúdo encontrado nesta categoria.",15f,muted))
  sc.addView(list);body.addView(sc,LinearLayout.LayoutParams(0,-1,1f));host.addView(body)
  if(savedIndex in 0 until list.childCount)list.getChildAt(savedIndex).requestFocus()else if(cats.childCount>0)cats.getChildAt(groups.indexOf(category).coerceAtLeast(0)).requestFocus()
 }
 private fun openDetails(e:MediaEntry){
  handler.removeCallbacks(rotate);selected=e;details=true
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(28),dp(22),dp(28),dp(20))}
  val frame=FrameLayout(this).apply{background=shape(panel,Color.rgb(27,52,76),18);clipToOutline=true};val back=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;alpha=.6f};image(e.backdrop.ifBlank{e.poster},back);frame.addView(back,FrameLayout.LayoutParams(-1,-1))
  val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(28),dp(18),dp(28),dp(18))}
  val poster=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP};image(e.poster,poster);row.addView(poster,LinearLayout.LayoutParams(dp(190),dp(260)))
  val info=LinearLayout(this).apply{orientation=1;setPadding(dp(26),0,0,0)}
  info.addView(label(e.name,27f,Color.WHITE,true));val meta=listOf(e.year,e.rating,e.duration).filter{it.isNotBlank()}.joinToString("  •  ");if(meta.isNotBlank())info.addView(label(meta,12f,blue))
  info.addView(label(e.plot.ifBlank{"Sinopse não fornecida pelo servidor."},14f,Color.LTGRAY).apply{maxLines=5;setPadding(0,dp(12),0,dp(8))})
  info.addView(btn(if(e.category=="Séries")"VER TEMPORADAS" else "▶  PLAY",true,50){if(e.category=="Séries")loadEpisodes(e)else play(e,PlaylistStore.items(this@MainActivity))},LinearLayout.LayoutParams(dp(220),dp(50)))
  info.addView(btn("‹  VOLTAR",false,44){showHome()},LinearLayout.LayoutParams(dp(220),dp(44)).apply{topMargin=dp(10)})
  row.addView(info,LinearLayout.LayoutParams(0,-1,1f));frame.addView(row,FrameLayout.LayoutParams(-1,-1));root.addView(frame,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
 }
 private fun loadEpisodes(e:MediaEntry){XtreamStore.episodes(this,e.url.substringAfter("xtream-series://")){ok,list,msg->runOnUiThread{if(!ok){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();return@runOnUiThread};episodes=list;val seasons=list.map{it.season.ifBlank{it.group.removePrefix("Temporada ")}}.distinct().sortedBy{it.toIntOrNull()?:0};showSeason(e,seasons,seasons.firstOrNull().orEmpty())}}}
 private fun showSeason(series:MediaEntry,seasons:List<String>,season:String){
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(28),dp(22),dp(28),dp(18))};root.addView(label(series.name,25f,Color.WHITE,true));root.addView(label("TEMPORADAS",11f,blue,true).apply{setPadding(0,dp(12),0,dp(8))})
  val chips=LinearLayout(this).apply{orientation=0};seasons.forEach{s->chips.addView(btn("Temporada "+s,s==season,44){showSeason(series,seasons,s)},LinearLayout.LayoutParams(-2,dp(44)).apply{marginEnd=dp(9)})};root.addView(chips)
  root.addView(label("EPISÓDIOS",11f,blue,true).apply{setPadding(0,dp(14),0,dp(8))});val sc=ScrollView(this);val list=LinearLayout(this).apply{orientation=1}
  episodes.filter{(it.season.ifBlank{it.group.removePrefix("Temporada ")})==season}.forEachIndexed{i,ep->val title=ep.name.substringAfter(" • ",ep.name).take(65);list.addView(btn("EPISÓDIO "+(i+1).toString().padStart(2,'0')+"  •  "+title,false,50){play(ep,PlaylistStore.items(this@MainActivity)},),LinearLayout.LayoutParams(-1,dp(50)).apply{bottomMargin=dp(7)})}
  sc.addView(list);root.addView(sc,LinearLayout.LayoutParams(-1,0,1f));root.addView(btn("‹  VOLTAR À SÉRIE",false){openDetails(series)},LinearLayout.LayoutParams(dp(230),dp(44)));setContentView(root)
 }
 private fun image(url:String,target:ImageView?){if(url.isBlank()||target==null)return;target.tag=url;cache[url]?.let{target.setImageBitmap(it);return};Thread{try{val bmp=URL(url).openStream().use{BitmapFactory.decodeStream(it)}?:return@Thread;cache[url]=bmp;runOnUiThread{if(target.tag==url)target.setImageBitmap(bmp)}}catch(_:Exception){}}.start()}
 private fun play(e:MediaEntry,all:List<MediaEntry>){val live=all.filter{it.category=="TV ao vivo"};val idx=live.indexOfFirst{it.url==e.url}.coerceAtLeast(0);startActivity(Intent(this,PlayerActivity::class.java).apply{putExtra("name",e.name);putExtra("url",e.url);putExtra("category",e.category);putExtra("resume",ProgressStore.get(this@MainActivity,e.url));putStringArrayListExtra("live_urls",ArrayList(live.map{it.url}));putStringArrayListExtra("live_names",ArrayList(live.map{it.name}));putExtra("live_index",idx)})}
 private fun connect(s:String,u:String,p:String){if(busy)return;busy=true;XtreamStore.load(this,s,u,p){ok,msg->runOnUiThread{busy=false;showHome();Toast.makeText(this,msg,Toast.LENGTH_LONG).show();if(!ok)settings(s,u,p)}}}
 private fun settings(s0:String="",u0:String="",p0:String=""){val(savedS,savedU,savedP)=XtreamStore.credentials(this);val s=EditText(this).apply{hint="http://servidor:porta";setSingleLine();setText(s0.ifBlank{savedS.ifBlank{XtreamServerConfig.TEMPORARY_SERVER}})};val u=EditText(this).apply{hint="Usuário";setSingleLine();setText(u0.ifBlank{savedU})};val p=EditText(this).apply{hint="Senha";setSingleLine();setText(p0.ifBlank{savedP});inputType=129};val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(8),dp(20),0);addView(s);addView(u);addView(p)};AlertDialog.Builder(this).setTitle("Conectar ao servidor").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Conectar"){_,_->connect(s.text.toString().trim(),u.text.toString().trim(),p.text.toString())}.show()}
 override fun onBackPressed(){if(details){showHome();return};if(tab!="INÍCIO"){tab="INÍCIO";showHome();return};super.onBackPressed()}
 override fun onPause(){handler.removeCallbacks(rotate);super.onPause()}
 override fun onResume(){super.onResume();if(tab=="INÍCIO"&&!details&&hero.isNotEmpty())handler.postDelayed(rotate,6500)}
}