package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.net.URLDecoder;

public class DiscoveryTest {
    @Test public void gifLinksRoundTrip()throws Exception{
        Project p=new Project();Project.Clip c=new Project.Clip();c.uri="giphy:abc";c.length=c.out=1200;
        p.cuts.add(c);p.layers.add(new Layer(c,0));Project copy=Project.load(p.save());
        assertTrue(GifSearch.linked(copy));assertEquals(c.uri,copy.cuts.get(0).uri);
        assertEquals(c.uri,copy.layers.get(0).clip.uri);
    }
    @Test public void exactAuthorization()throws Exception{
        okhttp3.Request req=Pexels.build(Pexels.TEST,"curl -H \"Authorization: MiXeD\" \""+Pexels.TEST+"\"");
        assertEquals("MiXeD",req.header("Authorization"));assertEquals(Pexels.TEST,req.url().toString());
        assertEquals("GET",req.method());assertFalse(Pexels.Transport.client.followRedirects());
        assertThrows(IllegalArgumentException.class,()->Pexels.build(Pexels.TEST,"bad key"));
    }
    @Test public void photoProbeMatchesCurl(){
        assertEquals("https://api.pexels.com/v1/search?query=nature&per_page=1",Pexels.TEST);
        assertEquals("AbCXyZ012",Pexels.raw("\"Authorization: AbCXyZ012\""));
        assertEquals("AbCXyZ012",Pexels.raw(" \u200bAbCXyZ012\n"));
    }
    @Test public void galleryTypes()throws Exception{
        assertEquals("illustration",Stock.pixabayType(1));
        assertEquals("vector",Stock.pixabayType(2));
        assertEquals("https://api.giphy.com/v1/gifs/search?q=a+%26+b&limit=20&offset=20&rating=g",GifSearch.query("a & b",2));
        assertFalse(Stock.trusted("https://media.giphy.com.evil.example/f.mp4"));
        Stock.Hit gif=GifSearch.gif(new JSONObject("{username:'artist',images:{fixed_height:{mp4:'https://media2.giphy.com/a.mp4'},original:{mp4:'https://media.giphy.com/b.mp4'},fixed_width_still:{url:'https://media.giphy.com/p.gif'}}}"));
        assertTrue(gif.preview.endsWith("a.mp4"));assertTrue(gif.src.endsWith("b.mp4"));
        assertEquals("@artist",gif.author);assertTrue(gif.thumb.endsWith("p.gif"));
    }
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
