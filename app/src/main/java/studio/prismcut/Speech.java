package studio.prismcut;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;
import org.vosk.Model;
import org.vosk.Recognizer;

/** Extract only the selected source range. Feed 16 kHz mono PCM to the bundled recognizer. */
final class Speech {
    static File install(Context ctx,boolean french)throws IOException{
        String name="vosk-model-small-"+(french?"fr-0.22":"en-us-0.15");
        File folder=new File(ctx.getFilesDir(),name),ready=new File(folder,".complete");
        if(ready.isFile())return folder;
        byte[] buffer=new byte[65536];
        try(ZipInputStream zip=new ZipInputStream(ctx.getAssets().open(name+".zip"))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;){
                if(e.isDirectory())continue;
                File dest=new File(ctx.getFilesDir(),e.getName());
                if(!dest.getCanonicalPath().startsWith(folder.getCanonicalPath()+"/"))throw new IOException("Unexpected model entry");
                dest.getParentFile().mkdirs();
                try(OutputStream out=new FileOutputStream(dest)){
                    for(int n;(n=zip.read(buffer))>0;)out.write(buffer,0,n);
                }
            }
        }
        if(!new File(folder,"am/final.mdl").isFile())throw new IOException("Missing language model");
        ready.createNewFile();return folder;
    }
    static List<Cue> run(Context ctx,Project.Clip c,boolean french,AtomicBoolean stop)throws Exception{
        try(Model model=new Model(install(ctx,french).getAbsolutePath())){return recognize(ctx,c,model,stop);}
    }
    static class NoAudio extends IOException{NoAudio(){super("This clip has no audio");}}
    static List<Cue> recognize(Context ctx,Project.Clip c,Model model,AtomicBoolean stop)throws Exception{
        List<Cue> list=new ArrayList<>();
        try(Recognizer rec=new Recognizer(model,16000)){
            rec.setWords(true);
            long origin=decode(ctx,c,stop,(mono,count,time)->{
                if(rec.acceptWaveForm(mono,count))Cue.collect(list,rec.getResult(),time);
            });
            if(!stop.get()&&origin>=0)Cue.collect(list,rec.getFinalResult(),origin);
            return list;
        }
    }
    interface Samples{void add(short[] mono,int count,long time)throws Exception;}
    interface PcmSink {void add(ByteBuffer pcm,int rate,int channels,boolean floating,long timeUs)throws Exception;}
    static long decode(Context ctx,Project.Clip c,AtomicBoolean stop,Samples sink)throws Exception{
        return decode(ctx,c,stop,sink,null);
    }
    static long decode(Context ctx,Project.Clip c,AtomicBoolean stop,Samples sink,PcmSink raw)throws Exception{
        MediaExtractor extractor=new MediaExtractor();MediaCodec codec=null;
        try{
            extractor.setDataSource(ctx,Uri.parse(c.uri),null);
            MediaFormat fmt=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat track=extractor.getTrackFormat(i);
                if(track.getString(MediaFormat.KEY_MIME).startsWith("audio/")){fmt=track;extractor.selectTrack(i);break;}
            }
            if(fmt==null)throw new NoAudio();
            extractor.seekTo(c.in*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            if(raw!=null&&"audio/raw".equals(fmt.getString(MediaFormat.KEY_MIME))){
                int encoding=fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)?fmt.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                if(encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT)
                    throw new IOException("Unsupported PCM");
                ByteBuffer buf=ByteBuffer.allocateDirect(1024*1024).order(ByteOrder.LITTLE_ENDIAN);
                while(!stop.get()){
                    long pts=extractor.getSampleTime();
                    if(pts<0||pts>=c.out*1000)break;
                    buf.clear();int size=extractor.readSampleData(buf,0);
                    if(size<0)break;
                    buf.position(0);buf.limit(size);
                    raw.add(buf,fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                        encoding==AudioFormat.ENCODING_PCM_FLOAT,pts);
                    if(!extractor.advance())break;
                }
                return c.in;
            }
            codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt,null,null,0);codec.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean eos=false,floating=false;long origin=-1;
            short[] mono=new short[4000];int count=0,phase=0,frames=0;float sum=0;
            long lastProgress=android.os.SystemClock.elapsedRealtime();
            while(!stop.get()){
                if(android.os.SystemClock.elapsedRealtime()-lastProgress>15000)throw new IOException("Audio decoder stalled");
                if(!eos){
                    int id=codec.dequeueInputBuffer(10000);
                    if(id>=0){
                        long pts=extractor.getSampleTime();
                        int bytes=pts<0||pts>=c.out*1000?-1:extractor.readSampleData(codec.getInputBuffer(id),0);
                        eos=bytes<0;
                        codec.queueInputBuffer(id,0,Math.max(0,bytes),Math.max(0,pts),eos?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                        if(!eos)extractor.advance();
                    }
                }
                int id=codec.dequeueOutputBuffer(info,10000);
                if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat out=codec.getOutputFormat();
                    rate=out.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    int encoding=out.containsKey(MediaFormat.KEY_PCM_ENCODING)?out.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                    floating=encoding==AudioFormat.ENCODING_PCM_FLOAT;
                    if(!floating&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Unsupported PCM format");
                }
                if(id<0)continue;
                lastProgress=android.os.SystemClock.elapsedRealtime();
                if(info.size>0){
                    ByteBuffer pcm=codec.getOutputBuffer(id).order(ByteOrder.nativeOrder());
                    if(raw!=null){
                        raw.add(pcm,rate,channels,floating,info.presentationTimeUs);
                        pcm.position(pcm.limit());
                    }
                    int sample=0;
                    while(pcm.remaining()>=channels*(floating?4:2)){
                        long t=info.presentationTimeUs+sample++*1000000L/rate;
                        float x=0;
                        for(int k=0;k<channels;k++)x+=floating?pcm.getFloat()*32767:pcm.getShort();
                        if(t<c.in*1000||t>=c.out*1000)continue;
                        if(origin<0)origin=t/1000;
                        sum+=x/channels;frames++;phase+=16000;
                        if(phase<rate)continue;
                        short v=(short)Math.max(-32768,Math.min(32767,sum/frames));sum=0;frames=0;
                        while(phase>=rate){
                            phase-=rate;mono[count++]=v;
                            if(count==mono.length){
                                sink.add(mono,count,origin);
                                count=0;
                            }
                        }
                    }
                }
                codec.releaseOutputBuffer(id,false);
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
            }
            if(count>0&&!stop.get())sink.add(mono,count,origin);
            return origin;
        }finally{if(codec!=null)codec.release();extractor.release();}
    }
}
