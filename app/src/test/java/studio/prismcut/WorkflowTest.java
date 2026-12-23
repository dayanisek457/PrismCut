package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import static studio.prismcut.Project.*;

public class WorkflowTest {
    Project fixture()throws Exception{
        Clip c=new Clip();c.name="Example";c.mime="video/mp4";c.uri="content://one";c.length=c.out=5000;
        Cue.collect(c.cues,"""
            {"result":[{"word":"one","start":0.1,"end":0.35},{"word":"two","start":0.4,"end":0.7},
            {"word":"three","start":2.1,"end":2.5}]}
            """,100);
        Project p=new Project();p.bin.add(c);p.append(c);return p;
    }
    @Test public void captionTimingSurvivesPersistence()throws Exception{
        Project p=fixture();p.wordMode=true;p.current().speed=200;
        p=Project.load(p.save());
        assertEquals(3,Cue.display(p).size());assertEquals(100,Cue.display(p).get(0).from);
        assertEquals(2,Cue.timeline(p).size());assertTrue(Cue.srt(p).contains("one two"));
    }
    @Test public void oldCaptionsStayReadable()throws Exception{
        Project p=fixture();p.wordMode=true;p.current().cues.clear();
        p.current().cues.add(new Cue(new org.json.JSONArray("[20,400,\"Hello\"]")));
        assertEquals("Hello",Cue.display(p).get(0).text);
        assertTrue(WordEdit.visible(p.current()).isEmpty());
    }
    @Test public void correctionUpdatesTextAndWord()throws Exception{
        Project p=fixture();Clip c=p.current();WordEdit.correct(c,WordEdit.visible(c).get(1),"second");
        assertEquals("one second",c.cues.get(0).text);assertEquals("two",p.bin.get(0).cues.get(0).words.get(1).text);
    }
    @Test public void pausesUseSourceBounds()throws Exception{
        Project p=fixture();Clip c=p.current();c.in=180;c.out=2550;
        Project q=WordEdit.assemble(p,c,new boolean[]{true,true,true},500);
        assertEquals(2,q.cuts.size());assertEquals(180,q.current().in);assertEquals(900,q.current().out);
        assertEquals(2125,q.cuts.get(1).in);assertEquals(2550,q.cuts.get(1).out);assertEquals(1,p.cuts.size());
    }
    @Test public void excludeMiddleWord()throws Exception{
        Project p=fixture();Project q=WordEdit.assemble(p,p.current(),new boolean[]{true,false,true},Long.MAX_VALUE);
        assertEquals(2,q.cuts.size());assertFalse(Cue.srt(q).contains("two"));assertEquals(500,q.current().out);
    }
    @Test public void copyPasteIsIndependent()throws Exception{
        Project p=fixture();p.append(p.current());p.current().grade[RED]=13;
        Batch b=new Batch();b.copy(p,new boolean[]{true,true});Project q=new Project();b.paste(q,0);
        q.cuts.get(1).grade[RED]=0;b.paste(q,1);
        assertEquals(4,q.cuts.size());assertEquals(1,q.bin.size());assertEquals(13,q.cuts.get(2).grade[RED]);
    }
    @Test public void relinkValidatesBeforeMutation()throws Exception{
        Project p=fixture();Clip c=p.current();p.layers.add(new Layer(c,0));Clip other=c.copy();
        other.uri="content://two";other.length=4200;String old=c.uri;
        assertThrows(IllegalArgumentException.class,()->Batch.relink(p,old,other));
        assertEquals(old,p.bin.get(0).uri);other.length=5200;
        Batch.relink(p,old,other);assertEquals(other.uri,p.layers.get(0).clip.uri);assertEquals(5000,p.current().out);
    }
    @Test public void channelCurvesArePerNode()throws Exception{
        Project p=fixture();p.current().grade[BLUE]=10;p.current().addNode();
        Clip c=Project.load(p.save()).current();assertEquals(0,c.grade[BLUE]);c.selectNode(0);
        assertEquals(.35f,Grade.points(c.grade,BLUE)[0],.001f);
        assertEquals(.25f,Grade.points(c.grade,RED)[0],.001f);
    }
}
