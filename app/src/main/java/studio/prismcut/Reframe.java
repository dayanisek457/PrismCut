package studio.prismcut;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.nio.*;
import org.tensorflow.lite.Interpreter;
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
    static void choose(Editor e,Project.Clip clip){
        if(e.p.hdr||clip.turn!=0||clip.flipX||clip.flipY){e.toast("Use unrotated, unflipped SDR video");return;}
        if(clip.out-clip.in>60000){e.toast("Split to one minute or less");return;}
        e.type.pick("Auto reframe · replaces camera keys",Arrays.copyOfRange(names,3,names.length),n->scan(e,clip,classes[n+3]));
    }
    static void scan(Editor e,Project.Clip clip,int id){
        float target=e.p.width()/(float)e.p.height();
        e.pro.run("Offline subject framing",(stop,progress)->{
            TreeMap<Long,int[]> keys=new TreeMap<>();
            MediaMetadataRetriever m=new MediaMetadataRetriever();
            int[] pixels=new int[PIX],queue=new int[PIX];boolean[] mask=new boolean[PIX];
            ByteBuffer in=direct(PIX*12),out=direct(PIX*84);float[] last=null;
            try(InputStream asset=e.getAssets().open("deeplab_v3.tflite")){
                ByteBuffer model=direct(asset.available());byte[] buffer=new byte[32768];
                for(int n;(n=asset.read(buffer))!=-1;)model.put(buffer,0,n);
                model.rewind();m.setDataSource(e,Uri.parse(clip.uri));
                try(Interpreter net=new Interpreter(model,new Interpreter.Options().setNumThreads(2))){
                    for(long t=clip.in;t<clip.out&&!stop.get();t+=250){
                        Bitmap frame=m.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,768,768);
                        if(frame==null)continue;
                        float ratio=frame.getWidth()/(float)frame.getHeight();
                        if(Math.max(target/ratio,ratio/target)>4.01)throw new IOException("Choose a closer aspect ratio");
                        Bitmap b=Bitmap.createScaledBitmap(frame,N,N,true);
                        b.getPixels(pixels,0,N,0,0,N,N);if(b!=frame)b.recycle();frame.recycle();
                        in.clear();out.clear();
                        for(int rgb:pixels)for(int k=16;k>=0;k-=8)in.putFloat(((rgb>>k)&255)/127.5f-1);
                        in.rewind();net.run(in,out);out.rewind();FloatBuffer scores=out.asFloatBuffer();
                        for(int i=0;i<PIX;i++){
                            int winner=-1;float high=-Float.MAX_VALUE;
                            for(int k=0;k<21;k++){float v=scores.get();if(v>high){high=v;winner=k;}}
                            mask[i]=winner==id;
                        }
                        float[] found=region(mask,N,queue,last);
                        if(found!=null){
                            if(last!=null)for(int k=0;k<2;k++)found[k]=last[k]*.55f+found[k]*.45f;
                            last=found;keys.put(t,key(last,ratio,target));
                        }
                        progress.accept((int)(100*(t-clip.in)/(clip.out-clip.in)));
                    }
                }
            }finally{m.release();}
            return ()->{
                if(keys.size()<2){e.toast("Subject not found in enough frames");return;}
                e.change(()->{clip.fill=false;clip.motion=false;clip.motionMode=0;clip.keys.points.clear();
                    clip.keys.points.putAll(keys);clip.keys.easing=1;e.pro.key=keys.firstKey();e.pro.mode=1;});
                e.toast(keys.size()+" camera keys · review gaps and crossings");
            };
        });
    }
}
