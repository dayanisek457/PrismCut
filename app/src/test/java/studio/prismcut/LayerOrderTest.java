package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;

public class LayerOrderTest {
    Project p=new Project();
    Layer add(int track,long start,long duration){
        Project.Clip c=new Project.Clip();c.mime="image/jpeg";c.uri="file:///demo.jpg";c.out=c.length=duration;
        Layer l=new Layer(c,start);l.track=track;p.layers.add(l);return l;
    }
    @Test public void neighboursAndExtremes(){
        Layer a=add(0,0,5000),b=add(1,10,2000),c=add(2,30,3000);
        assertNull(LayerOrder.move(p,a,1,true));
        assertEquals(1,a.track);assertEquals(0,b.track);assertEquals(2,c.track);
        assertNull(LayerOrder.move(p,c,-2,true));
        assertEquals(0,c.track);assertEquals(1,b.track);assertEquals(2,a.track);
        assertEquals(30,c.at);assertEquals(3000,c.clip.duration());
        assertNotNull(LayerOrder.move(p,c,-1,true));
    }
    @Test public void sharedLaneAndLockedDestination(){
        Layer a=add(0,0,2000),later=add(0,2000,2000),b=add(1,0,3000);
        assertNull(LayerOrder.move(p,a,1,true));
        assertTrue(a.track>b.track);assertTrue(later.track<b.track);
        int old=a.track;p.tracks.locks.add(Tracks.video(b.track));
        assertNotNull(LayerOrder.move(p,a,-1,true));assertEquals(old,a.track);
        assertEquals(1,b.track);assertEquals(0,later.track);
    }
    @Test public void independentLensAndLegacyProject()throws Exception{
        Layer a=add(0,0,4000);p.append(a.clip);
        Lens m=a.clip.lens;m.preset(6);m.light=42;m.inverse=true;m.direction=35;m.blur=50;
        Project copy=Project.load(p.save());
        assertEquals(m.save().toString(),copy.layers.get(0).clip.lens.save().toString());
        assertFalse(copy.current().lens.active());
        org.json.JSONObject old=a.clip.json();old.remove("lens");
        assertFalse(new Project.Clip(old).lens.active());
        Lens snap=m.snapshot(true);m.preset(0);assertEquals(6,snap.shape);
    }
}
