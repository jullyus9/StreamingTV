package br.com.verticeplay
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

private val bg=Color(0xFF050811)
private val panel=Color(0xFF0D1729)
private val blue=Color(0xFF1677FF)
private val cyan=Color(0xFF28C5FF)
private val muted=Color(0xFF9AAAC2)
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val prefs=getSharedPreferences("vertice",MODE_PRIVATE)
  setContent {
   var host by remember { mutableStateOf(prefs.getString("host","") ?: "") }
   var user by remember { mutableStateOf(prefs.getString("user","") ?: "") }
   var pass by remember { mutableStateOf(prefs.getString("pass","") ?: "") }
   var connected by remember { mutableStateOf(false) }
   var page by remember { mutableStateOf("Conectar") }
   var busy by remember { mutableStateOf(false) }
   var status by remember { mutableStateOf("Informe seu servidor Xtream.") }
   var selected by remember { mutableStateOf<Entry?>(null) }
   var entries by remember { mutableStateOf(emptyList<Entry>()) }
   val scope=rememberCoroutineScope()
   LaunchedEffect(Unit) {
    if(host.isNotBlank() && user.isNotBlank() && pass.isNotBlank()){
     busy=true
     val result=XtreamApi.authenticate(host,user,pass)
     connected=result.first; status=result.second; busy=false
     if(connected) page="Início"
    }
   }
   LaunchedEffect(page,connected,selected) {
    if(!connected || page !in listOf("TV ao vivo","Filmes","Séries")) { busy=false; return@LaunchedEffect }
    busy=true; entries=emptyList(); status=""
    try {
     val kind=when(page){ "TV ao vivo"->"live"; "Filmes"->"movie"; else->"series" }
     val s=selected
     entries=if(kind=="series" && s!=null) XtreamApi.episodes(XtreamApi.request(host,user,pass,"get_series_info","&series_id="+s.id),host,user,pass)
     else XtreamApi.entries(XtreamApi.request(host,user,pass,when(kind){"live"->"get_live_streams";"movie"->"get_vod_streams";else->"get_series"}),kind,host,user,pass)
     if(entries.isEmpty()) status="O servidor não retornou itens nesta categoria."
    } catch(e:kotlinx.coroutines.CancellationException){ throw e } catch(e:Exception){ status="Não foi possível carregar o catálogo. Verifique o servidor e tente novamente." }
    finally { busy=false }
   }
   MaterialTheme(colorScheme=darkColorScheme(primary=blue,background=bg,surface=panel)){
    Row(Modifier.fillMaxSize().background(bg).padding(20.dp)){
     Column(Modifier.width(170.dp).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
      Text("VÉRTICE",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Black)
      Text("P L A Y",color=cyan,fontSize=12.sp)
      Spacer(Modifier.height(12.dp))
      listOf("Início","TV ao vivo","Filmes","Séries","Conectar").forEach { item ->
       Box(Modifier.fillMaxWidth().background(if(page==item) blue.copy(alpha=.3f) else panel,RoundedCornerShape(10.dp)).clickable { selected=null; page=item }.padding(12.dp)){
        Text(item,color=Color.White)
       }
      }
     }
     Spacer(Modifier.width(18.dp))
     Column(Modifier.weight(1f).fillMaxHeight()){
      Text("VÉRTICE PLAY",color=cyan,fontSize=12.sp)
      Text(selected?.name ?: page,color=Color.White,fontSize=26.sp,fontWeight=FontWeight.Bold)
      Spacer(Modifier.height(14.dp))
      when {
       page=="Conectar" -> Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Field("Servidor (http:// ou https://)",host){host=it}
        Field("Usuário",user){user=it}
        Field("Senha",pass){pass=it}
        Button(enabled=!busy,onClick={
         busy=true
         scope.launch {
          val result=XtreamApi.authenticate(host,user,pass)
          connected=result.first; status=result.second; busy=false
          if(connected){prefs.edit().putString("host",host).putString("user",user).putString("pass",pass).apply();page="Início"}
         }
        }){Text("Conectar")}
        Text(status,color=muted)
       }
       !connected -> Text("Conecte seu servidor para acessar o catálogo.",color=muted)
       page=="Início" -> Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Explore seu catálogo",color=Color.White,fontSize=20.sp)
        listOf("TV ao vivo","Filmes","Séries").forEach { Button(onClick={selected=null;page=it}){Text(it)} }
       }
       busy -> CircularProgressIndicator()
       else -> {
        if(selected!=null) Text("Use Voltar para retornar às séries.",color=muted)
        if(status.isNotEmpty()) Text(status,color=muted)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){
         items(entries){ entry ->
          Box(Modifier.fillMaxWidth().background(panel,RoundedCornerShape(10.dp)).clickable {
           if(page=="Séries" && selected==null) selected=entry
           else if(entry.url.isNotBlank()) startActivity(Intent(this@MainActivity,PlayerActivity::class.java).putExtra("stream_url",entry.url))
          }.padding(14.dp)){Text(entry.name,color=Color.White)}
         }
        }
       }
      }
     }
    }
   }
   androidx.activity.compose.BackHandler(enabled=selected!=null || page!="Início") {
    if(selected!=null) selected=null else page=if(connected) "Início" else "Conectar"
   }
  }
 }
}
@Composable private fun Field(label:String,value:String,change:(String)->Unit){
 Column { Text(label,color=muted,fontSize=12.sp)
 BasicTextField(value=value,onValueChange=change,singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=Color.White),modifier=Modifier.fillMaxWidth().background(panel,RoundedCornerShape(8.dp)).padding(12.dp)) }
}
