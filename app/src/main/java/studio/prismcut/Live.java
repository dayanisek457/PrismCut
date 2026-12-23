package studio.prismcut;
import android.app.*;
import android.graphics.SurfaceTexture;
import android.view.*;
import android.widget.*;
import android.media.MediaPlayer;
import android.net.Uri;
import java.util.*;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

/** The left decoder provides the timebase. Nothing touches the timeline until Apply. */
final class Live {
    final Editor e;
    final Clip[] angles;
    final MediaPlayer[] players=new MediaPlayer[4];
    final Button[] switches=new Button[4];
    final boolean[] ready=new boolean[4];
    final TreeMap<Long,Integer> decisions=new TreeMap<>();
    final long start,end;
    final long[] offset=new long[4];
    AlertDialog dialog;
    TextView clock;
    Button play;
    boolean closed,running;
    long now,corrected;
    Live(Editor e,Clip... chosen){
        this.e=e;angles=chosen;start=now=e.p.cursor;end=e.p.start(e.p.selected)+e.p.current().duration();
        for(int i=0;i<angles.length;i++)offset[i]=e.p.studio.sync.getOrDefault(angles[i].uri,angles[i].in);
    }
    static boolean conform(Project p,TreeMap<Long,Integer> edits,Clip[] angles){
        for(Map.Entry<Long,Integer> cut:edits.entrySet()){
            p.seek(cut.getKey());
            if(!Studio.switchTo(p,angles[cut.getValue()]))return false;
        }
        return true;
    }
    void open(){
        if(!EditOps.normal(e.p.current())||end-start<160){e.toast("Select a normal-speed shot with time remaining");return;}
        for(int i=0;i<angles.length;i++)if(start+offset[i]<0||end+offset[i]>angles[i].length||end+offset[i]>Integer.MAX_VALUE){
            e.toast("All angles must cover the rest of the shot. Check Sync.");return;
        }
        e.pause();e.release();e.suite.live=this;
        LinearLayout l=e.box(false,PANEL),row=null;
        for(int i=0;i<angles.length;i++){
            if(i%2==0)row=e.row(l);
            int index=i;
            LinearLayout col=e.box(false,PANEL);int height=angles.length>2?110:162;e.add(row,col,0,height+50,1);
            TextureView view=new TextureView(e);e.add(col,view,-1,height,0);
            view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
                public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){prepare(index,t);}
                public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
                public void onSurfaceTextureUpdated(SurfaceTexture t){}
                public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(!closed)close();return true;}
            });
            switches[i]=new Button(e);switches[i].setText(("ABCD".charAt(i)+"   ")+angles[i].name);
            switches[i].setSingleLine();switches[i].setOnClickListener(v->mark(index));e.add(col,switches[i],-1,48,0);
        }
        clock=e.label("Preparing cameras…",14,MUTED);e.add(l,clock,-1,36,0);
        play=new Button(e);play.setText("Play");play.setEnabled(false);play.setOnClickListener(v->toggle());e.add(l,play,-1,44,0);
        e.hint(l,"Monitor audio follows A. Tap an angle to record cuts. Timeline audio follows the chosen shots.");
        ScrollView scroll=new ScrollView(e);scroll.addView(l);
        dialog=new AlertDialog.Builder(e).setTitle("Live switch").setView(scroll).setNegativeButton("Discard",null)
            .setNeutralButton("Undo cut",null).setPositiveButton("Apply",null).create();
        dialog.setOnDismissListener(d->close());dialog.show();
        dialog.getButton(-3).setOnClickListener(v->{decisions.pollLastEntry();display();});
        dialog.getButton(-1).setOnClickListener(v->{
            if(decisions.isEmpty()){dialog.dismiss();return;}
            try{
                Project draft=Project.load(e.p.save());
                if(!conform(draft,decisions,angles)){e.toast("Cannot apply. Leave 80 ms between cuts.");return;}
                draft.seek(start);dialog.dismiss();e.change(()->{e.p.cuts.clear();e.p.cuts.addAll(draft.cuts);e.p.seek(start);});
            }catch(Exception ex){e.error("Cut failed",ex);}
        });
    }
    void prepare(int i,SurfaceTexture t){
        if(closed)return;
        try{
            MediaPlayer m=players[i]=new MediaPlayer();
            Surface s=new Surface(t);try{m.setSurface(s);}finally{s.release();}
            if(i==1)m.setVolume(0,0);
            m.setOnErrorListener((mp,a,b)->{fail();return true;});
            m.setOnPreparedListener(mp->{if(!closed)try{mp.seekTo(start+offset[i],MediaPlayer.SEEK_CLOSEST);}catch(Exception ex){fail();}});
            m.setOnSeekCompleteListener(mp->{if(!closed){ready[i]=true;play.setEnabled(prepared());display();}});
            m.setDataSource(e,Uri.parse(angles[i].uri));m.prepareAsync();
        }catch(Exception ex){fail();}
    }
    boolean prepared(){for(int i=0;i<angles.length;i++)if(!ready[i])return false;return true;}
    void mark(int i){
        if(!prepared()||end-now<80)return;
        if(!decisions.isEmpty()&&now-decisions.lastKey()<80)decisions.pollLastEntry();
        if(decisions.isEmpty()||decisions.lastEntry().getValue()!=i)decisions.put(now,i);
        display();
    }
    void display(){
        clock.setText(Timeline.time(now)+"   /   "+Timeline.time(end)+"      "+decisions.size()+" cuts");
        for(int i=0;i<angles.length;i++)switches[i].setBackgroundColor(!decisions.isEmpty()&&decisions.lastEntry().getValue()==i?ACTIVE:BUTTON);
    }
    void toggle(){
        try{
            if(running){running=false;e.ui.removeCallbacks(tick);for(MediaPlayer m:players)if(m!=null)m.pause();play.setText("Play");}
            else if(now<end){for(MediaPlayer m:players)if(m!=null)m.start();running=true;play.setText("Pause");e.ui.post(tick);}
        }catch(Exception ex){fail();}
    }
    final Runnable tick=new Runnable(){public void run(){
        if(!running||closed)return;
        try{
            now=Math.max(start,Math.min(end,players[0].getCurrentPosition()-offset[0]));display();
            if(now>=end-20||!players[0].isPlaying()&&now>=end-100){toggle();play.setEnabled(false);return;}
            if(now-corrected>750){
                corrected=now;
                for(int i=1;i<angles.length;i++)if(Math.abs(players[i].getCurrentPosition()-offset[i]-now)>120)
                    players[i].seekTo(now+offset[i],MediaPlayer.SEEK_CLOSEST);
            }
            e.ui.postDelayed(this,33);
        }catch(Exception ex){fail();}
    }};
    void fail(){if(!closed){close();e.toast("Grid playback unavailable. Use paused angle selection.");}}
    void close(){
        if(closed)return;closed=true;running=false;e.ui.removeCallbacks(tick);e.suite.live=null;
        for(MediaPlayer m:players)if(m!=null)m.release();
        if(dialog!=null&&dialog.isShowing())dialog.dismiss();
        if(e.active&&!e.isDestroyed())e.preview();
    }
}
