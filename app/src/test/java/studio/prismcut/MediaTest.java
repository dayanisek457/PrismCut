package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.*;
import java.util.*;

public class MediaTest {
    @Test public void restrictDownloads(){
        assertFalse(Stock.trusted("https://pixabay.com.evil.example/a"));
        assertFalse(Stock.trusted("http://videos.pexels.com/a"));
        assertFalse(Stock.trusted("https://user@pixabay.com/a"));
        assertTrue(Stock.trusted("https://cdn.pixabay.com/a"));
    }
    @Test public void videoChoiceAndFilters()throws Exception{
        Stock.Hit p=new Stock.Hit(new JSONObject("{url:'https://pexels.com',user:{name:'A'},duration:15,image:'x',video_files:["+
            "{file_type:'video/mp4',width:3840,height:2160,link:'https://videos.pexels.com/u'},"+
            "{file_type:'video/mp4',width:1920,height:1080,link:'https://videos.pexels.com/v'}]}"),true,true);
        assertEquals(1920,p.width);assertTrue(p.matches(1,2));assertFalse(p.matches(1,1));assertFalse(p.matches(2,2));
        Stock.Hit b=new Stock.Hit(new JSONObject("{pageURL:'x',user:'B',duration:61,videos:{small:{width:480,height:854,url:'https://cdn.pixabay.com/a'}}}"),false,true);
        assertTrue(b.matches(2,3));assertFalse(b.matches(3,0));
    }
    @Test public void stillImages()throws Exception{
        Stock.Hit p=new Stock.Hit(new JSONObject("{url:'x',photographer:'A',width:640,height:640,src:{small:'a',large2x:'https://images.pexels.com/b'}}"),true,false);
        assertTrue(p.matches(3,0));
        Stock.Hit b=new Stock.Hit(new JSONObject("{pageURL:'x',user:'B',imageWidth:1200,imageHeight:800,previewURL:'x',largeImageURL:'https://pixabay.com/b'}"),false,false);
        assertTrue(b.matches(1,0));
    }
    @Test public void preserveWordTimesAndManualLines()throws Exception{
        Cue c=new Cue(0,2000,"a b c d");
        for(int i=0;i<4;i++)c.words.add(new Cue(i*200,i*200+135,"abcd".substring(i,i+1)));
        Cue fixed=new Cue(2200,2700,"Correction");
        List<Cue> lines=Cue.regroup(Arrays.asList(c,fixed),3);
        assertEquals(3,lines.size());assertEquals("a b c",lines.get(0).text);
        assertEquals(600,lines.get(1).from);assertSame(fixed,lines.get(2));
        assertEquals(4,Cue.regroup(lines,6).get(0).words.size());
    }
    @Test public void batchCorrection(){
        Project p=new Project();
        Project.Clip c=new Project.Clip();c.out=c.length=1000;
        Cue q=new Cue(0,800,"paris paris");q.words.add(new Cue(0,200,"paris"));q.words.add(new Cue(400,800,"Paris"));
        c.cues.add(q);p.append(c);q=p.current().cues.get(0);
        assertEquals(2,WordEdit.replace(p,"PARIS",null));assertEquals("paris paris",q.text);
        assertEquals(2,WordEdit.replace(p,"paris","Lyon"));assertEquals("Lyon Lyon",q.text);
        assertEquals(400,q.words.get(1).from);
    }
    @Test public void independentMotion(){
        Title t=new Title("Hello",0,2000);t.ms=100;t.outMs=500;
        assertEquals(1,t.copy().phase(100,false),.01);assertEquals(.2,t.copy().phase(1900,true),.01);
        t.outMs=0;assertEquals(1,t.copy().phase(1900,true),.01);
    }
}
