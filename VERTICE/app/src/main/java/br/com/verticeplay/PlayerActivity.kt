package br.com.verticeplay

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : ComponentActivity() {
 private var exo: ExoPlayer? = null
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val stream = intent.getStringExtra("stream_url") ?: run { finish(); return }
  exo = ExoPlayer.Builder(this).build().also { it.setMediaItem(MediaItem.fromUri(Uri.parse(stream))); it.prepare(); it.playWhenReady = true }
  setContent { MaterialTheme { AndroidView(factory = { PlayerView(it).apply { player = exo; useController = true } }, modifier = Modifier.fillMaxSize()) } }
 }
 override fun onStop() { super.onStop(); exo?.pause() }
 override fun onDestroy() { exo?.release(); exo = null; super.onDestroy() }
}
