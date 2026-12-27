package studio.prismcut;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.function.*;
import studio.prismcut.Project.Clip;

/** Independent AAC path for slideshows. Feed exactly the timeline length, then explicitly
 * signal and drain EOS. Uses only internally generated 16-bit PCM snapshots. */
final class PhotoAudio {
    static boolean supports(Project p){
        if(p.hdr||p.studio.liveMix||p.duck!=0||p.cuts.isEmpty()||!Arrays.equals(p.studio.fx[4],new int[5]))return false;
        for(Clip c:p.cuts)if(!c.still())return false;
        if(p.music!=null&&!plain(p.music))return false;
        for(Bed b:p.audio)if(!plain(b.clip))return false;
        return p.music!=null||!p.audio.isEmpty();
    }
    static boolean plain(Clip c){
        return c.aligned!=null&&c.voice==0&&c.stem==0&&c.mapping==0&&c.pan==0&&Arrays.equals(c.strip,new int[5]);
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
        void mix(float[] samples,long frame,int n)throws IOException{
            if(frame>=end||frame+n<=start)return;
            long base=frame*hz/RATE;
            file.seek(44+base*2*ch);
            int size=(int)(((frame+n-1)*hz/RATE-base+2)*2*ch);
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
                int off=(int)(f*hz/RATE-base)*ch*2;
                if(off+2*ch>count)break;
                float scale=fade==0?gain:gain*Math.min(1f,Math.min(f-start,end-f)/(float)fade);
                float t=(f*hz%RATE)/(float)RATE;
                for(int k=0;k<2;k++){
                    int pos=off+(k%ch)*2;
                    float a=b.getShort(pos),z=pos+2*ch+2<=count?b.getShort(pos+2*ch):a;
                    samples[i*2+k]+=(a+(z-a)*t)*scale;
                }
            }
        }
    }
    static Input open(Project p,Clip c,long at,int fade,int gain)throws IOException{
        return new Input(new File(Uri.parse(c.aligned.uri).getPath()),at,Math.min(p.total()-at,c.out-c.in),fade,p.studio.gain(c,gain));
    }
    static void encode(Project p,File dest,BooleanSupplier cancelled,IntConsumer progress)throws Exception{
        List<Input> inputs=new ArrayList<>();
        MediaCodec codec=null;MediaMuxer mux=null;
        try{
            for(Bed b:p.audio)inputs.add(open(p,b.clip,b.at,b.clip.soundFade,b.clip.gain));
            if(p.music!=null)inputs.add(open(p,p.music,p.musicStart,p.musicFade,p.musicGain));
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
                    mux.stop();return;
                }
            }
            throw new InterruptedIOException();
        }finally{
            for(Input input:inputs)try{input.file.close();}catch(IOException ignored){}
            try{if(codec!=null)codec.release();}finally{if(mux!=null)mux.release();}
        }
    }
}
