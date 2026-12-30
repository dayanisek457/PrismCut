package studio.prismcut;

import java.nio.FloatBuffer;
import java.util.Arrays;

/** Connected components in DeepLab's top-down 257 x 257 score map. Reuses frame scratch space. */
final class SubjectMap {
    static final int N=257, PIX=N*N;
    final int[] labels=new int[PIX],queue=new int[PIX],components=new int[PIX];
    final byte[] coverage=new byte[PIX];
    record Region(int label,float x,float y,float area,int component){}
    void read(FloatBuffer scores,int wanted,int threshold){
        scores.rewind();
        for(int i=0;i<PIX;i++){
            int id=0;float best=-Float.MAX_VALUE,subject=0;
            for(int j=0;j<21;j++){
                float value=scores.get();
                if(j==wanted)subject=value;
                else if(value>best){best=value;id=j;}
            }
            if(wanted<0)labels[i]=id;
            else{
                float d=subject-best-(threshold-50)*.1f;
                labels[i]=d>=0?wanted:0;
                coverage[i]=(byte)Math.max(0,Math.min(255,Math.round(128+d*64)));
            }
        }
    }
    int visit(int i,int label,int size,int component){
        if(labels[i]==label&&components[i]==0){components[i]=component;queue[size++]=i;}
        return size;
    }
    Region select(int wanted,Region prior,int tap){
        Arrays.fill(components,0);
        Region chosen=null;
        float best=0;
        int component=0;
        for(int i=0;i<PIX;i++){
            int id=labels[i];
            if(id==0||wanted>0&&id!=wanted||components[i]!=0)continue;
            int count=visit(i,id,0,++component),sx=0,sy=0;
            for(int h=0;h<count;h++){
                int pos=queue[h],x=pos%N,y=pos/N;
                sx+=x;sy+=y;
                if(x>0)count=visit(pos-1,id,count,component);
                if(x+1<N)count=visit(pos+1,id,count,component);
                if(y>0)count=visit(pos-N,id,count,component);
                if(y+1<N)count=visit(pos+N,id,count,component);
            }
            if(count<(tap>=0||prior!=null?16:PIX/500))continue;
            float x=(sx/(float)count+.5f)/N,y=(sy/(float)count+.5f)/N,area=count/(float)PIX;
            if(tap>=0){
                if(components[tap]==component)return new Region(id,x,y,area,component);
                continue;
            }
            float dx=x-(prior==null?.5f:prior.x),dy=y-(prior==null?.5f:prior.y);
            float score=prior==null?area/(1+3*(dx*dx+dy*dy)):
                (.3f+.7f*Math.min(area,prior.area)/Math.max(area,prior.area))/(1+32*(dx*dx+dy*dy));
            if(score>best){best=score;chosen=new Region(id,x,y,area,component);}
        }
        return chosen;
    }
    // Preserve soft boundaries, but suppress disconnected objects in the same class.
    void isolate(Region r){
        if(r==null){Arrays.fill(coverage,(byte)0);return;}
        for(int i=0;i<PIX;i++){
            if(components[i]==r.component||coverage[i]==0)continue;
            if(components[i]!=0||!(i%N>0&&components[i-1]==r.component||
                i%N<N-1&&components[i+1]==r.component||i>=N&&components[i-N]==r.component||
                i<PIX-N&&components[i+N]==r.component))coverage[i]=0;
        }
    }
}
