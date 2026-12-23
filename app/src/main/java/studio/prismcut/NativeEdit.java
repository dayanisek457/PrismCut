package studio.prismcut;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Conform.*;

/** Bounded, read-only cut extraction. Project paths are never opened. */
final class NativeEdit {
    static final int LIMIT=12000000;
    static Element parse(byte[] bytes)throws Exception{
        String text=new String(bytes,"UTF-8").replace("\ufeff","");
        if(text.contains("<!DOCTYPE")||text.contains("<!ENTITY")||text.indexOf(0)>=0)throw new IOException("Unsupported declarations");
        text=text.replaceAll("(<[/]?)[A-Za-z0-9_]+::","$1");
        DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setExpandEntityReferences(false);
        DocumentBuilder parser=factory.newDocumentBuilder();
        parser.setEntityResolver((pub,sys)->{throw new IOException("External references disabled");});
        return parser.parse(new InputSource(new StringReader(text))).getDocumentElement();
    }
    static byte[] read(InputStream input,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] part=new byte[32768];int n;
        while((n=input.read(part))!=-1){if(n>limit-out.size())throw new IOException("Project exceeds expanded size limit");out.write(part,0,n);}
        return out.toByteArray();
    }
    static Element first(Element root,String key){
        return root==null?null:(Element)root.getElementsByTagName(key).item(0);
    }
    static long integer(Element e,String key)throws IOException{
        String s=value(e,key);if(s.isEmpty())return 0;
        try{return Long.parseLong(s);}catch(NumberFormatException ex){throw new IOException("Unsupported time field "+key);}
    }
    static class Shot{
        long from,to,in;String name;
        Shot(String path,long start,long stop,long trim){
            name=path.replace('\\','/');name=name.substring(name.lastIndexOf('/')+1);
            from=start;to=stop;in=trim;
        }
    }
    final List<Shot> shots=new ArrayList<>();
    final HashMap<String,Element> ids=new HashMap<>();
    Element ref(Element parent,String tag){
        Element e=first(parent,tag);if(e==null)return null;
        String id=e.getAttribute("ObjectRef");if(!id.isEmpty())return ids.get("#"+id);
        id=e.getAttribute("ObjectURef");return id.isEmpty()?e:ids.get("@"+id);
    }
    void premiere(Element root)throws Exception{
        if(!"PremiereData".equals(root.getTagName())||root.getElementsByTagName("Sequence").getLength()!=1)
            throw new IOException("Provide a single Premiere sequence");
        for(Node n=root.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element){
            Element v=(Element)n;
            if(v.hasAttribute("ObjectID"))ids.put("#"+v.getAttribute("ObjectID"),v);
            if(v.hasAttribute("ObjectUID"))ids.put("@"+v.getAttribute("ObjectUID"),v);
        }
        NodeList items=root.getElementsByTagName("VideoClipTrackItem");
        for(int i=0;i<items.getLength();i++){
            Element item=(Element)items.item(i);if(!item.hasAttribute("ObjectID"))continue;
            Element track=first(item,"TrackItem"),sub=ref(item,"SubClip"),video=ref(sub,"Clip");
            Element clip=child(video,"Clip");if(clip==null)clip=video;
            Element source=ref(clip,"Source"),media=ref(source,"Media");
            String path=value(media,"ActualMediaFilePath");if(path.isEmpty())path=value(media,"FilePath");
            if(path.isEmpty())path=value(sub,"Name");
            long from=integer(track,"Start"),to=integer(track,"End"),in=integer(clip,"InPoint"),out=integer(clip,"OutPoint");
            if(clip==null||path.isEmpty()||out>0&&Math.abs(out-in-(to-from))>254016000L)throw new IOException("Unsupported nested or retimed shot");
            shots.add(new Shot(path,Math.round(from/254016000d),Math.round(to/254016000d),Math.round(in/254016000d)));
        }
    }
    void resolve(Element root,int fps)throws Exception{
        Element videos=child(root,"VideoTrackVec");
        if(videos==null||videos.getElementsByTagName("Sm2TiTransition").getLength()>0)throw new IOException("Provide a cuts-only video timeline");
        NodeList items=videos.getElementsByTagName("Sm2TiVideoClip");
        for(int i=0;i<items.getLength();i++){
            Element item=(Element)items.item(i);
            String path=value(item,"MediaFilePath");if(path.isEmpty())path=value(item,"Name");
            long from=integer(item,"Start"),length=integer(item,"Duration"),in=integer(item,"In");
            shots.add(new Shot(path,ms(from,fps),ms(from+length,fps),ms(in,fps)));
        }
    }
    Project load(byte[] input,Project pool)throws Exception{
        if(input.length<4)throw new IOException("Incomplete project");
        boolean drp=input[0]=='P'&&input[1]=='K';
        if(drp){
            if(pool.fps<=0)throw new IOException("Select the original timeline frame rate in Deliver first");
            try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(input))){
                int count=0,total=0,sequences=0;ZipEntry entry;
                while((entry=zip.getNextEntry())!=null){
                    if(++count>500)throw new IOException("Too many entries");
                    byte[] data=read(zip,LIMIT-total);total+=data.length;
                    if(entry.getName().startsWith("SeqContainer/")&&entry.getName().endsWith(".xml")){
                        if(++sequences>1)throw new IOException("Multiple Resolve timelines are unsupported");
                        resolve(parse(data),pool.fps);
                    }
                }
            }
        }else{
            if((input[0]&255)==31&&(input[1]&255)==139)try(GZIPInputStream gz=new GZIPInputStream(new ByteArrayInputStream(input))){input=read(gz,LIMIT);}
            premiere(parse(input));
        }
        if(shots.isEmpty()||shots.size()>2000)throw new IOException("Expected 1–2000 video cuts");
        shots.sort(Comparator.comparingLong(x->x.from));long position=shots.get(0).from;
        Project q=new Project();q.name=drp?"Resolve · Cuts":"Premiere · Cuts";q.fps=pool.fps;
        Set<String> used=new HashSet<>();
        for(Shot s:shots){
            if(s.from!=position||s.to-s.from<80||s.in<0)throw new IOException("Use one contiguous video track without overlaps");
            Clip source=null;
            for(Clip c:pool.bin)if(!c.still()&&c.name.equals(s.name)){
                if(source!=null&&!source.uri.equals(c.uri))throw new IOException("Ambiguous pool file "+s.name);
                source=c;
            }
            if(source==null)throw new IOException("Add to pool first · "+s.name);
            Clip next=new Clip();next.uri=source.uri;next.mime=source.mime;next.name=source.name;next.length=source.length;
            next.in=s.in;next.out=s.in+s.to-s.from;
            if(next.out>next.length||next.out<=next.in)throw new IOException("Check source timecode for "+s.name);
            if(used.add(next.uri))q.bin.add(source.copy());
            q.cuts.add(next);position=s.to;
        }
        q.seek(0);return q;
    }
}
