package studio.prismcut;

import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import studio.prismcut.Project.Clip;

/** Give the mixer one continuous source per offset sound, without a gap-to-codec
 * handoff at the edit point. The silence on both sides is sparse on disk. */
final class AudioLane {
    private final Map<String,File> cache=new HashMap<>();
    static boolean photoMix(Project p){
        return (!p.audio.isEmpty()||p.music!=null)&&p.cuts.stream().allMatch(Clip::still);
    }
    static boolean needed(Project p){
        if(p.music!=null&&needs(p.music,p.musicStart,p.total()))return true;
        for(Bed b:p.audio)if(needs(b.clip,b.at,p.total()))return true;
        return false;
    }
    static boolean needs(Clip c,long start,long total){
        return start>=0&&start<total&&(start>0||c.out-c.in<total);
    }
    // Access only on Editor.io. Use stable files across grade changes and seeks.
    void prepare(Editor e,Project p,long ticket){
        Set<String> used=new HashSet<>();
        long total=p.total();
        if(p.music!=null)align(e,p.music,p.musicStart,total,used,ticket);
        for(Bed b:p.audio)align(e,b.clip,b.at,total,used,ticket);
        if(ticket==e.generation)cache.entrySet().removeIf(x->{
            if(used.contains(x.getKey()))return false;
            x.getValue().delete();return true;
        });
    }
    void clear(){for(File f:cache.values())f.delete();cache.clear();}
    void align(Editor e,Clip c,long start,long total,Set<String> used,long ticket){
        if(start<0||start>=total||ticket!=e.generation)return;
        long len=Math.min(c.out-c.in,total-start);
        String key=start+"/"+total+"/"+c.in+"/"+len+"/"+c.uri;
        used.add(key);
        File file=cache.get(key);
        if(file==null||!file.exists()){
            File tmp=null;
            try{
                if(len<=0||len>1800000||total>7200000)return;
                File dir=e.getCacheDir();
                if(dir.getUsableSpace()<len*192+32000000)return;
                tmp=File.createTempFile("aligned-",".wav",dir);
                Clip range=c.copy();range.out=c.in+len;
                try(RandomAccessFile out=new RandomAccessFile(tmp,"rw")){
                    Writer w=new Writer(out,start,total,range.in,len);
                    AtomicBoolean stop=new AtomicBoolean();
                    if(!readPiper(e,range,w))Speech.decode(e,range,stop,null,(buf,rate,ch,fp,t)->{
                        if(ticket!=e.generation)stop.set(true);
                        else w.add(buf,rate,ch,fp,t);
                    });
                    if(stop.get()||!w.written)throw new IOException();
                }
                cache.put(key,tmp);file=tmp;
            }catch(Exception unsupported){
                if(tmp!=null)tmp.delete();
                return; // Exotic formats and low storage retain the original Media3 path.
            }
        }
        Clip source=new Clip();source.uri=Uri.fromFile(file).toString();source.mime="audio/wav";
        source.length=source.out=total;c.aligned=source;
    }

    // Piper produces standard mono WAVs. Read these without a platform extractor,
    // which can misreport PCM boundaries on short takes.
    static boolean readPiper(Editor e,Clip c,Writer writer)throws IOException{
        Uri uri=Uri.parse(c.uri);
        if(!"file".equals(uri.getScheme())||uri.getPath()==null)return false;
        File f=new File(uri.getPath());
        if(!f.getName().startsWith("piper")||!e.getFilesDir().equals(f.getParentFile()))return false;
        try(RandomAccessFile in=new RandomAccessFile(f,"r")){
            return copyWave(in,writer);
        }
    }
    static boolean copyWave(RandomAccessFile in,Writer writer)throws IOException{
        if(in.length()<44||in.readInt()!=0x52494646)return false;
        in.seek(8);if(in.readInt()!=0x57415645||in.readInt()!=0x666d7420)return false;
        in.seek(20);if(Short.reverseBytes(in.readShort())!=1)return false;
        int ch=Short.reverseBytes(in.readShort()),rate=Integer.reverseBytes(in.readInt());
        in.seek(34);if(Short.reverseBytes(in.readShort())!=16||in.readInt()!=0x64617461)return false;
        if(ch<1||ch>2||rate<8000||rate>48000)return false;
        long bytes=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
        writer.header(rate,ch);
        long first=writer.frames(writer.in)*ch*2;
        long remaining=Math.min(bytes-first,writer.frames(writer.len)*ch*2);
        if(remaining<=0)throw new IOException("Empty narration");
        in.seek(44+first);writer.out.seek(44+writer.frames(writer.start)*ch*2);
        byte[] buffer=new byte[65536];
        while(remaining>0){
            int n=(int)Math.min(buffer.length,remaining);
            in.readFully(buffer,0,n);writer.out.write(buffer,0,n);remaining-=n;
        }
        writer.written=true;return true;
    }
    static final class Writer implements Speech.PcmSink {
        final RandomAccessFile out;
        final long start,total,in,len;
        int rate,channels;
        boolean written;
        Writer(RandomAccessFile out,long start,long total,long in,long len){
            this.out=out;this.start=start;this.total=total;this.in=in;this.len=len;
        }
        long frames(long ms){return ms*rate/1000;}
        void header(int hz,int ch)throws IOException{
            if(ch<1||ch>2||hz<8000||hz>48000)throw new IOException();
            rate=hz;channels=ch;
            int stride=ch*2;
            long bytes=frames(total)*stride;
            if(bytes>Integer.MAX_VALUE-44)throw new IOException();
            ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
            h.putInt(0x46464952).putInt((int)bytes+36).putInt(0x45564157).putInt(0x20746d66)
             .putInt(16).putShort((short)1).putShort((short)ch).putInt(rate).putInt(rate*stride)
             .putShort((short)stride).putShort((short)16).putInt(0x61746164).putInt((int)bytes);
            out.write(h.array());out.setLength(44+bytes);
        }
        int inputRate,inputChannels,accumulated;
        long nextSource;
        float left,right;

        // Average consecutive samples for 88.2/96/176.4/192 kHz sources. Keep partial
        // frames across decoder buffers, and realign on timestamp discontinuities.
        void convert(ByteBuffer pcm,int hz,int ch,boolean fp,long timeUs,int step)throws IOException{
            int stride=ch*(fp?4:2);
            long first=Math.round((timeUs-in*1000)*hz/1000000.0);
            long skip=Math.max(0,-first);
            int n=(int)Math.min(pcm.remaining()/stride-skip,frames(len)*step-Math.max(0,first));
            if(n<=0)return;
            pcm.position(pcm.position()+(int)skip*stride);
            first+=skip;
            if(first!=nextSource){accumulated=0;left=right=0;}
            nextSource=first+n;
            ByteBuffer data=ByteBuffer.allocate((n/step+1)*channels*2).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<n;i++){
                // Conventional Android channel order. Omit LFE and share center across L/R.
                for(int k=0;k<ch;k++){
                    float v=fp?pcm.getFloat()*32768:pcm.getShort();
                    if(k==0)left+=v;
                    else if(k==1)right+=v;
                    else if(k==2&&ch!=4){left+=v*.7071f;right+=v*.7071f;}
                    else if(k>=4||ch==4){
                        if((k&1)==0)left+=v*.5f;else right+=v*.5f;
                    }
                }
                accumulated++;
                if((first+i+1)%step==0){
                    float gain=1f/(accumulated*(ch<=2?1f:ch==4?1.5f:1.7071f+(ch>=5?.5f:0)+(ch>=7?.5f:0)));
                    data.putShort(sample(left*gain));
                    if(channels==2)data.putShort(sample(right*gain));
                    accumulated=0;left=right=0;
                }
            }
            if(data.position()==0)return;
            out.seek(44+(frames(start)+first/step)*channels*2);
            out.write(data.array(),0,data.position());written=true;
        }
        static short sample(float v){return (short)Math.round(Math.max(-32768,Math.min(32767,v)));}
        public void add(ByteBuffer pcm,int hz,int ch,boolean fp,long timeUs)throws IOException{
            if(hz<8000||hz>192000||ch<1||ch>8)throw new IOException("Unsupported audio layout "+hz+" Hz, "+ch+" channels");
            int step=hz>96000?4:hz>48000?2:1;
            if(hz%step!=0)throw new IOException("Unsupported sample rate "+hz);
            if(rate==0){inputRate=hz;inputChannels=ch;header(hz/step,Math.min(2,ch));}
            if(inputRate!=hz||inputChannels!=ch)throw new IOException("Audio format changed during decode");
            if(ch>2||step>1){convert(pcm,hz,ch,fp,timeUs,step);return;}
            int stride=ch*(fp?4:2);
            long first=Math.round((timeUs-in*1000)*rate/1000000.0);
            long skip=Math.max(0,-first),offset=Math.max(0,first);
            long n=Math.min(pcm.remaining()/stride-skip,frames(len)-offset);
            if(n<=0)return;
            pcm.position(pcm.position()+(int)skip*stride);
            byte[] data=new byte[(int)n*ch*2];
            if(fp){
                ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
                while(b.hasRemaining())b.putShort(sample(pcm.getFloat()*32768));
            }else pcm.get(data);
            out.seek(44+(frames(start)+offset)*ch*2);out.write(data);written=true;
        }
    }
}
