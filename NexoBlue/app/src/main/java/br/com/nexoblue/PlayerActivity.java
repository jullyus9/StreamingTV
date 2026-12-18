package br.com.nexoblue;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.graphics.Color;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        String url=getIntent().getStringExtra("url");
        String title=getIntent().getStringExtra("title");
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        TextView label=new TextView(this);
        label.setText(title==null?"NEON PLAY":title);
        label.setTextColor(Color.WHITE);
        label.setTextSize(17);
        label.setPadding(24,12,24,12);
        root.addView(label);
        PlayerView view=new PlayerView(this);
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        player=new ExoPlayer.Builder(this).build();
        view.setPlayer(player);
        if(url!=null&&!url.isEmpty()){
            player.setMediaItem(MediaItem.fromUri(url));
            player.prepare();
            player.play();
        }
        player.addListener(new Player.Listener(){
            @Override public void onPlayerError(androidx.media3.common.PlaybackException e){
                runOnUiThread(()->Toast.makeText(PlayerActivity.this,"Falha ao reproduzir: "+e.getMessage(),Toast.LENGTH_LONG).show());
            }
        });
    }
    @Override protected void onStop(){super.onStop();if(player!=null){player.release();player=null;}}
}