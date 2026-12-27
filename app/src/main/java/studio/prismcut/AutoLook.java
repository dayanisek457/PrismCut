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
    int count,neutral,deep,bright,visible;
    void sample(int[] pixels){
        for(int p:pixels){
            int r=p>>16&255,g=p>>8&255,b=p&255;
            int y=(54*r+183*g+19*b)>>8;
            if((p>>>24)<128)continue;
            visible++;if(y<20)deep++;if(Math.max(r,Math.max(g,b))>244)bright++;
            if(y<6||y>250)continue;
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
    // Avoid forcing night shots, white pages and deliberate palettes toward middle grey.
    int[] enhance(){
        int[] g=new int[COUNT];
        int mid=quantile(.5),lo=quantile(.05),hi=quantile(.95);
        boolean protectLights=bright*50>visible||hi>235;
        boolean protectBlacks=deep*10>visible||lo<25;
        if(mid<98){
            if(!protectLights&&!protectBlacks){
                double lift=Math.min(96.0/mid,235.0/quantile(.99));
                g[EXP]=limit(Math.max(0,55*Math.log(lift)/Math.log(2)),16);
            }
        }else if(mid>170&&!protectBlacks&&bright*5<visible){
            g[EXP]=limit((170-mid)*.23,10);
        }

        double color=chroma/count;
        if(color>10&&color<38)g[SAT]=limit((38-color)*.22,5);
        if(neutral>count/2&&color>6&&color<28&&Math.abs(warmth/neutral)<8){
            g[TEMP]=limit(-warmth/neutral*.25,4);
            g[TINT]=limit(green/neutral*.35,4);
        }
        return g;
    }
    int[] grade(AutoLook ref){
        if(ref==null&&count<50)return new int[COUNT];
        if(count<50||ref!=null&&ref.count<50)throw new IllegalArgumentException("Too little visible detail");
        int[] g=new int[COUNT];
        if(ref==null)return enhance();
        double target=ref.quantile(.5);
        double change=target/quantile(.5);
        if(change>1)change=Math.min(change,Math.max(1,248./quantile(.96)));
        g[EXP]=limit(110*Math.log(change)/Math.log(2),42);
        double width=quantile(.95)-quantile(.05);
        double range=ref.quantile(.95)-ref.quantile(.05);
        g[CONTRAST]=limit((range-width)*.22,18);
        double sat=ref.chroma/ref.count;
        g[SAT]=limit((sat-chroma/count)*.38,20);
        if(neutral>count/16&&ref.neutral>ref.count/16){
            g[TEMP]=limit(((ref.warmth/ref.neutral)-warmth/neutral)*1.45,25);
            g[TINT]=limit((green/neutral-(ref.green/ref.neutral))*2,25);
        }
        return g;
    }
    static AutoLook analyze(Editor e,Clip c,AtomicBoolean stop)throws Exception{
        AutoLook stats=new AutoLook();
        if(c.still()){
            ImageDecoder.Source src=ImageDecoder.createSource(e.getContentResolver(),Uri.parse(c.uri));
            Bitmap image=ImageDecoder.decodeBitmap(src,(d,info,s)->{d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                double scale=Math.min(1,320.0/Math.max(w,h));
                d.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));});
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
    static boolean alreadyApplied(Clip c,int[] g){
        for(int i=0;i<c.nodes.size();i++)if((c.disabled&(1<<i))==0&&Arrays.equals(c.nodes.get(i),g))return true;
        return false;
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
                    int[] g=analyze(e,c,stop).grade(reference);
                    changes.add(reference==null&&alreadyApplied(c,g)?new int[COUNT]:g);progress.accept(100*changes.size()/targets.size());
                }
                if(changes.stream().allMatch(g->Arrays.equals(g,new int[COUNT])))
                    return ()->e.toast("Already balanced · No changes");
                return ()->{e.release();e.change(()->{
                    for(int i=0;i<targets.size();i++){
                        if(Arrays.equals(changes.get(i),new int[COUNT]))continue;
                        Clip c=targets.get(i);c.addNode();c.replaceGrade(changes.get(i));
                    }
                });e.toast("Color adjusted · Undo to revert");};
            });
        });
    }
}
