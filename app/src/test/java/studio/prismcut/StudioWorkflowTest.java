package studio.prismcut;
import org.junit.Test;
import java.nio.*;
import static org.junit.Assert.*;
import static studio.prismcut.Project.*;

public class StudioWorkflowTest {
    static Clip shot(String name,long duration){
        Clip c=new Clip();c.name=name;c.uri="content://"+name;c.length=c.out=duration;c.mime="video/mp4";return c;
    }
    static Project project(){
        Project p=new Project();p.tracks.ripple=true;
        p.append(shot("a",1000));p.append(shot("b",1000));p.append(shot("c",1000));
        p.select(1);return p;
    }
    @Test public void rippleAcrossMediaAndMarkers()throws Exception{
        Project p=project();p.markers.add(1500L);p.markers.add(2200L);
        p.titles.add(new Title("A",500,2800));p.layers.add(new Layer(shot("over",300),2300));
        p.audio.add(new Bed(shot("sound",2800),100));Project old=Project.load(p.save());
        p.remove();p.tracks.reconcile(old,p);
        assertEquals(1300,p.layers.get(0).at);assertEquals(1800,p.titles.get(0).end);
        assertEquals(1,p.markers.size());assertTrue(p.markers.contains(1200L));
        assertEquals(2,p.audio.size());assertEquals(900,p.audio.get(0).clip.out);
        assertEquals(1000,p.audio.get(1).at);assertEquals(1900,p.audio.get(1).clip.in);
    }
    @Test public void lockedLanesStayPut()throws Exception{
        Project p=project();p.tracks.locks.add("V2");p.tracks.locks.add(Tracks.TEXT);
        p.layers.add(new Layer(shot("cross",1500),500));p.titles.add(new Title("x",1300,1450));
        Project old=Project.load(p.save());p.remove();p.tracks.reconcile(old,p);
        assertEquals(1300,p.titles.get(0).start);assertEquals(500,p.layers.get(0).at);
        p.layers.get(0).size=22;
        assertThrows(IllegalArgumentException.class,()->p.tracks.validate(old,p));
    }
    @Test public void lockPreventsDirectClipChanges()throws Exception{
        Project p=project();p.tracks.locks.add("V1");Project old=Project.load(p.save());
        p.current().speed=200;assertThrows(IllegalArgumentException.class,()->p.tracks.reconcile(old,p));
    }
    @Test public void overlayCrossingRejectsEdit()throws Exception{
        Project p=project();p.layers.add(new Layer(shot("cross",900),800));Project old=Project.load(p.save());
        p.remove();assertThrows(IllegalArgumentException.class,()->p.tracks.reconcile(old,p));
    }
    @Test public void trimFrontAndSplitInsert()throws Exception{
        Project p=project();p.markers.add(1600L);Project old=Project.load(p.save());p.seek(1400);assertTrue(p.cut(-1));
        p.tracks.reconcile(old,p);assertTrue(p.markers.contains(1200L));
        Project prior=Project.load(p.save());p.seek(1100);p.insert(shot("extra",500),false);p.tracks.reconcile(prior,p);
        assertTrue(p.markers.contains(1700L));
    }
    @Test public void insertOpensSpaceInBed()throws Exception{
        Project p=project();p.audio.add(new Bed(shot("sound",3000),0));Project old=Project.load(p.save());
        p.insert(shot("extra",500),false);p.tracks.reconcile(old,p);
        assertEquals(1000,p.audio.get(0).clip.out);assertEquals(1500,p.audio.get(1).at);
        assertEquals(1000,p.audio.get(1).clip.in);
    }
    @Test public void oldProjectsDefaultToFixed()throws Exception{
        Project p=project();org.json.JSONObject j=new org.json.JSONObject(p.save());j.remove("ripple");j.remove("locks");
        Project old=Project.load(j.toString());assertFalse(old.tracks.ripple);assertTrue(old.tracks.locks.isEmpty());
    }
    @Test public void sendMatrixHasNoFeedback()throws Exception{
        Project p=project();p.studio.sends[0][1]=50;p.studio.sends[1][0]=100;
        Submix mixer=new Submix(Project.load(p.save()).studio);
        ByteBuffer in=ByteBuffer.allocate(32),out=ByteBuffer.allocate(8);
        in.putFloat(0,.4f);in.putFloat(4,-.2f);mixer.process(in,out,8,true);
        assertEquals(.6f,out.getFloat(0),.0001f);assertEquals(-.3f,out.getFloat(4),.0001f);
        p.studio.mute=2;in.rewind();out.rewind();new Submix(p.studio).process(in,out,8,true);
        assertEquals(.4f,out.getFloat(0),.0001f);
    }
    @Test public void cropFollowsAndClamps(){
        assertArrayEquals(new int[]{200,100,0,0,100,0},Reframe.key(new float[]{0,.5f},2,1));
        assertEquals(-100,Reframe.key(new float[]{1,.5f},2,1)[1]);
        assertEquals(0,Reframe.pan(.5f,3));
    }
    @Test public void regionPrefersNearbySubject(){
        boolean[] m=new boolean[10000];
        for(int i=0;i<100;i++)m[1010+i/10*100+i%10]=true;
        for(int i=0;i<200;i++)m[7070+i/20*100+i%20]=true;
        float[] p=Reframe.region(m,100,new int[m.length],new float[]{.15f,.15f});
        assertEquals(.15f,p[0],.001f);assertNull(Reframe.region(m,100,new int[m.length],null));
    }
    @Test public void secondMaskAndGrowthPersist()throws Exception{
        Project p=project();Layer l=new Layer(shot("mask",900),0);p.layers.add(l);
        l.secondary.grow=-7;l.secondary.smooth=true;l.secondary.keys.put(0L,Roto.DEFAULT.clone());
        int[] end=Roto.DEFAULT.clone();end[0]+=128;l.secondary.keys.put(400L,end);
        Layer next=Project.load(p.save()).layers.get(0);
        assertEquals(-7,next.secondary.grow);assertEquals(270,next.secondary.at(100)[0]);assertTrue(next.roto.keys.isEmpty());
    }
    @Test public void expandNestedRange()throws Exception{
        Project child=project(),p=new Project();Clip c=shot("nest",3000);c.child="film3";c.in=500;c.out=2300;p.append(c);
        Project q=Sequence.expand(p,child);assertEquals(3,q.cuts.size());assertEquals(1800,q.total());
        assertEquals(500,q.cuts.get(0).in);assertEquals(300,q.cuts.get(2).out);assertEquals(1,p.cuts.size());
    }
    @Test public void tracksAreValidXml()throws Exception{
        Project p=project();p.layers.add(new Layer(shot("A&B",500),500));p.audio.add(new Bed(shot("audio",500),1200));
        String xml=Sequence.xml(p);assertTrue(xml.contains("A&amp;B"));assertFalse(xml.contains("content://"));
        org.w3c.dom.Document d=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new java.io.ByteArrayInputStream(xml.getBytes("UTF-8")));
        assertEquals(3,d.getElementsByTagName("track").getLength());assertEquals(5,d.getElementsByTagName("clipitem").getLength());
    }
    @Test public void monitorProfileStaysOutOfProject()throws Exception{
        Project p=project();p.response=Response.inverse(Response.reference);p.red=950;
        Project q=Project.load(p.save());assertNull(q.response);Response.restore(q,Response.profile(p));
        assertEquals(950,q.red);assertArrayEquals(p.response,q.response,.0001f);
        assertThrows(Exception.class,()->Response.restore(q,"[123,1000,1000,[]]"));assertEquals(950,q.red);
    }
    @Test public void exportNamesDoNotContainPaths(){
        Project p=project();p.name="a/b:c";assertEquals("02 - a_b_c.mp4",Deliver.label(p,2));
    }
    @Test public void initialPopulationKeepsLinkedTimes()throws Exception{
        Project p=project();p.markers.add(200L);p.layers.add(new Layer(shot("new",500),50));
        p.tracks.reconcile(new Project(),p);
        assertEquals(50,p.layers.get(0).at);assertTrue(p.markers.contains(200L));
    }
    @Test public void identicalCutsRespectSelectedOccurrence()throws Exception{
        Project p=new Project();p.tracks.ripple=true;
        for(int i=0;i<3;i++)p.append(shot("same",1000));
        p.select(1);p.markers.add(500L);p.markers.add(1500L);p.markers.add(2900L);
        Project old=Project.load(p.save());p.remove();p.tracks.reconcile(old,p);
        assertEquals(java.util.Arrays.asList(500L,1900L),new java.util.ArrayList<>(p.markers));
    }
}
