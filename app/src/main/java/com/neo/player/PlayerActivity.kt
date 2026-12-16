package com.neo.player
import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.Gravity
import android.view.View
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
class PlayerActivity:Activity(){
 private var player:ExoPlayer?=null;private lateinit var url:String;private lateinit var category:String
 private var urls=arrayListOf<String>();private var names=arrayListOf<String>();private var index=0
 private val handler=Handler(Looper.getMainLooper());private var channelOverlay:TextView?=null
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
 private val hideChannelOverlay=Runnable{channelOverlay?.visibility=View.GONE}
 private fun showChannelName(value:String){if(category!="TV ao vivo"||value.isBlank())return;val overlay=channelOverlay?:return;overlay.text=value;overlay.visibility=View.VISIBLE;handler.removeCallbacks(hideChannelOverlay);handler.postDelayed(hideChannelOverlay,3000)}
 override fun onCreate(b:Bundle?){super.onCreate(b);window.decorView.systemUiVisibility=(android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);url=intent.getStringExtra("url").orEmpty();category=intent.getStringExtra("category").orEmpty()
  if(url.isBlank()){Toast.makeText(this,"Endereço de reprodução inválido.",Toast.LENGTH_LONG).show();finish();return}
  urls=intent.getStringArrayListExtra("live_urls")?:arrayListOf();names=intent.getStringArrayListExtra("live_names")?:arrayListOf();index=intent.getIntExtra("live_index",0)
  val frame=FrameLayout(this);val pv=PlayerView(this).apply{useController=true;keepScreenOn=true}
  frame.addView(pv,FrameLayout.LayoutParams(-1,-1))
  channelOverlay=TextView(this).apply{setTextColor(Color.WHITE);textSize=17f;typeface=android.graphics.Typeface.DEFAULT_BOLD;setPadding(dp(16),dp(10),dp(16),dp(10));background=GradientDrawable().apply{setColor(0xD9081422.toInt());cornerRadius=dp(10).toFloat();setStroke(dp(1),Color.rgb(0,166,255))};visibility=View.GONE;isFocusable=false}
  frame.addView(channelOverlay,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START).apply{leftMargin=dp(22);topMargin=dp(22)})
  setContentView(frame)
  if(category=="TV ao vivo")showChannelName(intent.getStringExtra("name").orEmpty())
  player=ExoPlayer.Builder(this).build().also{p->pv.player=p;p.setMediaItem(MediaItem.fromUri(url));p.prepare();val pos=intent.getLongExtra("resume",0);if(category!="TV ao vivo"&&pos>0)p.seekTo(pos);p.playWhenReady=true
   p.addListener(object:Player.Listener{override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED&&category!="TV ao vivo")ProgressStore.clear(this@PlayerActivity,url)};override fun onPlayerError(error:androidx.media3.common.PlaybackException){Toast.makeText(this@PlayerActivity,"Não foi possível reproduzir este conteúdo. Verifique o formato ou a disponibilidade no servidor.",Toast.LENGTH_LONG).show()}})}
 }
 override fun dispatchKeyEvent(e:KeyEvent):Boolean{
  if(e.action==KeyEvent.ACTION_DOWN&&category=="TV ao vivo")when(e.keyCode){
   KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_CHANNEL_UP->{change(-1);return true}
   KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_CHANNEL_DOWN->{change(1);return true}
  };return super.dispatchKeyEvent(e)
 }
 private fun change(step:Int){if(urls.isEmpty())return;index=(index+step+urls.size)%urls.size;url=urls[index];player?.setMediaItem(MediaItem.fromUri(url));player?.prepare();player?.playWhenReady=true;showChannelName(names.getOrNull(index).orEmpty())}
 override fun onPause(){if(category!="TV ao vivo")player?.let{ProgressStore.save(this,url,it.currentPosition,it.duration)};super.onPause()}
 override fun onStop(){if(category!="TV ao vivo")player?.let{ProgressStore.save(this,url,it.currentPosition,it.duration)};super.onStop()}
 override fun onDestroy(){handler.removeCallbacks(hideChannelOverlay);player?.release();player=null;super.onDestroy()}
}