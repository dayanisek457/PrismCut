package studio.prismcut;
import android.content.Context;
import android.net.Uri;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.*;
import java.util.*;

final class Hdr {
    static int transfer(MediaExtractor extractor)throws IOException{
        for(int i=0;i<extractor.getTrackCount();i++){
            MediaFormat f=extractor.getTrackFormat(i);
            if(!f.getString(MediaFormat.KEY_MIME).startsWith("video/"))continue;
            if(f.containsKey(MediaFormat.KEY_COLOR_TRANSFER)&&f.containsKey(MediaFormat.KEY_COLOR_STANDARD)
                &&f.getInteger(MediaFormat.KEY_COLOR_STANDARD)==MediaFormat.COLOR_STANDARD_BT2020){
                int t=f.getInteger(MediaFormat.KEY_COLOR_TRANSFER);
                if(t==MediaFormat.COLOR_TRANSFER_HLG||t==MediaFormat.COLOR_TRANSFER_ST2084)return t;
            }
        }
        throw new IOException("Expected BT.2020 HLG or PQ video. Use SDR for this project.");
    }
    static int validate(Context context,Project p)throws IOException{
        if(p.hasTitles()||p.layered()||(p.burn&&!Cue.timeline(p).isEmpty()))throw new IOException("Disable text layers, overlays and burned captions first.");
        int type=0;
        for(Project.Clip c:p.cuts){
            if(c.lens.active()||c.subject!=0||c.ai||c.repair||c.still()||c.flow||c.motionMode+c.noise+c.fade+c.blur+c.style+c.skin+c.grain+c.pixel+c.glow+c.fringe+c.sharpen>0||!c.title.isEmpty()||!c.lut.isEmpty())
                throw new IOException("Remove stills, titles, fades, effects and LUTs for HDR export.");
            for(int[] g:c.nodes)if(!Arrays.equals(g,new int[Project.COUNT]))throw new IOException("Reset SDR color corrections first.");
            MediaExtractor e=new MediaExtractor();
            try{
                e.setDataSource(context,Uri.parse(c.uri),null);int next=transfer(e);
                if(type!=0&&type!=next)throw new IOException("Do not mix HLG and PQ.");type=next;
            }finally{e.release();}
        }
        if(p.metadata){
            if(type!=MediaFormat.COLOR_TRANSFER_ST2084)throw new IOException("Static mastering metadata requires PQ sources.");
            Mastering.boxes(p.p3,p.nits,p.black,p.cll,p.fall);
        }
        return type;
    }
    static void verify(File file,int expected)throws IOException{
        MediaExtractor e=new MediaExtractor();
        try{e.setDataSource(file.getAbsolutePath());
            if(transfer(e)!=expected)throw new IOException("Encoder changed HDR transfer.");
            for(int i=0;i<e.getTrackCount();i++){
                MediaFormat f=e.getTrackFormat(i);
                if("video/hevc".equals(f.getString(MediaFormat.KEY_MIME)))return;
            }
            throw new IOException("HDR output requires HEVC.");}finally{e.release();}
    }
}
