package br.com.nexoblue;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.graphics.Color;
import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {
 private ExoPlayer player; private PlayerView view; private TextView status; private String streamUrl,title; private boolean live;
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);getWindow().getDecorView().setSystemUiVisibility(4|1024|512);streamUrl=getIntent().getStringExtra("url");title=getIntent().getStringExtra("title");live=getIntent().getBooleanExtra("live",false);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.BLACK);status=new TextView(this);status.setText(title+"  •  CONECTANDO...");status.setTextColor(Color.WHITE);status.setTextSize(15);status.setPadding(22,12,22,12);root.addView(status);view=new PlayerView(this);view.setUseController(true);view.setControllerAutoShow(true);view.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);root.addView(view,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);startPlayback();}
 private void startPlayback(){try{DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent("VLC/3.0.20 LibVLC/3.0.20").setConnectTimeoutMs(20000).setReadTimeoutMs(30000).setAllowCrossProtocolRedirects(true);DefaultMediaSourceFactory media=new DefaultMediaSourceFactory(this).setDataSourceFactory(http);player=new ExoPlayer.Builder(this).setMediaSourceFactory(media).build();view.setPlayer(player);player.addListener(new Player.Listener(){@Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_BUFFERING)status.setText(title+"  •  CARREGANDO...");else if(state==Player.STATE_READY)status.setText(title);else if(state==Player.STATE_ENDED)status.setText(title+"  •  FINALIZADO");}@Override public void onPlayerError(PlaybackException e){status.setText("ERRO NA REPRODUÇÃO");Toast.makeText(PlayerActivity.this,"Falha no stream: "+e.errorCodeName+" — "+e.getMessage(),Toast.LENGTH_LONG).show();}});MediaItem item=new MediaItem.Builder().setUri(Uri.parse(streamUrl)).build();player.setMediaItem(item);player.prepare();player.play();}catch(Exception e){Toast.makeText(this,"Não foi possível iniciar o player: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
 @Override protected void onStop(){super.onStop();release();}
 @Override protected void onDestroy(){release();super.onDestroy();}
 private void release(){if(player!=null){player.release();player=null;}}
}
