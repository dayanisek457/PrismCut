package studio.prismcut;
import org.junit.Test;
import org.json.*;
import java.util.*;
import java.nio.FloatBuffer;
import static org.junit.Assert.*;
import static studio.prismcut.SubjectMap.*;

public class SmartToolsTest {
    static void square(SubjectMap map,int x,int y,int side,int id){
        for(int r=y;r<y+side;r++)Arrays.fill(map.labels,r*N+x,r*N+x+side,id);
    }
    @Test public void pickSmallerPersonAndFollow(){
        SubjectMap map=new SubjectMap();
        square(map,40,40,20,15);
        square(map,130,50,80,15);
        assertTrue(map.select(-1,null,-1).x()>.5);
        assertNull(map.select(-1,null,N*100+100));
        Region picked=map.select(-1,null,N*50+50);
        assertEquals(15,picked.label());
        assertEquals(50f/N,picked.x(),.001);
        Arrays.fill(map.labels,0);
        square(map,53,42,18,15);
        square(map,130,50,80,15);
        square(map,40,40,10,8);
        Region next=map.select(15,picked,-1);
        assertEquals(62f/N,next.x(),.001);
        Arrays.fill(map.coverage,(byte)120);
        map.isolate(next);
        assertEquals(120,map.coverage[50*N+53]);
        assertEquals(120,map.coverage[50*N+52]);
        assertEquals(0,map.coverage[50*N+51]);
        assertEquals(0,map.coverage[60*N+132]);
        map.isolate(null);
        assertArrayEquals(new byte[PIX],map.coverage);
    }
    @Test public void smallManualSelectionSurvivesFirstFrame(){
        SubjectMap map=new SubjectMap();
        square(map,0,0,8,7);
        assertNull(map.select(-1,null,-1));
        Region seed=map.select(-1,null,0);
        assertNotNull(seed);assertEquals(seed,map.select(7,seed,-1));
        assertNull(map.select(15,seed,-1));
    }
    @Test public void logitsAndThreshold(){
        FloatBuffer scores=FloatBuffer.allocate(PIX*21);
        scores.put(15,1);scores.put(21+15,2);scores.put(21+7,4);
        SubjectMap map=new SubjectMap();
        map.read(scores,-1,50);assertEquals(15,map.labels[0]);assertEquals(7,map.labels[1]);
        map.read(scores,15,50);assertEquals(15,map.labels[0]);assertEquals(0,map.labels[1]);
        assertEquals(192,map.coverage[0]&255);assertEquals(0,map.coverage[1]&255);
        map.read(scores,15,70);assertEquals(0,map.labels[0]);
    }
    @Test public void allSubjectCategoriesHaveControls(){
        for(int i=1;i<=20;i++){
            int mode=SmartSubject.index(i);
            assertTrue(mode>=3);assertEquals(i,Cutout.classes[mode]);assertFalse(Cutout.names[mode].isEmpty());
        }
        assertEquals(-1,SmartSubject.index(0));
    }
    @Test public void maskSurvivesSaveAndSplit()throws Exception{
        Project p=new Project();
        Project.Clip c=StudioWorkflowTest.shot("person",2000);
        c.subject=3;c.backdrop=6;c.mask.seed=new Region(15,.2f,.3f,.04f,9);
        c.mask.feather=36;c.mask.amount=62;c.mask.inverse=true;
        p.append(c);p.seek(1000);assertTrue(p.cut(0));
        Project copy=Project.load(p.save());
        for(Project.Clip shot:copy.cuts){
            assertEquals(6,shot.backdrop);assertTrue(shot.mask.inverse);
            assertEquals(62,shot.mask.amount);assertEquals(36,shot.mask.feather);
            assertEquals(new Region(15,.2f,.3f,.04f,0),shot.mask.seed);
        }
        copy.current().mask.reset();assertNotNull(copy.cuts.get(0).mask.seed);
        JSONObject old=c.json();old.remove("subjectMask");old.put("backdrop",3);
        Project.Clip legacy=new Project.Clip(old);assertEquals(100,legacy.mask.amount);assertNull(legacy.mask.seed);
        assertThrows(JSONException.class,()->new SubjectMask().read(new JSONObject().put("amount",101)));
        assertThrows(JSONException.class,()->new SubjectMask().read(c.mask.json().put("label",21)));
    }
    @Test public void reframeHoldsStillAndAvoidsPansAcrossGaps(){
        TreeMap<Long,int[]> raw=new TreeMap<>();
        int[] x={0,1,1,1,16,30,140};
        for(int i=0;i<x.length;i++)raw.put(i*250L,new int[]{150,x[i],0,0,100,0});
        raw.put(2400L,new int[]{150,150,0,0,100,0});
        Keys keys=new Keys();keys.easing=1;keys.points.putAll(Reframe.smooth(raw));
        assertEquals(0,keys.at(460)[1],.001);
        assertTrue(keys.at(1050)[1]>3);
        assertEquals(keys.at(1250)[1],keys.at(1498)[1],.001);
        assertEquals(140,keys.at(2260)[1],.001);
        assertEquals(150,keys.at(2400)[1],.001);
        assertEquals(1,raw.get(250L)[1]);
    }
    @Test public void framingKeepsEdgesInsideCanvas(){
        for(float x:new float[]{0,.12f,.5f,.85f,1}){
            Region r=new Region(15,x,.5f,.05f,1);
            int[] k=Reframe.crop(r,16f/9,9f/16);
            assertEquals(317,k[0]);assertTrue(Math.abs(k[1])<=217);assertEquals(0,k[2]);
            assertEquals(Math.signum(.5f-x),Math.signum(k[1]),.001);
        }
    }
    @Test public void batchSkipsManualFramingGradesAndFades(){
        Project.Clip c=StudioWorkflowTest.shot("still",2000);c.mime="image/jpeg";
        assertTrue(QuickActions.available(c));assertTrue(QuickActions.ungraded(c));assertEquals(250,QuickActions.fade(c));
        c.fill=true;assertFalse(QuickActions.available(c));c.fill=false;
        c.keys.insert(1500);assertFalse(QuickActions.available(c));
        c.grade[1]=5;assertFalse(QuickActions.ungraded(c));
        c.fade=80;assertEquals(0,QuickActions.fade(c));
    }
}
