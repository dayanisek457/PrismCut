package studio.prismcut;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.*;
import static studio.prismcut.Project.*;

/** Robust SDR source statistics. Preserve existing color work with a separate node. */
final class AutoLook {
    final int[] hist=new int[256];
    double warmth,green,chroma;
    int count,neutral;
    void sample(int[] pixels){
        for(int p:pixels){
            int r=p>>16&255,g=p>>8&255,b=p&255;
            int y=(54*r+183*g+19*b)>>8;
            if(y<6||y>250||(p>>>24)<128)continue;
            count++;hist[y]++;
            int spread=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
            chroma+=spread;
            if(spread<45&&y>35&&y<220){warmth+=r-b;green+=g-(r+b)*.5;neutral++;}
        }
    }
    int quantile(double q){
        int sum=0;for(int i=0;i<256;i++){sum+=hist[i];if(sum>=q*count)return i;}return 255;
    }
    static int limit(double n,int max){return (int)Math.round(Math.max(-max,Math.min(max,n)));}
    int[] grade(AutoLook ref){
        if(count<50||ref!=null&&ref.count<50)throw new IllegalArgumentException("Too little visible detail");
        int[] g=new int[COUNT];
        double target=ref==null?116:ref.quantile(.5);
        double change=target/quantile(.5);
        if(change>1)change=Math.min(change,Math.max(1,248./quantile(.96)));
        g[EXP]=limit(110*Math.log(change)/Math.log(2),42);
        double width=quantile(.95)-quantile(.05);
        double range=ref==null?178:ref.quantile(.95)-ref.quantile(.05);
        g[CONTRAST]=limit((range-width)*.22,18);
        double sat=ref==null?52:ref.chroma/ref.count;
        g[SAT]=limit((sat-chroma/count)*.38,20);
        if(neutral>count/16&&(ref==null||ref.neutral>ref.count/16)){
            g[TEMP]=limit(((ref==null?0:ref.warmth/ref.neutral)-warmth/neutral)*1.45,25);
            g[TINT]=limit((green/neutral-(ref==null?0:ref.green/ref.neutral))*2,25);
        }
        return g;
    }
    static AutoLook analyze(Editor e,Clip c,AtomicBoolean stop)throws Exception{
        AutoLook stats=new AutoLook();
        if(c.still()){
            ImageDecoder.Source src=ImageDecoder.createSource(e.getContentResolver(),Uri.parse(c.uri));
            Bitmap image=ImageDecoder.decodeBitmap(src,(d,info,s)->{d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);d.setTargetSize(120,90);});
            stats.accept(image);
        }else{
            MediaMetadataRetriever m=new MediaMetadataRetriever();
            try{
                m.setDataSource(e,Uri.parse(c.uri));
                for(int i=0;i<5&&!stop.get();i++){
                    long t=c.in+(c.out-c.in)*(2*i+1)/10;
                    stats.accept(m.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,120,90));
                }
            }finally{m.release();}
        }
        return stats;
    }
    void accept(Bitmap b){
        if(b==null)return;
        try{int[] pixels=new int[b.getWidth()*b.getHeight()];b.getPixels(pixels,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());sample(pixels);}
        finally{b.recycle();}
    }
    static void offer(Editor e){
        Project p=e.p;
        if(p.hdr||p.tracks.locks.contains(Tracks.MAIN)){e.toast("Choose an unlocked SDR project");return;}
        e.type.pick("Offline color · adds a grade node",new String[]{"Auto enhance this shot","Match previous source shot","Auto enhance all shots","Match all to this source shot"},choice->{
            if(choice==1&&p.selected==0){e.toast("Select a shot after the first");return;}
            Clip ref=choice==1?p.cuts.get(p.selected-1):choice==3?p.current():null;
            List<Clip> targets=new ArrayList<>(choice<2?Collections.singletonList(p.current()):p.cuts);
            targets.remove(ref);
            if(targets.isEmpty()){e.toast("Add another shot first");return;}
            if(targets.stream().anyMatch(x->x.nodes.size()>=6)){e.toast("Each shot needs a free grade node");return;}
            e.pro.run("Sampling source frames",(stop,progress)->{
                AutoLook reference=ref==null?null:analyze(e,ref,stop);
                List<int[]> changes=new ArrayList<>();
                for(Clip c:targets){
                    if(stop.get())return null;
                    changes.add(analyze(e,c,stop).grade(reference));progress.accept(100*changes.size()/targets.size());
                }
                return ()->e.change(()->{
                    for(int i=0;i<targets.size();i++){Clip c=targets.get(i);c.addNode();c.replaceGrade(changes.get(i));}
                });
            });
        });
    }
}
