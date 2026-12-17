package br.com.verticeplay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

private val bg = Color(0xFF050811)
private val panel = Color(0xFF0D1729)
private val blue = Color(0xFF1677FF)
private val cyan = Color(0xFF28C5FF)
private val muted = Color(0xFF9AAAC2)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val prefs = getSharedPreferences("vertice", MODE_PRIVATE)
  setContent {
   var host by remember { mutableStateOf(prefs.getString("host", "") ?: "") }
   var user by remember { mutableStateOf(prefs.getString("user", "") ?: "") }
   var pass by remember { mutableStateOf(prefs.getString("pass", "") ?: "") }
   var connected by remember { mutableStateOf(false) }
   var status by remember { mutableStateOf("Conecte seu servidor para começar.") }
   var busy by remember { mutableStateOf(false) }
   var page by remember { mutableStateOf("Início") }
   val scope = rememberCoroutineScope()
   MaterialTheme(colorScheme = darkColorScheme(primary = blue, background = bg, surface = panel)) {
    Row(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0A1A33), bg))).padding(28.dp)) {
     Column(Modifier.width(185.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("VÉRTICE", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
      Text("P L A Y", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(20.dp))
      listOf("Início", "TV ao vivo", "Filmes", "Séries", "Minha lista", "Conectar").forEach { item ->
       var focused by remember { mutableStateOf(false) }
       Box(Modifier.fillMaxWidth().background(if (page == item || focused) blue.copy(alpha=.24f) else Color.Transparent, RoundedCornerShape(10.dp)).border(if (page == item || focused) 1.dp else 0.dp, if (page == item || focused) blue else Color.Transparent, RoundedCornerShape(10.dp)).onFocusChanged { focused = it.isFocused }.clickable { page = item }.focusable().padding(13.dp)) {
        Text(item, color = if (page == item || focused) Color.White else muted, fontWeight = FontWeight.SemiBold)
       }
      }
      Spacer(Modifier.weight(1f))
      Text(if (connected) "● ONLINE" else "● OFFLINE", color = if (connected) cyan else muted, fontSize = 11.sp)
     }
     Column(Modifier.weight(1f).fillMaxHeight()) {
      Text("SUA CENTRAL DE ENTRETENIMENTO", color = cyan, fontSize = 11.sp, letterSpacing = 2.sp)
      Text(if (page == "Início") "Tudo em um só lugar." else page, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(22.dp))
      if (!connected || page == "Conectar") {
       Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(20.dp)).border(1.dp, blue.copy(alpha=.5f), RoundedCornerShape(20.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Conectar ao seu provedor", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Informe os dados Xtream Codes do seu serviço.", color = muted, fontSize = 13.sp)
        Field("Endereço do servidor", host) { host = it }
        Field("Usuário", user) { user = it }
        Field("Senha", pass) { pass = it }
        Button(enabled = !busy && host.isNotBlank() && user.isNotBlank() && pass.isNotBlank(), onClick = {
         busy = true; status = "Validando acesso…"
         scope.launch {
          val result = XtreamApi.authenticate(host, user, pass)
          busy = false; connected = result.first; status = result.second
          if (result.first) { prefs.edit().putString("host",host).putString("user",user).putString("pass",pass).apply(); page = "Início" }
         }
        }) { Text(if (busy) "CONECTANDO…" else "CONECTAR SERVIDOR") }
        Text(status, color = if (connected) cyan else muted, fontSize = 12.sp)
       }
      } else {
       Box(Modifier.fillMaxWidth().height(210.dp).background(Brush.horizontalGradient(listOf(Color(0xFF12366B), Color(0xFF07101F))), RoundedCornerShape(20.dp)).border(1.dp, blue.copy(alpha=.6f), RoundedCornerShape(20.dp)).padding(25.dp)) {
        Column(Modifier.align(Alignment.CenterStart)) {
         Text("EXPERIÊNCIA PREMIUM", color = cyan, letterSpacing = 3.sp, fontSize = 11.sp)
         Text("Seu próximo play\ncomeça aqui.", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp)
         Text("VÉRTICE Play • Preto e azul", color = muted, fontSize = 13.sp)
        }
       }
       Spacer(Modifier.height(20.dp))
       Text("Explore por categoria", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
       Spacer(Modifier.height(12.dp))
       Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("TV AO VIVO", "FILMES", "SÉRIES").forEach { label ->
         Box(Modifier.weight(1f).height(105.dp).background(panel, RoundedCornerShape(15.dp)).border(1.dp, blue.copy(alpha=.5f), RoundedCornerShape(15.dp)).clickable { page = label }.focusable().padding(16.dp), contentAlignment = Alignment.BottomStart) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
        }
       }
       Spacer(Modifier.height(18.dp))
       Text("Servidor conectado. A sincronização do catálogo será habilitada na próxima etapa.", color = muted, fontSize = 12.sp)
      }
     }
    }
   }
  }
 }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
 Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
  Text(label, color = muted, fontSize = 12.sp)
  BasicTextField(value = value, onValueChange = onChange, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp), modifier = Modifier.fillMaxWidth().background(bg, RoundedCornerShape(9.dp)).border(1.dp, blue.copy(alpha=.4f), RoundedCornerShape(9.dp)).padding(13.dp))
 }
}
