package com.neo.player
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
class MainActivity:Activity(){
 private val blue=Color.rgb(0,212,255);private val dark=Color.rgb(5,5,5);private val panel=Color.rgb(15,22,32)
 private val cats=listOf("TV ao vivo","Filmes","Séries","Animes","Kids");private var selected="TV ao vivo"
 private lateinit var list:LinearLayout;private lateinit var status:TextView;private lateinit var rail:LinearLayout
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun text(s:String,size:Int,color:Int)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(color);gravity=Gravity.CENTER_VERTICAL}
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=dark;window.navigationBarColor=dark;build();if(PlaylistStore.items(this).isEmpty())connectionDialog()}
 override fun onResume(){super.onResume();if(::list.isInitialized)render()}
 private fun build(){
  val root=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setBackgroundColor(dark);setPadding(dp(18),dp(14),dp(18),dp(14))}
  rail=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(panel);setPadding(dp(10),dp(12),dp(10),dp(12))}
  rail.addView(text("NEO PLAYER",23,blue),LinearLayout.LayoutParams(-1,dp(55)))
  cats.forEach{cat->val btn=Button(this).apply{text=cat;isAllCaps=false;setTextColor(Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(if(cat==selected)blue else panel)
   setOnClickListener{selected=cat;refreshRail();render()}
   setOnFocusChangeListener{v,focus->v.backgroundTintList=android.content.res.ColorStateList.valueOf(if(focus||cat==selected)blue else panel)}
  };rail.addView(btn,LinearLayout.LayoutParams(-1,dp(52)).apply{bottomMargin=dp(5)})}
  rail.addView(Button(this).apply{text="Configurações";isAllCaps=false;setOnClickListener{connectionDialog()}},LinearLayout.LayoutParams(-1,dp(52)))
  root.addView(rail,LinearLayout.LayoutParams(dp(200),-1))
  val right=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(22),dp(5),dp(5),dp(5))}
  right.addView(text("NEO PLAYER 1.1.1 • Sua experiência de entretenimento",22,Color.WHITE),LinearLayout.LayoutParams(-1,dp(48)))
  status=text("Conecte sua lista M3U ou conta Xtream Codes",14,Color.LTGRAY);right.addView(status,LinearLayout.LayoutParams(-1,dp(32)))
  val scroll=ScrollView(this);list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};scroll.addView(list);right.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(right,LinearLayout.LayoutParams(0,-1,1f));setContentView(root);render()
 }
 private fun refreshRail(){for(i in 0 until rail.childCount){val v=rail.getChildAt(i);if(v is Button&&v.text.toString() in cats)v.backgroundTintList=android.content.res.ColorStateList.valueOf(if(v.text.toString()==selected)blue else panel)}}
 private fun render(){
  if(!::list.isInitialized)return
  list.removeAllViews();val all=PlaylistStore.items(this);val entries=all.filter{it.category==selected}
  status.text=if(all.isEmpty())"Nenhuma conexão carregada. Abra Configurações." else entries.size.toString()+" itens em "+selected
  if(entries.isEmpty()){list.addView(text(if(all.isEmpty())"Bem-vindo ao NEO PLAYER" else "Nenhum conteúdo nesta categoria",20,blue));return}
  val resume=entries.filter{!it.url.startsWith("xtream-series://")&&ProgressStore.get(this,it.url)>0}
  if(selected!="TV ao vivo"&&resume.isNotEmpty()){list.addView(text("CONTINUAR ASSISTINDO",18,blue));resume.forEach{addItem(it,all)};list.addView(text("TODOS OS TÍTULOS",18,blue))}
  entries.forEach{addItem(it,all)}
 }
 private fun addItem(e:MediaEntry,all:List<MediaEntry>){
  val pos=if(e.url.startsWith("xtream-series://"))0L else ProgressStore.get(this,e.url)
  val btn=Button(this).apply{text=(if(pos>0)"▶ Continuar • " else "▶ ")+e.name;isAllCaps=false;textSize=16f;gravity=Gravity.CENTER_VERTICAL or Gravity.START;setTextColor(Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(panel)
   setOnFocusChangeListener{v,f->v.backgroundTintList=android.content.res.ColorStateList.valueOf(if(f)blue else panel)}
   setOnClickListener{if(e.url.startsWith("xtream-series://")){openSeries(e)}else launchEntry(e,all,pos)}
  };list.addView(btn,LinearLayout.LayoutParams(-1,dp(56)).apply{bottomMargin=dp(7)})
 }
 private fun launchEntry(e:MediaEntry,all:List<MediaEntry>,pos:Long){
  val live=all.filter{it.category=="TV ao vivo"};val idx=live.indexOfFirst{it.url==e.url}.coerceAtLeast(0)
  startActivity(Intent(this,PlayerActivity::class.java).apply{putExtra("name",e.name);putExtra("url",e.url);putExtra("category",e.category);putExtra("resume",pos);putStringArrayListExtra("live_urls",ArrayList(live.map{it.url}));putStringArrayListExtra("live_names",ArrayList(live.map{it.name}));putExtra("live_index",idx)})
 }
 private fun openSeries(series:MediaEntry){
  status.text="Carregando episódios..."
  XtreamStore.episodes(this,series.url.substringAfter("xtream-series://")){ok,episodes,msg->runOnUiThread{
   status.text=msg
   if(!ok||episodes.isEmpty()){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();return@runOnUiThread}
   AlertDialog.Builder(this).setTitle(series.name+" • Episódios").setItems(episodes.map{it.name}.toTypedArray()){_,which->launchEntry(episodes[which],PlaylistStore.items(this),ProgressStore.get(this,episodes[which].url))}.setNegativeButton("Fechar",null).show()
  }}
 }
 private fun connectionDialog(){
  AlertDialog.Builder(this).setTitle("Tipo de conexão").setItems(arrayOf("Lista M3U","Xtream Codes")){_,which->if(which==0)m3uDialog() else xtreamDialog()}.setNegativeButton("Cancelar",null).show()
 }
 private fun m3uDialog(){
  val input=EditText(this).apply{hint="https://servidor/lista.m3u";setText(PlaylistStore.source(this@MainActivity));setTextColor(Color.WHITE)}
  val wrap=LinearLayout(this).apply{setPadding(dp(18),dp(8),dp(18),0);addView(input)}
  val d=AlertDialog.Builder(this).setTitle("Lista M3U").setMessage("Informe a URL da sua playlist autorizada").setView(wrap).setNegativeButton("Cancelar",null).setPositiveButton("Carregar",null).create()
  d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{val url=input.text.toString().trim()
   if(!url.startsWith("http://")&&!url.startsWith("https://")){input.error="URL inválida";return@setOnClickListener}
   status.text="Carregando playlist..."
   PlaylistStore.load(this,url){ok,msg->runOnUiThread{status.text=msg;if(ok){selected="TV ao vivo";refreshRail();render();d.dismiss()}else Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}}
  }};d.show()
 }
 private fun xtreamDialog(){
  val (savedServer,savedUser,savedPass)=XtreamStore.credentials(this)
  val server=EditText(this).apply{hint="http://servidor:porta";setSingleLine();setText(savedServer.ifBlank{XtreamServerConfig.TEMPORARY_SERVER});setTextColor(Color.WHITE);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI}
  val user=EditText(this).apply{hint="Usuário";setSingleLine();setText(savedUser);setTextColor(Color.WHITE)}
  val pass=EditText(this).apply{hint="Senha";setSingleLine();setText(savedPass);inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;setTextColor(Color.WHITE)}
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(6),dp(18),0);addView(text("Endereço do servidor (inclua a porta informada pelo provedor)",13,blue));addView(server);addView(user);addView(pass)}
  val d=AlertDialog.Builder(this).setTitle("Conectar com Xtream Codes").setMessage("Informe o servidor, usuário e senha da sua conta autorizada.").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Conectar",null).create()
  d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val s=server.text.toString().trim();val u=user.text.toString().trim();val p=pass.text.toString()
   if(s.isBlank()){server.error="Informe o endereço do servidor";return@setOnClickListener}
   if(u.isBlank()||p.isBlank()){user.error="Preencha usuário e senha";return@setOnClickListener}
   status.text="Testando servidor e autenticando..."
   val connectButton=d.getButton(AlertDialog.BUTTON_POSITIVE);connectButton.isEnabled=false
   XtreamStore.load(this,s,u,p){ok,msg->runOnUiThread{status.text=msg;connectButton.isEnabled=true;if(ok){selected="TV ao vivo";refreshRail();render();d.dismiss()}else Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}}
  }};d.show()
 }
}