package studio.prismcut;
import java.io.*;
import java.util.zip.*;

/** Stream RGB scanlines through one zlib stream in bounded IDAT chunks. */
final class StripPng implements Closeable {
    private final DataOutputStream out;
    private final Deflater z=new Deflater(3);
    private final byte[] compressed=new byte[32768],row;
    private int remaining;
    StripPng(OutputStream output,int width,int height)throws IOException{
        out=new DataOutputStream(new BufferedOutputStream(output));row=new byte[1+width*3];remaining=height;
        out.writeLong(0x89504e470d0a1a0aL);
        byte[] header=java.nio.ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte)8).put((byte)2).array();
        chunk("IHDR",header,13);
    }
    private void chunk(String tag,byte[] buf,int n)throws IOException{
        CRC32 crc=new CRC32();byte[] name=tag.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        crc.update(name);crc.update(buf,0,n);
        out.writeInt(n);out.write(name);out.write(buf,0,n);out.writeInt((int)crc.getValue());
    }
    private void drain()throws IOException{
        int n=z.deflate(compressed);if(n>0)chunk("IDAT",compressed,n);
    }
    void write(int[] pixels,int offset)throws IOException{
        if(remaining<=0)throw new IOException("Unexpected PNG row");
        for(int i=1;i<row.length;i+=3){
            int p=pixels[offset++];row[i]=(byte)(p>>16);row[i+1]=(byte)(p>>8);row[i+2]=(byte)p;
        }
        z.setInput(row);while(!z.needsInput())drain();remaining--;
    }
    public void close()throws IOException{
        try{
            if(remaining==0){
                z.finish();while(!z.finished())drain();chunk("IEND",compressed,0);
            }
        }finally{z.end();out.close();}
    }
}
