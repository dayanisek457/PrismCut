package studio.prismcut;
import java.util.Arrays;

/** Sparse block flow. Reject ambiguous blocks and use the median translation for shake. */
final class Motion {
    static final int N=128;
    float x,y;
    int[] match(int[] a,int[] b,int cx,int cy){
        int best=Integer.MAX_VALUE,dx=0,dy=0,min=255,max=0;
        for(int j=-6;j<=6;j+=2)for(int i=-6;i<=6;i+=2){
            int v=a[(cy+j)*N+cx+i];min=Math.min(min,v);max=Math.max(max,v);
        }
        if(max-min<15)return null;
        for(int v=-7;v<=7;v++)for(int u=-7;u<=7;u++){
            int error=(u*u+v*v)/2;
            for(int j=-6;j<=6&&error<best;j+=2){
                int pos=(cy+j)*N+cx,other=pos+v*N+u;
                for(int i=-6;i<=6;i+=2)error+=Math.abs(a[pos+i]-b[other+i]);
            }
            if(error<best){best=error;dx=u;dy=v;}
        }
        return best>49*28?null:new int[]{dx,dy};
    }
    void update(int[] a,int[] b,int mode){
        if(mode==2){
            int[] d=match(a,b,64+Math.round(x),64+Math.round(y));
            if(d!=null){x=clamp(x+d[0],22);y=clamp(y+d[1],22);}
            return;
        }
        int[] xs=new int[9],ys=new int[9];int count=0;
        for(int j=24;j<=104;j+=40)for(int i=24;i<=104;i+=40){
            int[] d=match(a,b,i,j);
            if(d!=null){xs[count]=d[0];ys[count++]=d[1];}
        }
        if(count<3){x=y=0;return;}
        Arrays.sort(xs,0,count);Arrays.sort(ys,0,count);
        x=clamp((x+xs[count/2])*.85f,9);y=clamp((y+ys[count/2])*.85f,9);
    }
    static float clamp(float v,float max){return Math.max(-max,Math.min(max,v));}
}
