package studio.prismcut;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class GifSearch {
    static String query(String term,int page)throws IOException{
        int offset=(page-1)*20;
        return "https://api.giphy.com/v1/gifs/search?q="+URLEncoder.encode(term,"UTF-8")+"&limit=20&offset="+offset+"&rating=g";
    }
    static JSONObject search(Editor e,String term,int page)throws Exception{
        String key=AgentKey.read(Stock.prefs(e,"GIPHY"),"PrismCut.GIPHY");
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        Stock.fetch(query(term,page)+"&api_key="+URLEncoder.encode(key,"UTF-8"),null,data,8000000,new AtomicBoolean(),n->{});
        return new JSONObject(data.toString("UTF-8"));
    }
    // Save only a service ID. Resolve each distinct ID once per playback/export graph.
    static boolean linked(Project.Clip c){return c.uri.startsWith("giphy:");}
    static boolean linked(Project p){
        for(Project.Clip c:p.cuts)if(linked(c))return true;
        for(Layer l:p.layers)if(linked(l.clip))return true;
        return false;
    }
    static String media(JSONObject data)throws IOException{
        Stock.Hit result=gif(data);
        if(result.src.isEmpty()||!URI.create(result.src).getHost().endsWith(".giphy.com"))throw new IOException();
        return result.src;
    }
    static Project resolve(Editor e,String json)throws Exception{
        Project graph=Project.load(json);
        List<Project.Clip> clips=new ArrayList<>(graph.cuts);
        for(Layer l:graph.layers)clips.add(l.clip);
        String key=AgentKey.read(Stock.prefs(e,"GIPHY"),"PrismCut.GIPHY");
        Map<String,String> sources=new HashMap<>();
        for(Project.Clip c:clips)if(linked(c)){
            String id=c.uri.substring(6);
            if(!id.matches("[A-Za-z0-9_-]{1,128}"))throw new IOException();
            if(!sources.containsKey(id)){
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                Stock.fetch("https://api.giphy.com/v1/gifs/"+id+"?rating=g&api_key="+URLEncoder.encode(key,"UTF-8"),null,data,2000000,new AtomicBoolean(),n->{});
                JSONObject item=new JSONObject(data.toString("UTF-8")).getJSONObject("data");
                if(!id.equals(item.getString("id")))throw new IOException();
                sources.put(id,media(item));
            }
            c.uri=sources.get(id);
        }
        return graph;
    }
    static void insert(Editor e,Stock.Hit h,int dest){
        if(!h.id.matches("[A-Za-z0-9_-]{1,128}")||h.src.isEmpty()){e.toast("No playable GIF rendition");return;}
        e.pro.run("Reading GIF duration",(stop,progress)->{
            android.media.MediaExtractor extractor=new android.media.MediaExtractor();
            long duration=0;
            try{
                extractor.setDataSource(h.src,Collections.emptyMap());
                for(int i=0;i<extractor.getTrackCount();i++){
                    android.media.MediaFormat f=extractor.getTrackFormat(i);
                    if(f.getString("mime").startsWith("video/")&&f.containsKey("durationUs"))duration=f.getLong("durationUs")/1000;
                }
            }catch(Exception err){throw new IOException("Unable to stream GIF. Check your connection.");}
            finally{extractor.release();}
            if(duration<80)throw new IOException("No playable animation duration.");
            Project.Clip c=new Project.Clip();c.uri="giphy:"+h.id;c.name="GIPHY · "+h.author;
            c.mime="video/mp4";c.length=c.out=duration;c.gain=0;
            return ()->e.acceptMedia(c,dest==2,dest==0);
        });
    }
    static Stock.Hit gif(JSONObject item){
        Stock.Hit h=new Stock.Hit();JSONObject images=item.optJSONObject("images");
        h.id=item.optString("id","");h.link=Stock.first(item,"url");h.author=item.optString("username","");
        if(h.author.isEmpty())h.author=item.optString("title","GIF");else h.author="@"+h.author;
        if(images!=null){
            for(String size:new String[]{"fixed_width_still","fixed_height_still","original_still"}){
                h.thumb=Stock.first(images.optJSONObject(size),"url");if(!h.thumb.isEmpty())break;
            }
            for(String size:new String[]{"original","fixed_height","fixed_width","downsized_small"}){
                JSONObject f=images.optJSONObject(size);String mp4=Stock.first(f,"mp4");
                if(mp4.isEmpty())continue;
                if(h.src.isEmpty()){h.src=mp4;h.width=f.optInt("width");h.height=f.optInt("height");}
                if(h.preview.isEmpty()||size.equals("fixed_height"))h.preview=mp4;
            }
        }
        return h;
    }
}
