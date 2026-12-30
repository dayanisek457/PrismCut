package studio.prismcut;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.nio.*;
import studio.prismcut.SubjectMap.Region;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Cutout.*;

/** Pick a connected semantic region with a preference for continuity and generate editable camera keys. */
final class Reframe {
    static float[] region(boolean[] mask,int n,int[] queue,float[] previous){
        int best=0;float[] chosen=null;
        for(int i=0;i<mask.length;i++)if(mask[i]){
            int head=0,size=1,sx=0,sy=0;
            queue[0]=i;mask[i]=false;
            while(head<size){
                int pixel=queue[head++],x=pixel%n,y=pixel/n;sx+=x;sy+=y;
                if(x>0&&mask[pixel-1]){mask[pixel-1]=false;queue[size++]=pixel-1;}
                if(x<n-1&&mask[pixel+1]){mask[pixel+1]=false;queue[size++]=pixel+1;}
                if(y>0&&mask[pixel-n]){mask[pixel-n]=false;queue[size++]=pixel-n;}
                if(y<n-1&&mask[pixel+n]){mask[pixel+n]=false;queue[size++]=pixel+n;}
            }
            if(size<n*n/300)continue;
            float x=(sx/(float)size+.5f)/n,y=(sy/(float)size+.5f)/n;
            double distance=previous==null?0:Math.hypot(previous[0]-x,previous[1]-y);
            int score=(int)(size/(1+40*distance*distance));
            if(score>best){best=score;chosen=new float[]{x,y};}
        }
        return chosen;
    }
    static int[] key(float[] center,float source,float target){
        float x=Math.max(1,source/target),y=Math.max(1,target/source);
        float zoom=Math.max(x,y);
        // Fit first, then zoom into the full source so pan can reveal either edge.
        return new int[]{Math.round(100*zoom),pan(center[0],x),pan(center[1],y),0,100,0};
    }
    static int pan(float center,float extent){
        return Math.round(100*Math.max(1-extent,Math.min(extent-1,(1-2*center)*extent)));
    }
    static void choose(Editor e,Clip c){
        if(!SmartSubject.ready(e,c))return;
        e.type.pick("Smart reframe",new String[]{"Follow main subject","Vertical 9:16 · change project canvas",
            "Pick subject in frame","Choose subject type"},i->{
            if(i<2)automatic(e,i==1);
            if(i==2)SmartSubject.pick(e,3);
            if(i==3)e.type.pick("Follow subject type",Arrays.copyOfRange(names,3,names.length),
                k->request(e,c,null,SmartSubject.anchor(e,c),e.p.shape,classes[k+3]));
        });
    }
    static void automatic(Editor e,boolean vertical){
        Clip c=e.p.current();if(!SmartSubject.ready(e,c))return;
        request(e,c,c.subject>=3?c.mask.seed:null,SmartSubject.anchor(e,c),vertical?1:e.p.shape,
            c.subject>=3?classes[c.subject]:-1);
    }
    static void start(Editor e,Clip c,Region seed,long anchor,int shape){
        request(e,c,seed,anchor,shape,seed==null?-1:seed.label());
    }
    static void request(Editor e,Clip c,Region seed,long anchor,int shape,int label){
        if(!SmartSubject.ready(e,c))return;
        if(c.turn!=0||c.flipX||c.flipY){e.toast("Reset rotation and flips before reframing");return;}
        if(!c.still()&&c.out-c.in>60000){e.toast("Split to one minute or less");return;}
        Runnable go=()->scan(e,c,seed,anchor,shape,label);
        boolean replace=c.fill||c.animated()||c.zoom!=100||c.panX!=0||c.panY!=0||c.motionMode!=0;
        if(replace||shape!=e.p.shape||e.p.layered()){
            String message=(shape!=e.p.shape?"Change the whole project to 9:16. ":"")+
                (replace?"Replace this clip’s framing and camera keys. ":"")+
                (e.p.layered()?"Camera movement also moves overlays. ":"")+"You can undo this edit.";
            new android.app.AlertDialog.Builder(e).setTitle("Reframe selected clip?").setMessage(message)
                .setNegativeButton("Cancel",null).setPositiveButton("Reframe",(d,k)->go.run()).show();
        }else go.run();
    }
    // A little push-in on matching canvases leaves room to follow movement.
    static int[] crop(Region r,float source,float target){
        float extra=Math.max(target/source,source/target)<1.12f?1.12f:1;
        float x=extra*Math.max(1,source/target),y=extra*Math.max(1,target/source);
        return new int[]{Math.min(400,(int)Math.ceil(100*Math.max(x,y))),
            pan(r.x(),x),pan(r.y(),y),0,100,0};
    }
    static TreeMap<Long,int[]> smooth(TreeMap<Long,int[]> raw){
        TreeMap<Long,int[]> keys=new TreeMap<>();
        int[] previous=null;long last=0;
        for(var entry:raw.entrySet()){
            int[] now=entry.getValue().clone();long t=entry.getKey();
            var next=raw.higherEntry(t);
            if(previous!=null){
                // Hold across detection gaps and large jumps instead of sweeping through a cut.
                boolean jump=t-last>540||Math.abs(now[1]-previous[1])+Math.abs(now[2]-previous[2])>72;
                if(jump&&t>last+1)keys.put(t-1,previous.clone());
                else for(int i=1;i<=2;i++){
                    int future=next==null||next.getKey()-t>540?now[i]:next.getValue()[i];
                    if(Math.abs(future-now[i])>50)future=now[i];
                    now[i]=Math.round(.25f*previous[i]+.55f*now[i]+.20f*future);
                    if(Math.abs(now[i]-previous[i])<3)now[i]=previous[i];
                }
            }
            // Keep both ends of a hold so a later move never starts early.
            if(keys.size()>1&&Arrays.equals(keys.lastEntry().getValue(),now)&&
                Arrays.equals(keys.lowerEntry(keys.lastKey()).getValue(),now))keys.pollLastEntry();
            keys.put(t,now);
            last=t;previous=now;
        }
        return keys;
    }
    static void scan(Editor e,Clip c,Region seed,long anchor,int shape,int wanted){
        if(!SmartSubject.ready(e,c))return;
        float target=shape==1?9f/16:e.p.width()/(float)e.p.height();
        e.pro.run("Tracking subject",(stop,progress)->{
            TreeMap<Long,int[]> raw=new TreeMap<>();
            MediaMetadataRetriever video=c.still()?null:new MediaMetadataRetriever();
            int samples=0;Region initial=seed;
            try(SmartSubject model=new SmartSubject(e)){
                if(video!=null)video.setDataSource(e,Uri.parse(c.uri));
                long step=Math.max(1,Math.min(250,(c.out-c.in)/4));
                // Start on the chosen frame and track independently in both directions.
                for(int direction:new int[]{1,-1}){
                    Region last=initial;
                    for(long t=direction==1?anchor:anchor-step;t>=c.in&&t<c.out&&!stop.get();t+=step*direction){
                        if(c.still()&&samples>0)break;
                        Bitmap frame=video==null?SmartSubject.still(e,c):SmartSubject.video(video,t);
                        if(frame==null)continue;
                        samples++;
                        float ratio=frame.getWidth()/(float)frame.getHeight();
                        try{
                            if(Math.max(target/ratio,ratio/target)>4.001)throw new IOException("Choose a closer aspect ratio");
                            model.detect(frame);
                        }finally{frame.recycle();}
                        Region found=model.map.select(initial==null?wanted:initial.label(),last,-1);
                        if(found!=null){
                            if(initial==null)initial=found;
                            last=found;raw.put(t,crop(found,ratio,target));
                        }
                        progress.accept((int)Math.min(99,100*samples*step/(c.out-c.in)));
                    }
                }
            }finally{if(video!=null)video.release();}
            if(stop.get())return null;
            if(raw.isEmpty()||!c.still()&&(raw.size()<2||raw.size()*4<samples))
                return ()->e.toast("Too few detections. Try a clearer frame or a shorter clip.");
            TreeMap<Long,int[]> keys=smooth(raw);
            return ()->{
                if(!SmartSubject.ready(e,c))return;
                e.release();
                e.change(()->{
                    e.p.shape=shape;c.fill=c.motion=false;c.motionMode=c.panX=c.panY=0;c.zoom=100;
                    c.keys.points.clear();c.keys.points.putAll(keys);c.keys.easing=1;e.pro.key=keys.firstKey();
                });
                e.toast(keys.size()+" camera keys · Review framing at cuts");
            };
        });
    }
}
