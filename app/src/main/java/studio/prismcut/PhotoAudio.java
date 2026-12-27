package studio.prismcut;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.function.*;
import studio.prismcut.Project.Clip;

/** Independent AAC path for timeline mixes. Feed exactly the timeline length, then explicitly
 * signal and drain EOS. Uses only internally generated 16-bit PCM snapshots. */
final class PhotoAudio {
    // Decide before decoding. A missing preview cache must never change the export route.
    static boolean supports(Project p){
        if(p.hdr||p.cuts.isEmpty()||p.studio.liveMix&&Submix.supported(p))return false;
        boolean video=false;
        for(Clip c:p.cuts)if(!c.still()){
            if(!EditOps.normal(c)&&p.studio.gain(c,c.gain)!=0)return false;
            video=true;
        }
        return p.music!=null||!p.audio.isEmpty()||video&&p.cuts.size()>1;
    }

    // Only keep the source interval on disk. Timeline silence is generated in mix().
    static void add(Editor e,List<Input> inputs,Project p,Clip c,long at,int fade,int gain,
                    boolean video,BooleanSupplier cancelled)throws Exception{
        if(cancelled.getAsBoolean())throw new InterruptedIOException();
        long len=Math.min(p.total()-at,c.out-c.in);
        if(at>=p.total()||len<=0||p.studio.gain(c,gain)==0)return;
        File tmp=File.createTempFile("mix-source-",".wav",e.getCacheDir());
        boolean kept=false;
        try{
            Clip range=c.copy();range.out=c.in+len;
            try(RandomAccessFile out=new RandomAccessFile(tmp,"rw")){
                AudioLane.Writer writer=new AudioLane.Writer(out,0,len,c.in,len);
                if(!AudioLane.readPiper(e,range,writer)){
                    java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
                    Speech.decode(e,range,stop,null,(buf,hz,ch,fp,t)->{
                        if(cancelled.getAsBoolean())stop.set(true);
                        else writer.add(buf,hz,ch,fp,t);
                    });
                    if(stop.get())throw new InterruptedIOException();
                }
                if(!writer.written)throw new IOException("No samples inside the trim range");
                if(c.stem!=0)isolate(e,c.stem,out,writer,cancelled);
            }
            Input input=new Input(tmp,at,len,fade,p.studio.gain(c,gain));
            inputs.add(input);input.temp=tmp;kept=true;
            input.configure(c,c==p.music&&p.duck>0?new Duck(p):null);
        }catch(Speech.NoAudio silent){
            if(!video)throw new IOException(c.name+" has no audio track",silent);
        }catch(Exception ex){
            throw new IOException("Cannot decode "+c.name+" at "+at+" ms · "+ex.getMessage(),ex);
        }finally{if(!kept)tmp.delete();}
    }

    static void isolate(Editor e,int mode,RandomAccessFile file,AudioLane.Writer w,
                        BooleanSupplier cancelled)throws Exception{
        SpeechNet net=new SpeechNet(e,mode);
        try{
            net.configure(new androidx.media3.common.audio.AudioProcessor.AudioFormat(
                w.rate,w.channels,androidx.media3.common.C.ENCODING_PCM_16BIT));
            net.flush();
            ByteBuffer block=ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN);
            long read=44,written=44,size=file.length();
            do{
                if(cancelled.getAsBoolean())throw new InterruptedIOException();
                int n=(int)Math.min(block.capacity(),size-read);
                if(n>0){
                    file.seek(read);file.readFully(block.array(),0,n);read+=n;
                    block.clear();block.limit(n);net.queueInput(block);
                }else net.queueEndOfStream();
                ByteBuffer result=net.getOutput();
                if(written+result.remaining()>read)throw new IOException("Unexpected stem duration");
                file.seek(written);
                while(result.hasRemaining())written+=file.getChannel().write(result);
                if(n==0)break;
            }while(true);
            if(written!=size)throw new IOException("Incomplete stem");
        }finally{net.reset();}
    }
    static final int RATE=48000;
    static final class Input {
        final RandomAccessFile file;
        final int hz,ch;
        final long start,end,fade;
        final float gain;
        final byte[] bytes=new byte[4104];
        Input(File wav,long at,long len,int ramp,int level)throws IOException{
            file=new RandomAccessFile(wav,"r");
            try{
                file.seek(22);ch=Short.reverseBytes(file.readShort());hz=Integer.reverseBytes(file.readInt());
                if(ch<1||ch>2||hz<8000||hz>RATE)throw new IOException("Unexpected PCM layout");
            }catch(IOException err){file.close();throw err;}
            start=at*48;end=start+len*48;fade=Math.min(ramp*48L,len*24);gain=level*.01f;
        }
        File temp;
        Focus focus;
        ChannelStrip strip;
        Duck duck;
        int mapping,pan;
        final float[] pair=new float[2];
        void configure(Clip c,Duck d){
            duck=d;mapping=c.mapping;pan=c.pan;
            if(c.voice>0)focus=new Focus(RATE,c.voice);
            if(!Arrays.equals(c.strip,new int[5]))strip=new ChannelStrip(RATE,2,c.strip);
        }
        void mix(float[] samples,long frame,int n)throws IOException{
            if(frame>=end||frame+n<=start)return;
            long origin=temp==null?0:start;
            long base=(Math.max(frame,start)-origin)*hz/RATE;
            file.seek(44+base*2*ch);
            int size=(int)(((frame+n-1-origin)*hz/RATE-base+2)*2*ch);
            int count=0;
            while(count<size){
                int got=file.read(bytes,count,size-count);
                if(got<0)break;
                count+=got;
            }
            ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<n;i++){
                long f=frame+i;
                if(f<start||f>=end)continue;
                int off=(int)((f-origin)*hz/RATE-base)*ch*2;
                if(off+2*ch>count)break;
                float scale=fade==0?gain:gain*Math.min(1f,Math.min(f-start,end-f)/(float)fade);
                float t=((f-origin)*hz%RATE)/(float)RATE;
                for(int k=0;k<2;k++){
                    int pos=off+(k%ch)*2;
                    float a=b.getShort(pos),z=pos+2*ch+2<=count?b.getShort(pos+2*ch):a;
                    pair[k]=(a+(z-a)*t)/32768f;
                }
                if(focus!=null)focus.process(pair);
                if(strip!=null)strip.process(pair);
                if(duck!=null)scale*=duck.gain((f-start)/48);
                samples[2*i]+=32768*scale*MatrixAudio.map(mapping,pair[0],pair[1],false)*Math.min(1,1-pan*.01f);
                samples[2*i+1]+=32768*scale*MatrixAudio.map(mapping,pair[0],pair[1],true)*Math.min(1,1+pan*.01f);
            }
        }
    }
    static boolean encode(Editor e,Project p,File dest,BooleanSupplier cancelled,IntConsumer progress)throws Exception{
        List<Input> inputs=new ArrayList<>();
        MediaCodec codec=null;MediaMuxer mux=null;
        try{
            long position=0;
            for(Clip c:p.cuts){
                if(!c.still())add(e,inputs,p,c,position,c.soundFade,c.gain,true,cancelled);
                position+=c.duration();
            }
            for(Bed b:p.audio)add(e,inputs,p,b.clip,b.at,b.clip.soundFade,b.clip.gain,false,cancelled);
            if(p.music!=null)add(e,inputs,p,p.music,p.musicStart,p.musicFade,p.musicGain,false,cancelled);
            if(inputs.isEmpty())return false;
            ChannelStrip master=Arrays.equals(p.studio.fx[4],new int[5])?null:new ChannelStrip(RATE,2,p.studio.fx[4]);
            float[] pair=new float[2];
            MediaFormat format=MediaFormat.createAudioFormat("audio/mp4a-latm",RATE,2);
            format.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            format.setInteger(MediaFormat.KEY_BIT_RATE,192000);
            codec=MediaCodec.createEncoderByType("audio/mp4a-latm");
            codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();
            mux=new MediaMuxer(dest.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            long frames=p.total()*48,at=0,last=System.nanoTime();
            float[] block=new float[2048];
            int track=-1,shown=-1;
            boolean eos=false,written=false;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            while(!cancelled.getAsBoolean()){
                if(System.nanoTime()-last>10000000000L)throw new IOException("AAC encoder did not drain");
                int id=eos?-1:codec.dequeueInputBuffer(3000);
                if(id>=0){
                    ByteBuffer pcm=codec.getInputBuffer(id).order(ByteOrder.LITTLE_ENDIAN);pcm.clear();
                    int n=(int)Math.min(frames-at,Math.min(1024,pcm.remaining()/4));
                    if(n==0&&at<frames)throw new IOException("No AAC input space");
                    Arrays.fill(block,0);
                    for(Input in:inputs)in.mix(block,at,n);
                    if(master!=null)for(int i=0;i<2*n;i+=2){
                        pair[0]=block[i]/32768f;pair[1]=block[i+1]/32768f;master.process(pair);
                        block[i]=pair[0]*32768;block[i+1]=pair[1]*32768;
                    }
                    for(int i=0;i<2*n;i++)pcm.putShort((short)Math.round(Math.max(-32768,Math.min(32767,block[i]))));
                    eos=n==0;
                    codec.queueInputBuffer(id,0,n*4,at*1000000L/RATE,eos?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                    at+=n;last=System.nanoTime();
                    int percent=(int)(at*99/frames);
                    if(percent!=shown)progress.accept(shown=percent);
                }
                id=codec.dequeueOutputBuffer(info,eos?10000:0);
                if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(codec.getOutputFormat());mux.start();}
                if(id<0)continue;
                last=System.nanoTime();
                if(info.size>0&&info.presentationTimeUs>=0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                    mux.writeSampleData(track,codec.getOutputBuffer(id),info);written=true;
                }
                codec.releaseOutputBuffer(id,false);
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0){
                    if(!written)throw new IOException("Empty AAC output");
                    mux.stop();return true;
                }
            }
            throw new InterruptedIOException();
        }finally{
            for(Input input:inputs)try{input.file.close();}catch(IOException ignored){}finally{if(input.temp!=null)input.temp.delete();}
            try{if(codec!=null)codec.release();}finally{if(mux!=null)mux.release();}
        }
    }
}
