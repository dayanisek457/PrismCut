package studio.prismcut;
import java.util.Random;

/** Texture synthesis for stills. Match known neighbors against unmasked source patches. */
final class PatchFill {
    static void apply(int[] pixels,int w,int h,int left,int top,int right,int bottom){
        if(left<3||top<3||right>w-3||bottom>h-3||right<=left||bottom<=top)
            throw new IllegalArgumentException("Leave a margin around the selection");
        Random rng=new Random(31);
        int[] original=pixels.clone();
        boolean[] hole=new boolean[pixels.length];
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++)hole[y*w+x]=true;
        int[] offsets=new int[24];
        int n=0;
        for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++)if(i!=0||j!=0)offsets[n++]=j*w+i;
        int a=left,b=top,c=right,d=bottom;
        while(a<c&&b<d){
            for(int edge=0;edge<4;edge++){
                int length=edge%2==0?c-a:d-b;
                for(int t=0;t<length;t++){
                    int x=edge==0?a+t:edge==1?c-1:edge==2?c-1-t:a;
                    int y=edge==0?b:edge==1?b+t:edge==2?d-1:d-1-t;
                    int index=y*w+x;if(!hole[index])continue;
                    int best=Integer.MAX_VALUE,color=pixels[y*w+left-1];
                    for(int k=0;k<48;k++){
                        int u=Math.max(2,Math.min(w-3,x+rng.nextInt(49)-24));
                        int v=Math.max(2,Math.min(h-3,y+rng.nextInt(49)-24));
                        if(k%4==0)u=left-3;if(k%4==1)u=right+2;
                        if(k%4==2)v=top-3;if(k%4==3)v=bottom+2;
                        u=Math.max(2,Math.min(w-3,u));v=Math.max(2,Math.min(h-3,v));
                        int pos=v*w+u,cost=0;
                        if(hole[pos])continue;
                        for(int q:offsets)if(!hole[index+q]){
                            int p=pixels[index+q],r=original[pos+q];
                            cost+=Math.abs((p&255)-(r&255))+Math.abs((p>>8&255)-(r>>8&255))+Math.abs((p>>16&255)-(r>>16&255));
                            if(cost>=best)break;
                        }
                        if(cost<best){best=cost;color=original[pos];}
                    }
                    pixels[index]=color;hole[index]=false;
                }
            }
            a++;b++;c--;d--;
        }
    }
}
