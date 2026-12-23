package studio.prismcut;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** ISO BMFF static HDR metadata inside HEVC VisualSampleEntry. Does not alter media samples. */
final class Mastering {
    static byte[] boxes(boolean p3,int peak,int black,int cll,int fall)throws IOException{
        if(peak<1||peak>10000||black<0||black>=10000*peak||fall<1||fall>cll||cll>10000)
            throw new IOException("Check display limits and ensure MaxFALL ≤ MaxCLL.");
        int[] points=p3?new int[]{13250,34500,7500,3000,34000,16000}:new int[]{8500,39850,6550,2300,35400,14600};
        ByteBuffer b=ByteBuffer.allocate(44);
        b.putInt(32).putInt(0x6d646376);
        for(int p:points)b.putShort((short)p);
        b.putShort((short)15635).putShort((short)16450).putInt(peak*10000).putInt(black);
        b.putInt(12).putInt(0x636c6c69).putShort((short)cll).putShort((short)fall);
        return b.array();
    }
    static String name(byte[] bytes,int start){return new String(bytes,start+4,4,StandardCharsets.US_ASCII);}
    static int find(ByteBuffer b,int start,int end,String...types)throws IOException{
        for(int p=start;p+8<=end;){
            int n=b.getInt(p);
            if(n<8||n>end-p)throw new IOException("Unsupported MP4 box layout");
            for(String type:types)if(name(b.array(),p).equals(type))return p;
            p+=n;
        }
        return -1;
    }
    static byte[] insert(byte[] movie,byte[] meta)throws IOException{
        ByteBuffer b=ByteBuffer.wrap(movie);
        int start=8;
        while(start<movie.length){
            int track=find(b,start,movie.length,"trak");
            if(track<0)break;
            start=track+b.getInt(track);
            List<Integer> parents=new ArrayList<>(Arrays.asList(0,track));
            int p=track;
            for(String type:new String[]{"mdia","minf","stbl","stsd","hvc1,hev1"}){
                int offset=type.contains(",")?16:8;
                p=find(b,p+offset,p+b.getInt(p),type.split(","));
                if(p<0)break;
                parents.add(p);
            }
            if(p<0)continue;
            int end=p+b.getInt(p),children=p+86;
            if(children>end)throw new IOException("Short HEVC entry");
            for(int q=children;q<end;){
                int old=find(b,q,end,"mdcv","clli");
                if(old<0)break;
                b.putInt(old+4,0x66726565);q=old+b.getInt(old);
            }
            for(int parent:parents)b.putInt(parent,b.getInt(parent)+meta.length);
            return ByteBuffer.allocate(movie.length+meta.length).put(movie,0,end).put(meta).put(movie,end,movie.length-end).array();
        }
        throw new IOException("No HEVC sample description");
    }
    static void apply(File file,byte[] meta)throws IOException{
        try(RandomAccessFile f=new RandomAccessFile(file,"rw")){
            long length=f.length();
            for(long p=0;p+8<=length;){
                f.seek(p);long size=Integer.toUnsignedLong(f.readInt());int type=f.readInt();
                if(size==0)throw new IOException("Open-ended MP4 box");
                boolean extended=size==1;
                if(extended)size=f.readLong();
                if(size<(extended?16:8)||size>length-p)throw new IOException("Invalid MP4 size");
                if(type==0x6d6f6f76){
                    if(extended||size>64L*1024*1024)throw new IOException("Unsupported movie index size");
                    byte[] data=new byte[(int)size];f.seek(p);f.readFully(data);
                    byte[] next=insert(data,meta);
                    // Grow a trailing moov in place. Otherwise retain all chunk offsets by padding.
                    if(p+size<length){f.seek(p+4);f.writeInt(0x66726565);p=length;}
                    f.seek(p);f.write(next);f.seek(p);byte[] check=new byte[8192];
                    for(int i=0;i<next.length;){
                        int n=Math.min(check.length,next.length-i);f.readFully(check,0,n);
                        for(int j=0;j<n;j++)if(next[i+j]!=check[j])throw new IOException("Metadata verification failed");
                        i+=n;
                    }
                    return;
                }
                p+=size;
            }
            throw new IOException("Missing movie box");
        }
    }
}
