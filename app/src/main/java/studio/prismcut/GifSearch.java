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
    static Stock.Hit gif(JSONObject item){
        Stock.Hit h=new Stock.Hit();JSONObject images=item.optJSONObject("images");
        h.link=Stock.first(item,"url");h.author=item.optString("username","");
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
