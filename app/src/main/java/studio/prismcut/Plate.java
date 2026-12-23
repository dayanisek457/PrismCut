package studio.prismcut;
import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.media3.common.util.GlUtil;
import java.io.IOException;

/** One decoder and one resident texture per distinct video plate per graph. */
final class Plate {
    static boolean video(String id){return id!=null&&id.startsWith("movie|");}
    static String label(String id){return video(id)?"Video":"Image";}
    static String encode(String uri,long start,long end){return "movie|"+start+"|"+end+"|"+uri;}
    static long position(long start,long end,long ms){return Math.max(start,Math.min(end-1,start+ms));}
    final MediaMetadataRetriever decoder;
    final long start,end;
    long last=-1;int texture;
    Plate(Context ctx,String spec)throws Exception{
        String[] fields=spec.split("[|]",4);start=Long.parseLong(fields[1]);end=Long.parseLong(fields[2]);
        decoder=new MediaMetadataRetriever();
        try{decoder.setDataSource(ctx,Uri.parse(fields[3]));}catch(Exception ex){decoder.release();throw ex;}
    }
    int texture(long ms,int w,int h)throws Exception{
        long at=position(start,end,ms);
        if(last==at&&texture!=0)return texture;
        int edge=Math.min(1920,Math.max(w,h));
        Bitmap b=decoder.getScaledFrameAtTime(at*1000,MediaMetadataRetriever.OPTION_CLOSEST,edge,edge);
        if(b==null)throw new IOException("Cannot read video B. Reconnect its merge input.");
        try{
            Matrix m=new Matrix();m.setScale(1,-1);
            Bitmap flipped=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,false);
            try{
                if(texture!=0){GlUtil.deleteTexture(texture);texture=0;}
                texture=GlUtil.createTexture(flipped);last=at;return texture;
            }finally{if(flipped!=b)flipped.recycle();}
        }finally{b.recycle();}
    }
    void close()throws Exception{
        try{decoder.release();}finally{if(texture!=0)GlUtil.deleteTexture(texture);}
    }
}
