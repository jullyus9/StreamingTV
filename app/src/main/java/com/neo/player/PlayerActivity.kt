package com.neo.player
import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
class PlayerActivity:Activity(){
 private var player:ExoPlayer?=null;private lateinit var url:String;private lateinit var category:String
 private var urls=arrayListOf<String>();private var names=arrayListOf<String>();private var index=0;private lateinit var title:TextView
 override fun onCreate(b:Bundle?){super.onCreate(b);url=intent.getStringExtra("url").orEmpty();category=intent.getStringExtra("category").orEmpty()
  urls=intent.getStringArrayListExtra("live_urls")?:arrayListOf();names=intent.getStringArrayListExtra("live_names")?:arrayListOf();index=intent.getIntExtra("live_index",0)
  val frame=FrameLayout(this);val pv=PlayerView(this).apply{useController=true;keepScreenOn=true}
  title=TextView(this).apply{text=intent.getStringExtra("name").orEmpty();textSize=16f;setTextColor(android.graphics.Color.WHITE);setBackgroundColor(0x99000000.toInt());setPadding(22,12,22,12)}
  frame.addView(pv,FrameLayout.LayoutParams(-1,-1));frame.addView(title,FrameLayout.LayoutParams(-1,FrameLayout.LayoutParams.WRAP_CONTENT));setContentView(frame)
  player=ExoPlayer.Builder(this).build().also{p->pv.player=p;p.setMediaItem(MediaItem.fromUri(url));p.prepare();val pos=intent.getLongExtra("resume",0);if(category!="TV ao vivo"&&pos>0)p.seekTo(pos);p.playWhenReady=true
   p.addListener(object:Player.Listener{override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED&&category!="TV ao vivo")ProgressStore.clear(this@PlayerActivity,url)}})}
 }
 override fun dispatchKeyEvent(e:KeyEvent):Boolean{
  if(e.action==KeyEvent.ACTION_DOWN&&category=="TV ao vivo")when(e.keyCode){
   KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_CHANNEL_UP->{change(-1);return true}
   KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_CHANNEL_DOWN->{change(1);return true}
  };return super.dispatchKeyEvent(e)
 }
 private fun change(step:Int){if(urls.isEmpty())return;index=(index+step+urls.size)%urls.size;url=urls[index];title.text=names.getOrNull(index)?:"Canal";player?.setMediaItem(MediaItem.fromUri(url));player?.prepare();player?.playWhenReady=true}
 override fun onPause(){if(category!="TV ao vivo")player?.let{ProgressStore.save(this,url,it.currentPosition,it.duration)};super.onPause()}
 override fun onStop(){if(category!="TV ao vivo")player?.let{ProgressStore.save(this,url,it.currentPosition,it.duration)};super.onStop()}
 override fun onDestroy(){player?.release();player=null;super.onDestroy()}
}