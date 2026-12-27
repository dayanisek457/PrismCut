package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.net.URLDecoder;

public class DiscoveryTest {
    @Test public void rawKeyAndFailures(){
        assertEquals("abcd",Stock.normalize(" Authorization: Bearer ab\ncd "));
        assertEquals("ABC",Stock.normalize("Token ABC"));
        assertTrue(Stock.error(new java.io.IOException("HTTP 429"),"Pexels").contains("rate limit"));
        assertTrue(Stock.error(new java.io.IOException("HTTP 401"),"Pexels").contains("key"));
    }
    @Test public void pexelsWithoutImageOrUser()throws Exception{
        Stock.Hit hit=new Stock.Hit(new JSONObject("{duration:8,video_files:[null,"+
            "{file_type:'video/mp4',width:1920,height:1080,link:'https://videos.pexels.com.example.org/a'},"+
            "{file_type:'video/mp4',width:640,height:360,link:'https://player.vimeo.com/external/b.mp4?profile_id=1'},"+
            "{file_type:'video/mp4',width:1920,height:1080,link:'https://videos.pexels.com/c'}]}"),true,true);
        assertTrue(hit.matches(1,1));assertEquals("https://videos.pexels.com/c",hit.src);
        assertTrue(hit.preview.startsWith("https://player.vimeo.com/"));
        assertFalse(Stock.trusted("https://player.vimeo.com.fake.org/a"));
    }
    @Test public void pixabayUsesTinyPreview()throws Exception{
        Stock.Hit hit=new Stock.Hit(new JSONObject("{videos:{medium:{url:'https://cdn.pixabay.com/a'},tiny:{url:'https://cdn.pixabay.com/b'}}}"),false,true);
        assertTrue(hit.src.endsWith("/a"));assertTrue(hit.preview.endsWith("/b"));
    }
    @Test public void freeSoundSearchAndRights()throws Exception{
        String raw=Freesound.url("rain & wind",2,3,2);assertTrue(raw.contains("%26"));
        String url=URLDecoder.decode(raw,"UTF-8");
        assertTrue(url.contains("license:\"Creative Commons 0\" tag:music duration:[30 TO *]"));assertTrue(url.contains("page=2"));
        JSONObject item=new JSONObject("{license:'https://creativecommons.org/publicdomain/zero/1.0/',previews:{'preview-hq-mp3':'https://cdn.freesound.org/previews/hq.mp3'}}");
        assertTrue(Freesound.parse(item).url().endsWith("hq.mp3"));
        assertNull(Freesound.parse(item.put("license","Attribution")));
        item.put("license","Creative Commons 0").getJSONObject("previews").put("preview-hq-mp3","https://cdn.freesound.org.fake.org/a");
        assertNull(Freesound.parse(item));
    }
    @Test public void fontNameSubset()throws Exception{
        String url="https://fonts.gstatic.com/l/font?kit=ABC_123&skey=cd068b3&v=v17";
        assertEquals(url,FontShelf.source("src: url("+url+") format('truetype');"));
    }
}
