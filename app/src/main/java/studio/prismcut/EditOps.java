package studio.prismcut;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Source trims are applied only after checking every affected handle. */
final class EditOps {
    static boolean normal(Clip c){return c.speed==100&&c.endRate==0;}
    static boolean valid(Clip c,long a,long b){return normal(c)&&a>=0&&b<=c.length&&b-a>=80;}
    static boolean trim(Project p,int mode,long d){
        int i=p.selected;Clip c=p.current();if(c==null||d==0)return false;
        Clip a=i==0?null:p.cuts.get(i-1),b=i+1<p.cuts.size()?p.cuts.get(i+1):null;
        if(mode==0){
            if(!valid(c,c.in+d,c.out+d))return false;
            c.in+=d;c.out+=d;
        }else if(mode==1){
            if(b==null||!valid(c,c.in,c.out+d)||!valid(b,b.in+d,b.out))return false;
            c.out+=d;b.in+=d;
        }else{
            if(a==null||b==null||!valid(a,a.in,a.out+d)||!valid(b,b.in+d,b.out))return false;
            a.out+=d;b.in+=d;p.cursor+=d;
        }
        p.seek(Math.max(p.start(i),Math.min(p.cursor,p.start(i+1)-1)));return true;
    }
    static boolean join(Project p){
        int i=p.selected;if(i+1>=p.cuts.size())return false;
        Clip a=p.current(),b=p.cuts.get(i+1);
        if(!a.uri.equals(b.uri)||a.out!=b.in||!normal(a)||!normal(b))return false;
        a.out=b.out;p.cuts.remove(i+1);return true;
    }
    static boolean dissolve(Project p,int ms){
        int i=p.selected;if(i+1>=p.cuts.size()||p.hideLayers||p.hdr)return false;
        Clip a=p.current(),b=p.cuts.get(i+1);
        if(!normal(a)||!normal(b)||a.out+ms>a.length||b.duration()<ms||a.fade+b.fade>0)return false;
        Layer l=new Layer(a,p.start(i+1));l.clip.in=a.out;l.clip.out=a.out+ms;
        l.track=p.layers.isEmpty()?0:p.highest()+1;l.size=l.endSize=100;l.x=l.y=l.endX=l.endY=0;
        l.motion=true;l.interpolation=1;l.endOpacity=0;l.bridge=true;
        return p.place(l,l.at);
    }
    static Project assembly(Project p){
        Project q=new Project();q.shape=p.shape;q.resolution=p.resolution;q.fps=p.fps;q.burn=p.burn;q.caption=p.caption.copy();
        q.name=p.name+" · Selects";q.bin.addAll(p.bin);return q;
    }
    static Project selects(Project p,boolean[] include){
        Project q=assembly(p);int n=0;
        for(Clip c:p.cuts)for(Cue line:c.cues){
            if(!include[n++])continue;
            Clip item=c.copy();item.in=Math.max(c.in,line.from);item.out=Math.min(c.out,line.to);
            if(item.out-item.in<80)continue;
            item.cues.removeIf(x->x.to<=item.in||x.from>=item.out);q.cuts.add(item);
        }
        return q;
    }
    static String tc(long ms,int fps){
        long f=Math.round(ms*fps/1000d);
        return String.format(Locale.US,"%02d:%02d:%02d:%02d",f/fps/3600,f/fps/60%60,f/fps%60,f%fps);
    }
    static String edl(Project p){
        int fps=p.fps==0?30:p.fps;
        StringBuilder s=new StringBuilder("TITLE: "+p.name.replaceAll("[\\r\\n]"," ")+"\nFCM: NON-DROP FRAME\n\n");
        long at=0;int n=1;
        Map<String,Integer> reels=new LinkedHashMap<>();
        for(Clip c:p.cuts){
            if(!normal(c)||c.still()||n>999)throw new IllegalArgumentException("EDL requires up to 999 normal-speed video shots.");
            if(!reels.containsKey(c.uri))reels.put(c.uri,reels.size()+1);
            s.append(String.format(Locale.US,"%03d  AX%06d V     C        %s %s %s %s\n* FROM CLIP NAME: %s\n\n",
                n++,reels.get(c.uri),tc(c.in,fps),tc(c.out,fps),tc(at,fps),tc(at+c.duration(),fps),c.name.replaceAll("[\\r\\n]"," ")));
            at+=c.duration();
        }
        return s.toString();
    }
    static final class Beats {
        long samples,last=-1000;int prev;double power,average;
        final TreeSet<Long> points=new TreeSet<>();
        void feed(short[] data,int len,long origin){
            for(int i=0;i<len;i++){
                double v=data[i];power+=v*v+.6*(v-prev)*(v-prev);prev=data[i];
                if(++samples%320==0){
                    double rms=Math.sqrt(power/320);power=0;
                    long ms=origin+samples/16-20;
                    if(rms>Math.max(500,average*1.85)&&ms-last>=230){points.add(ms);last=ms;}
                    average=.90*average+.10*rms;
                }
            }
        }
    }
    static Project montage(Project p,SortedSet<Long> beats){
        Project q=assembly(p);q.name=p.name+" · Beat edit";q.music=p.music.copy();q.musicStart=p.musicStart;
        q.musicGain=p.musicGain;q.musicFade=p.musicFade;
        long at=0;int i=0;
        for(long point:beats){
            if(point-at<400)continue;
            if(i>=p.cuts.size())break;
            Clip c=p.cuts.get(i++).copy();c.speed=100;c.endRate=0;c.gain=0;
            if(c.still())c.length=Math.max(c.length,c.in+point-at);
            c.out=Math.min(c.length,c.in+point-at);if(c.out<=c.in)continue;
            q.cuts.add(c);at+=c.duration();
        }
        return q;
    }
}
