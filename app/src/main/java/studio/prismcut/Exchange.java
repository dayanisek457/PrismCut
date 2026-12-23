package studio.prismcut;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.*;
import javax.crypto.spec.SecretKeySpec;
import java.security.*;
import studio.prismcut.Project.Clip;

/** Native snapshots refer to this installation's URI grants. XML uses names for manual relinking. */
final class Exchange {
    static String escape(String text){
        return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
    }
    static String xml(Project p){
        int fps=p.fps==0?30:p.fps;
        String rate="<rate><timebase>"+fps+"</timebase><ntsc>FALSE</ntsc></rate>";
        StringBuilder s=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<xmeml version=\"5\"><sequence id=\"sequence-1\"><name>");
        s.append(escape(p.name)).append("</name><duration>").append(frames(p.total(),fps)).append("</duration>").append(rate);
        s.append("<media><video><format><samplecharacteristics>").append(rate).append("<width>").append(p.width()).append("</width><height>").append(p.height()).append("</height></samplecharacteristics></format><track>");
        int i=0;long at=0;
        for(Clip c:p.cuts){
            if(!EditOps.normal(c)||c.still())throw new IllegalArgumentException("XML requires normal-speed video cuts");
            long start=frames(at,fps),end=frames(at+c.duration(),fps),from=frames(c.in,fps);
            String name=escape(c.name);i++;
            s.append("<clipitem id=\"clipitem-"+i+"\"><name>"+name+"</name><duration>"+frames(c.length,fps)+"</duration>"+rate);
            s.append("<start>"+start+"</start><end>"+end+"</end><in>"+from+"</in><out>"+(from+end-start)+"</out>");
            s.append("<file id=\"file-"+i+"\"><name>"+name+"</name>"+rate+"<duration>"+frames(c.length,fps)+"</duration><media><video/></media></file>");
            s.append("<sourcetrack><mediatype>video</mediatype><trackindex>1</trackindex></sourcetrack></clipitem>\n");at+=c.duration();
        }
        return s.append("</track></video></media></sequence></xmeml>").toString();
    }
    static long frames(long ms,int fps){return Math.round(ms*fps/1000d);}
    static byte[] tag(byte[] key,byte[] content)throws Exception{
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(content);
    }
    static byte[] pack(Project p,byte[] key)throws Exception{
        byte[] content=p.save().getBytes(StandardCharsets.UTF_8);
        if(content.length>16000000)throw new IOException("Project exceeds snapshot limit");
        ByteArrayOutputStream data=new ByteArrayOutputStream();data.write(tag(key,content));data.write(content);return data.toByteArray();
    }
    static Project unpack(byte[] data,byte[] key)throws Exception{
        if(data.length<33)throw new IOException("Incomplete project");
        byte[] content=Arrays.copyOfRange(data,32,data.length);
        if(!MessageDigest.isEqual(Arrays.copyOf(data,32),tag(key,content)))throw new IOException("Use an unchanged snapshot from this installation");
        return Project.load(new String(content,StandardCharsets.UTF_8));
    }
}
