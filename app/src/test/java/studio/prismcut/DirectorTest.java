package studio.prismcut;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class DirectorTest {
    @Test public void advancedDraft()throws Exception{
        Project p=sample();p.layers.add(new Layer(p.current(),0));p.music=p.current().copy();
        p.current().grade[0]=23;p.append(p.current());p.current().grade[0]=0;
        AgentPlan a=new AgentPlan(p);
        a.run("copy_grade",new JSONObject("{source:1,first:2,last:2}"));
        a.run("layout",new JSONObject("{id:1,x:50,y:80,size:10}"));
        a.run("output",new JSONObject("{resolution:1080,fps:24}"));
        a.run("keyframe",new JSONObject("{clip:1,offset:2000,zoom:115,x:0,y:0,degrees:20}"));
        a.run("mix",new JSONObject("{id:0,volume:31,fadeMs:800,duck:60}"));
        a.run("overlay",new JSONObject("{id:1,x:10,y:15,size:50,opacity:70}"));
        assertFalse(a.run("layers",new JSONObject("{first:1}")).toString().contains("private"));
        Project q=Project.load(a.draft.save());assertEquals(23,q.cuts.get(1).grade[0]);assertEquals(80,q.titles.get(0).y);
        assertEquals(24,q.fps);assertEquals(115,q.cuts.get(0).keys.points.get(2000L)[0]);
        assertEquals(31,q.musicGain);assertEquals(70,q.layers.get(0).opacity);assertEquals(p.save(),a.original);
    }
    @Test public void agentChecksBeforeEditing()throws Exception{
        Project p=sample();p.layers.add(new Layer(p.current(),0));p.tracks.locks.add("V2");
        AgentPlan a=new AgentPlan(p);String before=a.draft.save();
        try{a.run("overlay",new JSONObject("{id:1,x:10,y:15,size:50,opacity:70}"));fail();}catch(IllegalArgumentException expected){}
        try{a.run("output",new JSONObject("{resolution:1080,fps:59}"));fail();}catch(IllegalArgumentException expected){}
        assertEquals(before,a.draft.save());assertTrue(a.edits.isEmpty());
    }
    Project sample(){
        Project p=new Project();Project.Clip c=new Project.Clip();c.name="secretName";c.uri="content://private/example";c.mime="video/mp4";c.length=c.out=5000;
        p.append(c);p.titles.add(new Title("private title",0,2000));p.seek(100);return p;
    }
    @Test public void metadataOnly()throws Exception{
        AgentPlan a=new AgentPlan(sample());String result=a.inspect(1).toString();
        assertFalse(result.contains("private"));assertFalse(result.contains("secretName"));
        assertTrue(result.contains("5000"));
    }
    @Test public void multiToolDraft()throws Exception{
        Project p=sample();AgentPlan a=new AgentPlan(p);
        a.run("split",new JSONObject("{ms:2000}"));
        a.run("canvas",new JSONObject("{ratio:'9:16'}"));
        a.run("adjust",new JSONObject("{clip:2,parameter:zoom,value:125}"));
        a.run("marker",new JSONObject("{ms:2000}"));
        a.run("title",new JSONObject("{start:100,end:1600,style:10,text:'Hello'}"));
        assertEquals(5,a.edits.size());assertEquals(1,p.cuts.size());assertEquals(a.original,p.save());
        Project q=Project.load(a.draft.save());assertEquals(1,q.shape);assertEquals(5000,q.total());assertEquals(125,q.cuts.get(1).zoom);
        assertEquals("Hello",q.titles.get(1).text);assertTrue(q.markers.contains(2000L));assertEquals(100,q.cursor);
    }
    @Test public void invalidToolAndLockedTrack()throws Exception{
        Project p=sample();AgentPlan a=new AgentPlan(p);String before=a.draft.save();
        for(String bad:new String[]{"{clip:1,parameter:zoom,value:900}","{clip:1,parameter:gain,value:1}","{clip:1,parameter:contrast,value:0.2}","{clip:0,parameter:zoom,value:103}"}){
            try{a.run("adjust",new JSONObject(bad));fail();}catch(IllegalArgumentException expected){}
        }
        try{a.run("delete",new JSONObject());fail();}catch(IllegalArgumentException expected){}
        assertEquals(before,a.draft.save());a.draft.tracks.locks.add("V1");
        try{a.run("split",new JSONObject("{ms:1000}"));fail();}catch(IllegalArgumentException expected){}
        assertEquals(1,a.draft.cuts.size());assertTrue(a.edits.isEmpty());
    }
    @Test public void adaptiveColor(){
        AutoLook dark=new AutoLook(),bright=new AutoLook();int[] frame=new int[100];Arrays.fill(frame,0xff484848);dark.sample(frame);
        Arrays.fill(frame,0xffc7bdbc);bright.sample(frame);
        assertTrue(dark.grade(null)[Project.EXP]>0);assertTrue(bright.grade(null)[Project.EXP]<0);
        assertTrue(bright.grade(dark)[Project.TEMP]<0);assertEquals(0,dark.grade(dark)[Project.EXP]);
    }
    @Test public void quietGaps(){
        short[] mono=new short[80000];Arrays.fill(mono,8000,24000,(short)3500);Arrays.fill(mono,48000,64000,(short)3500);
        Dialogue meter=new Dialogue(-42);meter.feed(mono,mono.length,0);meter.window();
        Project source=sample(),copy=meter.tighten(source);assertEquals(2,copy.cuts.size());assertEquals(2520,copy.total());
        assertEquals(5000,source.total());assertTrue(meter.level()>100);
    }
    @Test public void templates()throws Exception{
        for(int i=7;i<Title.styles.length;i++){
            Title t=new Title("abc",250,4500).preset(i).copy();assertEquals("abc",t.text);
            assertTrue(t.enter>0&&t.enter<Title.moves.length);assertEquals(4250,t.duration());
        }
    }
}
