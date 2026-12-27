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
        if(!needs(c,start,total)||ticket!=e.generation)return;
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
                    Speech.decode(e,range,stop,null,(buf,rate,ch,fp,t)->{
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
        public void add(ByteBuffer pcm,int hz,int ch,boolean fp,long timeUs)throws IOException{
            if(rate==0)header(hz,ch);
            if(rate!=hz||channels!=ch)throw new IOException();
            int stride=ch*(fp?4:2);
            long first=Math.round((timeUs-in*1000)*rate/1000000.0);
            long skip=Math.max(0,-first),offset=Math.max(0,first);
            long n=Math.min(pcm.remaining()/stride-skip,frames(len)-offset);
            if(n<=0)return;
            pcm.position(pcm.position()+(int)skip*stride);
            byte[] data=new byte[(int)n*ch*2];
            if(fp){
                ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
                while(b.hasRemaining())b.putShort((short)Math.round(Math.max(-32768,Math.min(32767,pcm.getFloat()*32768))));
            }else pcm.get(data);
            out.seek(44+(frames(start)+offset)*ch*2);out.write(data);written=true;
        }
    }
}
