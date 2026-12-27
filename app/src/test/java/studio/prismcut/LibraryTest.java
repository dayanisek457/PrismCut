package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import static studio.prismcut.LibraryPacks.*;

public class LibraryTest {
    @Test public void speechChainIsReversible(){
        Project.Clip c=new Project.Clip();c.out=c.length=3000;c.gain=65;
        LocalTools.voice(c,0);assertTrue(c.voice>0);assertEquals(0,c.stem);
        LocalTools.voice(c,1);assertEquals(1,c.stem);
        Project.Clip q=c.copy();assertEquals(1,q.stem);assertArrayEquals(c.strip,q.strip);
        LocalTools.voice(q,3);assertEquals(0,q.voice+q.stem);assertArrayEquals(new int[5],q.strip);assertEquals(65,q.gain);
        LocalTools.voice(q,2);assertEquals(1,q.stem);assertTrue(q.voice>0);
    }
    @Test public void backgroundDefaultsAndRoundTrip()throws Exception{
        Project.Clip c=new Project.Clip();c.out=c.length=3000;
        assertEquals(0,c.subject);assertEquals(50,c.threshold);
        for(int i=1;i<Cutout.names.length;i++){
            c.subject=i;c.threshold=71;c.backdrop=i%4;Cutout effect=new Cutout(c.copy());
            assertEquals(i,effect.mode);assertEquals(c.backdrop,effect.backdrop);assertEquals(71,effect.edge);
        }
        org.json.JSONObject bad=c.json().put("subject",500);
        try{new Project.Clip(bad);fail("Invalid class accepted");}catch(org.json.JSONException expected){}
    }
    @Test public void bundledTitlesCanBeEdited(){
        for(int k=0;k<sets.length;k++){
            Title[] layers=pair(k,"Title","Text",300,3300);
            assertEquals("Title",layers[0].copy().text);assertEquals("Text",layers[1].copy().text);
            assertTrue(layers[1].start>layers[0].start);assertEquals(layers[1].end,layers[0].end);
        }
        for(int k=0;k<badges.length;k++)assertEquals(badges[k],badge(k,1000,2500).copy().text);
    }
    @Test public void camerasAnimateAcrossShot(){
        for(int i=0;i<cameras.length;i++){
            Project.Clip c=new Project.Clip();c.out=c.length=3000;
            camera(c,i);Project.Clip copy=c.copy();
            assertTrue(copy.animated());assertFalse(java.util.Arrays.equals(copy.camera(0),copy.camera(3000000)));
            assertEquals(poses[i][3]*.01f,copy.camera(3000000)[0],.0001);
        }
    }
}
