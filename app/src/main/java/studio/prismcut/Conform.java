package studio.prismcut;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import javax.xml.parsers.*;
import java.util.*;
import java.io.*;
import studio.prismcut.Project.Clip;

/** Import edit decisions only. Never open a path or URL supplied by XML. */
final class Conform {
    static Element child(Element parent,String name){
        if(parent!=null)for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())
            if(n instanceof Element&&name.equals(n.getNodeName()))return (Element)n;
        return null;
    }
    static String value(Element e,String key){
        Element n=child(e,key);return n==null?"":n.getTextContent().trim();
    }
    static int number(Element e,String key)throws IOException{
        try{return Integer.parseInt(value(e,key));}
        catch(NumberFormatException ex){throw new IOException("Missing or invalid XML "+key);}
    }
    static int rate(Element e)throws IOException{
        Element rate=child(e,"rate");
        if("TRUE".equalsIgnoreCase(value(rate,"ntsc")))throw new IOException("Fractional frame rates are unsupported");
        int fps=number(rate,"timebase");
        if(fps<1||fps>60)throw new IOException("Unsupported frame rate");return fps;
    }
    static long ms(long t,int fps){return Math.round(t*1000d/fps);}
    static Project read(String xml,Project pool)throws Exception{
        if(xml.length()>4000000)throw new IOException("XML exceeds 4 MB");
        xml=xml.replace("<!DOCTYPE xmeml>","").replace("\ufeff","");
        if(xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY")||xml.indexOf(0)>=0)throw new IOException("External declarations are unsupported");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setExpandEntityReferences(false);
        DocumentBuilder parser=f.newDocumentBuilder();
        parser.setEntityResolver((pub,sys)->{throw new IOException("External reference");});
        Element root=parser.parse(new InputSource(new StringReader(xml))).getDocumentElement();
        if(!"xmeml".equals(root.getTagName()))throw new IOException("Select legacy Final Cut Pro XML");
        NodeList sequences=root.getElementsByTagName("sequence");
        if(sequences.getLength()!=1)throw new IOException("Export one flat sequence");
        Element sequence=(Element)sequences.item(0);
        Project result=new Project();result.name=value(sequence,"name")+" · XML";result.fps=rate(sequence);
        Element video=child(child(sequence,"media"),"video"),track=child(video,"track");
        if(track==null||video.getElementsByTagName("track").getLength()!=1)throw new IOException("Use one video track");
        Element format=child(child(video,"format"),"samplecharacteristics");
        if(format!=null&&child(format,"width")!=null&&child(format,"height")!=null){
            int w=number(format,"width"),h=number(format,"height");
            for(int i=0;i<6;i++)if(w>0&&h>0&&Math.abs(w/(double)h-new double[]{16./9,9./16,1,.8,4./3,1.5}[i])<.003){result.shape=i;break;}
        }
        HashMap<String,Clip> candidates=new HashMap<>();Set<String> duplicates=new HashSet<>();
        for(Clip c:pool.bin)if(!c.still()){
            Clip before=candidates.put(c.name,c);
            if(before!=null&&!before.uri.equals(c.uri))duplicates.add(c.name);
        }
        Map<String,String> names=new HashMap<>();
        Set<String> used=new HashSet<>();int last=0;
        for(Node n=track.getFirstChild();n!=null;n=n.getNextSibling()){
            if(!(n instanceof Element))continue;
            Element item=(Element)n;
            if("transitionitem".equals(n.getNodeName())||"generatoritem".equals(n.getNodeName()))throw new IOException("Flatten transitions and titles first");
            if(!"clipitem".equals(n.getNodeName()))continue;
            if(result.cuts.size()>=2000)throw new IOException("Sequence exceeds 2000 cuts");
            if(child(item,"rate")!=null&&rate(item)!=result.fps)throw new IOException("Mixed rates are unsupported");
            int start=number(item,"start"),end=number(item,"end"),in=number(item,"in"),out=number(item,"out");
            if(start!=last||end<=start||in<0||out<=in||out-in!=end-start)throw new IOException("Use contiguous cuts at normal speed");
            Element file=child(item,"file");
            String name=value(file,"name");
            if(file!=null){
                String id=file.getAttribute("id");
                if(!id.isEmpty()){if(name.isEmpty())name=names.getOrDefault(id,"");else names.put(id,name);}
            }
            if(name.isEmpty())name=value(item,"name");
            if(duplicates.contains(name)||!candidates.containsKey(name))throw new IOException("Import exactly one pool video named "+name);
            Clip source=candidates.get(name),c=new Clip();c.name=name;c.uri=source.uri;c.mime=source.mime;c.length=source.length;
            c.in=ms(in,result.fps);c.out=c.in+ms(end,result.fps)-ms(start,result.fps);
            if(c.out>c.length+Math.ceil(500d/result.fps)||c.out-c.in<80)throw new IOException("Check length and trim for "+name);
            if(c.out>c.length){c.in-=c.out-c.length;c.out=c.length;}
            if(c.in<0)throw new IOException("Source too short for "+name);
            if(used.add(c.uri))result.bin.add(source.copy());
            result.cuts.add(c);last=end;
        }
        if(last==0||child(sequence,"duration")!=null&&number(sequence,"duration")!=last)throw new IOException("Empty sequence or trailing gap");
        result.seek(0);return result;
    }
}
