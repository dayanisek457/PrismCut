package studio.prismcut;
import android.content.Intent;
import android.net.Uri;
import java.io.File;
import java.util.Arrays;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

final class Buses {
    static boolean populated(Project p,int bus){
        for(Clip c:p.cuts)if(!c.still()&&c.bus==bus)return true;
        if(p.music!=null&&p.musicStart<p.total()&&p.music.bus==bus)return true;
        for(Bed b:p.audio)if(b.at<p.total()&&b.clip.bus==bus)return true;
        return false;
    }
    static Project isolate(Project from,int bus)throws Exception{
        Project q=Project.load(from.save());
        q.hdr=false;q.layers.clear();
        if(bus<4){
            if(!populated(q,bus))throw new IllegalArgumentException("Assign audio to this group first");
            q.studio.solo=1<<bus;q.studio.mute=0;q.studio.master=100;
        }
        return q;
    }
    static void panel(Editor e,int bus){
        Studio studio=e.p.studio;
        boolean supported=Submix.supported(e.p);
        e.full(e.side,studio.liveMix?(supported?"Live submix   ·   On":"Live submix   ·   Bypassed"):"Live submix   ·   Off",
            ()->e.change(()->studio.liveMix=!studio.liveMix),studio.liveMix&&supported?ACTIVE:BUTTON);
        e.hint(e.side,"Experimental stereo groups. Use mono/stereo video with audio tracks starting at zero. Stills or delayed tracks bypass live group effects.");
        e.full(e.side,"Output processing   ·   "+(studio.output==4?"Master":Studio.groups[studio.output]),()->{
            String[] names=Arrays.copyOf(Studio.groups,5);names[4]="Master";
            e.type.pick("Choose processing target",names,i->{studio.output=i;e.inspector(false);});
        },BUTTON);
        int target=studio.output;
        int[] v=studio.fx[target];
        e.hint(e.side,target==4?"Master EQ and compression follow the mix.":studio.liveMix&&supported?"Group EQ and compression follow the group sum.":"Group processing applies to stem export and bounce.");
        e.slider("Low 120 Hz",-12,12,v[0],x->v[0]=x);
        e.slider("Mid 1.2 kHz",-12,12,v[1],x->v[1]=x);
        e.slider("High 6.5 kHz",-12,12,v[2],x->v[2]=x);
        e.slider("Threshold (dBFS)",-48,0,-v[3],x->v[3]=-x);
        e.slider("Compression ratio",1,10,v[4]+1,x->v[4]=x-1);
        e.full(e.side,"Reset output processing",()->e.change(()->Arrays.fill(v,0)),BUTTON);
        e.full(e.side,target==4?"Export master M4A":"Export "+Studio.groups[target]+" stem",()->{
            e.pause();
            e.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/mp4")
                .putExtra(Intent.EXTRA_TITLE,e.p.name+"-"+(target==4?"Master":Studio.groups[target])+".m4a"),30+target);
        },ACTIVE);
        if(target!=4)e.full(e.side,"Bounce to new audio track",()->e.type.pick("Return group · original group will mute",Studio.groups,dest->{
            if(dest==target){e.toast("Select a different return group");return;}
            try{
                Project q=isolate(e.p,target);
                File f=File.createTempFile("mix",".m4a",e.getFilesDir());Uri uri=Uri.fromFile(f);
                e.render(uri,q,()->{
                    try{
                        Clip stem=e.read(uri,true);stem.mime="audio/mp4";stem.bus=dest;
                        stem.name=Studio.groups[target]+" · Bounce";
                        e.change(()->{
                            e.p.studio.mute=(e.p.studio.mute|1<<target)&~(1<<dest);
                            e.p.studio.solo=0;e.audioLane=e.p.audio.size();e.p.audio.add(new Bed(stem,0));
                        });
                    }catch(Exception ex){e.error("Cannot read bounce",ex);}
                },target);
            }catch(Exception ex){e.error("Bounce unavailable",ex);}
        }),BUTTON);
    }
}
