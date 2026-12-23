package studio.prismcut;
import ai.onnxruntime.*;
import android.content.Context;
import android.net.Uri;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import java.nio.*;
import java.io.*;

/** Four-second windows, one-second permutation alignment and linear crossfade. */
final class Speakers {
    static final int N=32000,OVER=8000,HOP=N-OVER;
    final float[] input=new float[N];
    final float[][] tail=new float[2][OVER];
    final OrtSession net;
    final RandomAccessFile[] files;
    final ByteBuffer pcm=ByteBuffer.allocate(N*4).order(ByteOrder.LITTLE_ENDIAN);
    int size;
    long written;
    boolean previous;
    Speakers(OrtSession net,RandomAccessFile a,RandomAccessFile b){
        this.net=net;files=new RandomAccessFile[]{a,b};
    }
    static double similarity(float[] x,float[] y,int count){
        double xx=0,yy=0,xy=0;
        for(int i=0;i<count;i++){xx+=x[i]*x[i];yy+=y[i]*y[i];xy+=x[i]*y[i];}
        return xy/Math.sqrt(1e-14+xx*yy);
    }
    // Scale-invariant training leaves both polarity and amplitude unconstrained.
    // Fit the mixture as a linear combination of the estimated stems.
    static void align(float[] mix,float[][] y,int count){
        double aa=0,ab=0,bb=0,ax=0,bx=0;
        for(int i=0;i<count;i++){
            double a=y[0][i],b=y[1][i];
            aa+=a*a;ab+=a*b;bb+=b*b;ax+=a*mix[i];bx+=b*mix[i];
        }
        double ridge=(aa+bb)*.0001+1e-12;
        aa+=ridge;bb+=ridge;
        double det=aa*bb-ab*ab;
        double ga=(bb*ax-ab*bx)/det,gb=(aa*bx-ab*ax)/det;
        for(int i=0;i<count;i++){y[0][i]*=ga;y[1][i]*=gb;}
    }
    static boolean swap(float[][] tail,float[][] current){
        return similarity(tail[0],current[1],OVER)+similarity(tail[1],current[0],OVER)>
               similarity(tail[0],current[0],OVER)+similarity(tail[1],current[1],OVER);
    }
    void render(boolean end)throws Exception{
        if(size==0)return;
        float[][] y=new float[2][N];
        if(!end||size>OVER||!previous){
            Arrays.fill(input,size,N,0);
            try(OnnxTensor x=OnnxTensor.createTensor(LocalNet.env,FloatBuffer.wrap(input),new long[]{1,1,N});
                OrtSession.Result result=net.run(Collections.singletonMap("pcm",x))){
                FloatBuffer f=((OnnxTensor)result.get(0)).getFloatBuffer();f.get(y[0]);f.get(y[1]);
            }
            align(input,y,size);
            if(previous&&swap(tail,y)){float[] tmp=y[0];y[0]=y[1];y[1]=tmp;}
        }
        int count=end?size:HOP;
        for(int k=0;k<2;k++){
            if(previous)for(int i=0;i<OVER;i++){
                float a=size==OVER?0:i/(float)OVER;
                y[k][i]=tail[k][i]*(1-a)+y[k][i]*a;
            }
            pcm.clear();
            for(int i=0;i<count;i++){
                float v=y[k][i],next=y[k][Math.min(size-1,i+1)];
                pcm.putShort(quantize(v)).putShort(quantize((v+next)*.5f));
            }
            files[k].write(pcm.array(),0,pcm.position());
            System.arraycopy(y[k],HOP,tail[k],0,OVER);
        }
        previous=true;written+=count;
        System.arraycopy(input,HOP,input,0,OVER);size=OVER;
    }
    static short quantize(float x){return (short)Math.round(Math.max(-1,Math.min(1,x))*32767);}
    static byte[] header(int data){
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46464952).putInt(data+36)
            .putInt(0x45564157).putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1)
            .putInt(16000).putInt(32000).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(data).array();
    }
    static Project.Clip[] run(Context ctx,Project.Clip c,AtomicBoolean stop,IntConsumer progress)throws Exception{
        File a=File.createTempFile("voiceA",".wav",ctx.getFilesDir()),b=File.createTempFile("voiceB",".wav",ctx.getFilesDir());
        boolean keep=false;
        try(OrtSession net=LocalNet.open(ctx,"speakers.onnx");
            RandomAccessFile left=new RandomAccessFile(a,"rw");RandomAccessFile right=new RandomAccessFile(b,"rw")){
            left.seek(44);right.seek(44);
            Speakers pair=new Speakers(net,left,right);
            long start=Speech.decode(ctx,c,stop,(mono,n,t)->{
                for(int i=0;i<n-1;i+=2){
                    pair.input[pair.size++]=(mono[i]+mono[i+1])/65536f;
                    if(pair.size==N){
                        pair.render(false);progress.accept((int)Math.min(99,pair.written*100/(8*(c.out-c.in))));
                    }
                }
            });
            if(stop.get())return null;
            if(start<0||pair.written+pair.size<800)throw new IOException("No usable speech audio");
            pair.render(true);
            Project.Clip[] clips={new Project.Clip(),new Project.Clip()};
            for(int j=0;j<2;j++){
                RandomAccessFile f=pair.files[j];f.seek(0);f.write(header(Math.toIntExact(pair.written*4)));
                Project.Clip item=clips[j];item.uri=Uri.fromFile(j==0?a:b).toString();item.name="Speaker "+(j+1)+" · "+c.name;
                item.mime="audio/wav";item.length=item.out=pair.written/8;
                item.in=0;
            }
            keep=true;return clips;
        }finally{if(!keep){a.delete();b.delete();}}
    }
}
