package studio.prismcut;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import org.tensorflow.lite.Interpreter;

/** 50px tiles with 5px padding on each edge. Retain the central 160px of each output. */
final class Enlarge {
    static int channel(float x){return Math.max(0,Math.min(255,Math.round(x)));}
    static Bitmap run(Context ctx,Bitmap source,AtomicBoolean stop,IntConsumer progress)throws IOException{
        int w=source.getWidth(),h=source.getHeight();
        if((long)w*h>1100000)throw new IOException("Use a smaller preview for this frame.");
        ByteBuffer model;
        try(InputStream s=ctx.getAssets().open("ESRGAN.tflite")){
            model=Cutout.direct(s.available());byte[] bytes=new byte[32768];
            for(int n;(n=s.read(bytes))>0;)model.put(bytes,0,n);
            model.rewind();
        }
        try(Interpreter net=new Interpreter(model,new Interpreter.Options().setNumThreads(3))){
            Bitmap out=Bitmap.createBitmap(w*4,h*4,Bitmap.Config.ARGB_8888);
            int[] rgb=new int[w*h],tile=new int[160*160];source.getPixels(rgb,0,w,0,0,w,h);
            ByteBuffer input=Cutout.direct(50*50*12),output=Cutout.direct(200*200*12);
            int total=((w+39)/40)*((h+39)/40),done=0;
            for(int y=0;y<h;y+=40)for(int x=0;x<w;x+=40){
                if(stop.get()){out.recycle();return null;}
                input.clear();
                for(int j=-5;j<45;j++)for(int i=-5;i<45;i++){
                    int p=rgb[Math.max(0,Math.min(h-1,y+j))*w+Math.max(0,Math.min(w-1,x+i))];
                    input.putFloat((p>>16)&255).putFloat((p>>8)&255).putFloat(p&255);
                }
                input.rewind();output.clear();net.run(input,output);output.rewind();
                FloatBuffer f=output.asFloatBuffer();
                for(int j=0;j<160;j++){
                    f.position(((j+20)*200+20)*3);
                    for(int i=0;i<160;i++)tile[j*160+i]=0xff000000|(channel(f.get())<<16)|(channel(f.get())<<8)|channel(f.get());
                }
                out.setPixels(tile,0,160,x*4,y*4,Math.min(160,(w-x)*4),Math.min(160,(h-y)*4));
                progress.accept(++done*100/total);
            }
            return out;
        }
    }
}
