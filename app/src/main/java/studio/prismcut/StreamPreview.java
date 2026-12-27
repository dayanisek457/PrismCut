package studio.prismcut;
import android.app.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import static studio.prismcut.Editor.*;

/** Playback is scoped to the preview dialog, separate from project media. */
final class StreamPreview {
    final Editor e;
    final Dialog dialog;
    final TextView clock; TextView play;
    final SeekBar seek;
    ExoPlayer player;
    String fallback;
    boolean scrubbing;
    final Runnable tick=new Runnable(){
        public void run(){
            if(player==null)return;
            long len=player.getDuration(),at=player.getCurrentPosition();
            if(!scrubbing&&len>0){
                seek.setProgress((int)(1000L*at/len));
                clock.setText(Timeline.time(at)+"  /  "+Timeline.time(len));
            }
            e.ui.postDelayed(this,250);
        }
    };
    void stop(){
        e.ui.removeCallbacks(tick);
        if(player!=null){ExoPlayer old=player;player=null;old.release();}
        if(e.stream==this)e.stream=null;
    }
    void open(String url){
        if(!Stock.trusted(url))throw new IllegalArgumentException();
        player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();
    }
    StreamPreview(Editor editor,String title,String url,String original,boolean video,Runnable add){
        this(editor,title,url,original,video,add,false);
    }
    StreamPreview(Editor editor,String title,String url,String original,boolean video,Runnable add,boolean gif){
        e=editor;e.pause();
        if(e.stream!=null)e.stream.dialog.dismiss();
        e.stream=this;
        fallback=original.equals(url)?null:original;
        dialog=new Dialog(e,android.R.style.Theme_Material_Dialog_NoActionBar);
        LinearLayout l=e.box(false,BG);
        LinearLayout header=e.row(l);
        e.add(header,e.label(title,15,TEXT),0,46,1);
        e.button(header,"Close",dialog::dismiss,BUTTON,0);
        TextureView screen=new TextureView(e);
        int height=e.getResources().getConfiguration().screenHeightDp;
        if(video)e.add(l,screen,-1,Math.max(92,Math.min(410,height-242)),0);
        clock=e.label("Buffering…",13,MUTED);e.add(l,clock,-1,32,0);
        seek=new SeekBar(e);seek.setMax(1000);e.add(l,seek,-1,44,0);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){scrubbing=true;}
            public void onProgressChanged(SeekBar s,int n,boolean user){}
            public void onStopTrackingTouch(SeekBar s){
                if(player!=null&&player.getDuration()>0)player.seekTo(player.getDuration()*s.getProgress()/1000);
                scrubbing=false;
            }
        });
        LinearLayout row=e.row(l);
        play=e.button(row,"Pause",()->{
            if(player==null)return;
            if(player.getPlaybackState()==Player.STATE_ENDED){player.seekTo(0);player.play();play.setText("Pause");}
            else if(player.getPlayWhenReady())player.pause();else player.play();
        },BUTTON,1);

        e.button(row,gif?"Open GIPHY":video?"Add video":"Add MP3",()->{stop();dialog.dismiss();add.run();},ACCENT,1);
        dialog.setContentView(l);dialog.setOnDismissListener(d->stop());dialog.show();
        dialog.getWindow().setLayout(Math.min(e.dp(660),e.getResources().getDisplayMetrics().widthPixels),-2);
        try{
            player=new ExoPlayer.Builder(e).build();
            if(gif)player.setRepeatMode(Player.REPEAT_MODE_ONE);
            if(video)player.setVideoTextureView(screen);
            player.setAudioAttributes(AudioAttributes.DEFAULT,true);
            player.addListener(new Player.Listener(){
                public void onVideoSizeChanged(VideoSize size){
                    if(size.width==0||size.height==0)return;
                    screen.post(()->{
                        float w=screen.getWidth(),h=screen.getHeight();if(w<=0||h<=0)return;
                        float ratio=size.width*size.pixelWidthHeightRatio*h/(size.height*w);
                        android.graphics.Matrix m=new android.graphics.Matrix();
                        m.setScale(Math.min(1,ratio),Math.min(1,1/ratio),w/2,h/2);screen.setTransform(m);
                    });
                }
                public void onPlayWhenReadyChanged(boolean ready,int reason){play.setText(ready?"Pause":"Play");}
                public void onPlaybackStateChanged(int state){if(state==Player.STATE_ENDED)play.setText("Replay");}
                public void onPlayerError(PlaybackException ex){
                    if(player==null)return;
                    if(fallback!=null){String other=fallback;fallback=null;open(other);}
                    else failed();
                }
            });
            open(url);tick.run();
        }catch(RuntimeException problem){failed();}
    }
    void failed(){
        stop();clock.setText("Preview unavailable · Try another result");play.setEnabled(false);seek.setEnabled(false);
    }
}
