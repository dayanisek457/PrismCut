package studio.prismcut;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.util.*;
import java.io.IOException;

/** Forward and reverse patch matches on the seeded shape. Median rejects background motion. */
final class Follow {
    static int[] frame(MediaMetadataRetriever m,long ms)throws Exception{
        Bitmap raw=m.getScaledFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST,320,320);
        if(raw==null)throw new IOException("Unable to read tracking frame");
        Bitmap b=Bitmap.createScaledBitmap(raw,128,128,true);
        int[] a=new int[16384];b.getPixels(a,0,128,0,0,128,128);
        if(raw!=b)raw.recycle();b.recycle();
        for(int i=0;i<a.length;i++){int c=a[i];a[i]=((c>>16&255)+2*(c>>8&255)+(c&255))/4;}
        return a;
    }
    static int[] advance(int[] old,int[] next,int[] points){
        Motion flow=new Motion();int[] xs=new int[17],ys=new int[17];int n=0,cx=0,cy=0;
        for(int i=0;i<16;i+=2){cx+=points[i];cy+=points[i+1];}
        cx/=8;cy/=8;
        for(int i=0;i<=16;i++){
            int x=i==16?cx:points[(i%8)*2],y=i==16?cy:points[(i%8)*2+1];
            if(i>=8){x=(x+cx)/2;y=(y+cy)/2;}
            x=x*127/1000;y=y*127/1000;
            if(x<13||y<13||x>114||y>114)continue;
            int[] d=flow.match(old,next,x,y);if(d==null)continue;
            x+=d[0];y+=d[1];if(x<13||y<13||x>114||y>114)continue;
            int[] back=flow.match(next,old,x,y);
            if(back!=null&&Math.abs(back[0]+d[0])+Math.abs(back[1]+d[1])<=1){xs[n]=d[0];ys[n++]=d[1];}
        }
        if(n<3)return null;
        Arrays.sort(xs,0,n);Arrays.sort(ys,0,n);
        int dx=Math.round(xs[n/2]*1000f/127),dy=Math.round(ys[n/2]*1000f/127);
        int[] out=points.clone();
        for(int i=0;i<16;i++){out[i]+=i%2==0?dx:dy;if(out[i]<0||out[i]>1000)return null;}
        return out;
    }
    static int[] deform(int[] old,int[] next,int[] points){
        int[] global=advance(old,next,points);
        if(global==null)return null;
        int[] out=global.clone();Motion flow=new Motion();
        for(int i=0;i<16;i+=2){
            int x=points[i]*127/1000,y=points[i+1]*127/1000;
            if(x<13||y<13||x>114||y>114)continue;
            int[] d=flow.match(old,next,x,y);if(d==null)continue;
            x+=d[0];y+=d[1];if(x<13||y<13||x>114||y>114)continue;
            int[] back=flow.match(next,old,x,y);
            if(back==null||Math.abs(back[0]+d[0])+Math.abs(back[1]+d[1])>1)continue;
            for(int j=0;j<2;j++){
                int k=i+j,local=points[k]+Math.round(d[j]*1000f/127);
                if(Math.abs(local-global[k])<=42)out[k]=Math.round(.8f*local+.2f*global[k]);
            }
        }
        // Reject abrupt edge collapses and flips that create unstable masks.
        for(int i=0;i<16;i+=2){
            int j=(i+2)%16;
            double prior=Math.hypot(points[i]-points[j],points[i+1]-points[j+1]);
            double length=Math.hypot(out[i]-out[j],out[i+1]-out[j+1]);
            if(length<prior*.55||length>prior*1.6)return global;
        }
        if(area(out)*area(points)<=0)return global;
        return out;
    }
    static double area(int[] p){
        double a=0;
        for(int i=0;i<16;i+=2)a+=p[i]*p[(i+3)%16]-p[i+1]*p[(i+2)%16];
        return a;
    }
    static void scan(Editor e,Layer l,int direction){
        long start=e.p.cursor-l.at;
        if(start<0||start>=l.clip.duration()||l.clip.still()){e.toast("Seek inside a video overlay");return;}
        Roto r=l.activeMask();Long boundary=direction>0?r.keys.higherKey(start):r.keys.lowerKey(start);
        long limit=boundary==null?60000:Math.abs(boundary-start)-1;
        long len=Math.min(Math.min(limit,60000),direction>0?l.clip.duration()-start-1:start);
        if(len<100){e.toast("Less than 100 ms before the next key or edge");return;}
        int[] seed=r.at(start);
        e.pro.run("Tracking mask",(stop,progress)->{
            TreeMap<Long,int[]> keys=new TreeMap<>();keys.put(start,seed);
            MediaMetadataRetriever m=new MediaMetadataRetriever();
            try{
                m.setDataSource(e,Uri.parse(l.clip.uri));int[] old=frame(m,l.clip.in+start),shape=seed;
                for(long i=100;i<=len&&!stop.get();i+=100){
                    long t=start+i*direction;int[] next=frame(m,l.clip.in+t);
                    shape=r.deform?deform(old,next,shape):advance(old,next,shape);if(shape==null)break;
                    keys.put(t,shape);old=next;progress.accept((int)(i*100/len));
                }
            }finally{m.release();}
            return ()->{
                if(keys.size()<2){e.toast("Tracking lost. Try a textured area.");return;}
                e.change(()->{r.keys.putAll(keys);r.disabled=false;});
                e.toast("Tracked "+(keys.size()-1)+" steps to "+Timeline.time(direction>0?keys.lastKey():keys.firstKey()));
            };
        });
    }
}
