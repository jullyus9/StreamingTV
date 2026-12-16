package com.neo.player
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
class MainActivity : Activity() {
 private val blue=Color.rgb(0,180,255); private val bg=Color.rgb(5,8,14); private val panel=Color.rgb(14,22,34)
 private val tabs=listOf("TV AO VIVO","FILMES","SÉRIES"); private var tab="TV AO VIVO"; private var category=""
 private lateinit var categories:LinearLayout; private lateinit var contents:LinearLayout; private lateinit var status:TextView
 private var connecting=false
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=bg;window.navigationBarColor=bg;showSplash()
  val (s,u,p)=XtreamStore.credentials(this)
  if(s.isNotBlank()&&u.isNotBlank()&&p.isNotBlank())autoConnect(s,u,p) else if(PlaylistStore.items(this).isNotEmpty())buildHome() else connectionDialog()
 }
 private fun showSplash(){val box=FrameLayout(this).apply{setBackgroundColor(Color.BLACK)}
  val title=TextView(this).apply{text="NEO PLAYER";textSize=36f;letterSpacing=.16f;setTextColor(blue);gravity=Gravity.CENTER;typeface=android.graphics.Typeface.DEFAULT_BOLD}
  box.addView(title,FrameLayout.LayoutParams(-1,-1));setContentView(box)}
 private fun autoConnect(s:String,u:String,p:String){if(connecting)return;connecting=true;XtreamStore.load(this,s,u,p){ok,msg->runOnUiThread{connecting=false;if(ok)buildHome()else{buildHome();status.text=msg;connectionDialog(s,u,p)}}}}
 private fun buildHome(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(bg);setPadding(dp(20),dp(12),dp(20),dp(12))}
  val top=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
  tabs.forEach{t->val v=TextView(this).apply{text=t;textSize=17f;gravity=Gravity.CENTER;setTextColor(if(t==tab)blue else Color.LTGRAY);isFocusable=true;setOnClickListener{tab=t;category="";buildHome()}}
   top.addView(v,LinearLayout.LayoutParams(0,dp(48),1f))}
  top.addView(TextView(this).apply{text="⚙";textSize=20f;gravity=Gravity.CENTER;setTextColor(Color.LTGRAY);isFocusable=true;setOnClickListener{connectionDialog()}},LinearLayout.LayoutParams(dp(48),dp(48)))
  root.addView(top);status=TextView(this).apply{textSize=13f;setTextColor(Color.LTGRAY)};root.addView(status,LinearLayout.LayoutParams(-1,dp(30)))
  val body=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  val cs=ScrollView(this);categories=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};cs.addView(categories);body.addView(cs,LinearLayout.LayoutParams(dp(240),-1))
  val ss=ScrollView(this);contents=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),0,0,0)};ss.addView(contents);body.addView(ss,LinearLayout.LayoutParams(0,-1,1f))
  root.addView(body,LinearLayout.LayoutParams(-1,0,1f));setContentView(root);refresh()
 }
 private fun refresh(){
  val data=PlaylistStore.items(this);val type=when(tab){"TV AO VIVO"->"TV ao vivo";"FILMES"->"Filmes";else->"Séries"}
  val entries=data.filter{it.category==type};val groups=entries.map{it.group.ifBlank{"Todos"}}.distinct().sorted()
  if(category !in groups)category=groups.firstOrNull().orEmpty()
  categories.removeAllViews();contents.removeAllViews()
  groups.forEach{g->categories.addView(TextView(this).apply{text=g;textSize=15f;setTextColor(if(g==category)blue else Color.WHITE);setPadding(dp(12),dp(12),dp(8),dp(12));isFocusable=true;setOnClickListener{category=g;refresh()}},LinearLayout.LayoutParams(-1,dp(48)))}
  val filtered=entries.filter{it.group.ifBlank{"Todos"}==category}
  status.text=if(entries.isEmpty())"Nenhum conteúdo disponível" else "${filtered.size} itens • $category"
  filtered.forEach{e->contents.addView(TextView(this).apply{text=e.name;textSize=16f;setTextColor(Color.WHITE);setBackgroundColor(panel);setPadding(dp(14),dp(12),dp(12),dp(12));isFocusable=true;setOnFocusChangeListener{v,f->v.setBackgroundColor(if(f)blue else panel)};setOnClickListener{if(e.url.startsWith("xtream-series://"))openSeries(e)else play(e,data)}},LinearLayout.LayoutParams(-1,dp(58)).apply{bottomMargin=dp(6)})}
 }
 private fun play(e:MediaEntry,all:List<MediaEntry>){val live=all.filter{it.category=="TV ao vivo"};val idx=live.indexOfFirst{it.url==e.url}.coerceAtLeast(0);startActivity(Intent(this,PlayerActivity::class.java).apply{putExtra("name",e.name);putExtra("url",e.url);putExtra("category",e.category);putExtra("resume",ProgressStore.get(this@MainActivity,e.url));putStringArrayListExtra("live_urls",ArrayList(live.map{it.url}));putStringArrayListExtra("live_names",ArrayList(live.map{it.name}));putExtra("live_index",idx)})}
 private fun openSeries(e:MediaEntry){status.text="Carregando episódios...";XtreamStore.episodes(this,e.url.substringAfter("xtream-series://")){ok,eps,msg->runOnUiThread{status.text=msg;if(ok)AlertDialog.Builder(this).setTitle(e.name).setItems(eps.map{it.name}.toTypedArray()){_,i->play(eps[i],PlaylistStore.items(this))}.setNegativeButton("Fechar",null).show()else Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}}}
 private fun connectionDialog(s0:String="",u0:String="",p0:String=""){val(savedS,savedU,savedP)=XtreamStore.credentials(this)
  val s=EditText(this).apply{hint="http://servidor:porta";setSingleLine();setText(s0.ifBlank{savedS.ifBlank{XtreamServerConfig.TEMPORARY_SERVER}});inputType=InputType.TYPE_TEXT_VARIATION_URI}
  val u=EditText(this).apply{hint="Usuário";setSingleLine();setText(u0.ifBlank{savedU})}
  val p=EditText(this).apply{hint="Senha";setSingleLine();setText(p0.ifBlank{savedP});inputType=InputType.TYPE_TEXT_VARIATION_PASSWORD}
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0);addView(s);addView(u);addView(p)}
  AlertDialog.Builder(this).setTitle("Conectar ao servidor").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Conectar"){_,_->autoConnect(s.text.toString().trim(),u.text.toString().trim(),p.text.toString())}.show()
 }
}