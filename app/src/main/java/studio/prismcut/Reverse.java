package studio.prismcut;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;

/** Bake a silent reverse proxy one decoded frame at a time. */
final class Reverse {
    MediaCodec codec;
    MediaMuxer mux;
    int track=-1;
    final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
    static byte limit(int n){return (byte)Math.max(0,Math.min(255,n));}
    static void frame(int[] rgb,int w,int h,Image image){
        Image.Plane[] planes=image.getPlanes();
        for(int k=0;k<3;k++){
            ByteBuffer b=planes[k].getBuffer();int offset=b.position(),stride=planes[k].getRowStride(),step=planes[k].getPixelStride();
            int skip=k==0?1:2;
            for(int y=0;y<h;y+=skip){
                int pos=offset+y/skip*stride;
                for(int x=0;x<w;x+=skip){
                    int p=rgb[y*w+x],r=p>>16&255,g=p>>8&255,blue=p&255;
                    int v=k==0?16+((66*r+129*g+25*blue+128)>>8):k==1?128+((-38*r-74*g+112*blue+128)>>8):128+((112*r-94*g-18*blue+128)>>8);
                    b.put(pos,limit(v));pos+=step;
                }
            }
        }
    }
    boolean drain()throws Exception{
        int id=codec.dequeueOutputBuffer(info,10000);
        if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(codec.getOutputFormat());mux.start();}
        if(id<0)return false;
        if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0)mux.writeSampleData(track,codec.getOutputBuffer(id),info);
        codec.releaseOutputBuffer(id,false);return (info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
    }
    Project.Clip bake(Context ctx,Project.Clip c,AtomicBoolean stop,IntConsumer progress)throws Exception{
        MediaMetadataRetriever m=new MediaMetadataRetriever();File f=File.createTempFile("reverse",".mp4",ctx.getFilesDir());boolean ok=false;
        try{
            m.setDataSource(ctx,Uri.parse(c.uri));
            Bitmap first=m.getScaledFrameAtTime((c.out-1)*1000,MediaMetadataRetriever.OPTION_CLOSEST,1280,1280);
            if(first==null)throw new IOException("Unable to decode video");
            int[] size=Limits.fit(first.getWidth(),first.getHeight(),1280,921600);
            first.recycle();int w=size[0]&~1,h=size[1]&~1;
            MediaFormat fmt=MediaFormat.createVideoFormat("video/avc",w,h);
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            fmt.setInteger(MediaFormat.KEY_BIT_RATE,6000000);fmt.setInteger(MediaFormat.KEY_FRAME_RATE,30);fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            codec=MediaCodec.createEncoderByType("video/avc");codec.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();
            mux=new MediaMuxer(f.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int[] rgb=new int[w*h];int count=(int)Math.max(1,Math.round((c.out-c.in)*.03));
            for(int i=0;i<=count;i++){
                if(stop.get())return null;
                long deadline=android.os.SystemClock.elapsedRealtime()+10000;
                int id;
                while((id=codec.dequeueInputBuffer(10000))<0){
                    drain();if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Encoder stalled");
                }
                if(i==count){codec.queueInputBuffer(id,0,0,i*1000000L/30,MediaCodec.BUFFER_FLAG_END_OF_STREAM);break;}
                long at=Math.max(c.in,c.out-1-i*1000L/30);
                Bitmap b=m.getScaledFrameAtTime(at*1000,MediaMetadataRetriever.OPTION_CLOSEST,w,h);
                if(b==null)throw new IOException("Missing frame");
                Bitmap copy=Bitmap.createScaledBitmap(b,w,h,true);copy.getPixels(rgb,0,w,0,0,w,h);copy.recycle();if(copy!=b)b.recycle();
                Image image=codec.getInputImage(id);if(image==null)throw new IOException("Encoder requires a different pixel format");
                frame(rgb,w,h,image);
                codec.queueInputBuffer(id,0,w*h*3/2,i*1000000L/30,0);
                if(i%5==0)progress.accept(i*100/count);
            }
            long deadline=android.os.SystemClock.elapsedRealtime()+10000;
            while(!drain()){if(stop.get())return null;if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("Encoder did not finish");}
            mux.stop();mux.release();mux=null;
            m.setDataSource(f.getPath());
            long length=Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if(length<1)throw new IOException("Empty output");
            Project.Clip out=c.copy();out.uri=Uri.fromFile(f).toString();out.mime="video/mp4";out.name="Reverse · "+c.name;
            out.in=0;out.out=out.length=length;out.cues.clear();out.keys.points.clear();out.gain=0;out.speed=100;out.endRate=0;
            ok=true;return out;
        }finally{
            try{m.release();}catch(Exception ignored){}
            if(codec!=null)try{codec.release();}catch(Exception ignored){}
            if(mux!=null)try{mux.release();}catch(Exception ignored){}
            if(!ok)f.delete();
        }
    }
}
