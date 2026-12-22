package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProjectTest {
    private static Project demo(){
        Project.Clip c=new Project.Clip(); c.name="One"; c.uri="content://example/1";c.mime="video/mp4";
        c.length=12000;c.in=1000;c.out=11000;
        Project p=new Project();p.bin.add(c);p.append(c);return p;
    }
    @Test public void splitUsesSourceTimeAndIsIndependent(){
        Project p=demo();p.current().speed=200;p.current().grade[0]=23;
        p.seek(1250);assertTrue(p.cut(0));assertEquals(5000,p.total());
        assertEquals(3500,p.current().in);assertEquals(3500,p.cuts.get(0).out);
        assertEquals(23,p.current().grade[0]);p.current().grade[0]=5;
        assertEquals(23,p.cuts.get(0).grade[0]);assertEquals(0,p.bin.get(0).grade[0]);
    }
    @Test public void trimAndBoundary(){
        Project p=demo();assertFalse(p.cut(0));p.seek(9970);assertFalse(p.cut(0));
        p.seek(3000);assertTrue(p.cut(-1));assertEquals(7000,p.total());assertEquals(0,p.cursor);
        p.seek(4500); assertTrue(p.cut(1));assertEquals(4500,p.total());assertEquals(8500,p.current().out);
    }
    @Test public void selectionAndReorder(){
        Project p=demo();p.seek(2000);p.cut(0);assertEquals(1,p.selected);
        p.move(-1);assertEquals(8000,p.current().duration());p.seek(8000);assertEquals(1,p.selected);
        p.seek(99999);assertEquals(p.total(),p.cursor);p.remove();p.remove();assertNull(p.current());assertEquals(0,p.total());
    }
    @Test public void roundTrip() throws Exception{
        Project p=demo();p.name="Pocket edit — été";p.music=p.bin.get(0).copy();p.musicStart=1300;
        p.seek(1000);p.cut(0);p.markers.add(840L);p.current().grade[14]=-33;p.current().title="Act II";
        Project loaded=Project.load(p.save());assertEquals(p.save(),loaded.save());assertEquals(1,loaded.selected);
        assertEquals(-33,loaded.current().grade[14]);assertEquals("Act II",loaded.current().title);
    }
    @Test public void splitKeepsTotalWithinOneMillisecond(){
        for(int speed=25;speed<=400;speed++){
            Project p=demo();p.current().speed=speed;long length=p.total();
            p.seek(length/2);assertTrue(p.cut(0));assertTrue(Math.abs(length-p.total())<=1);
            assertEquals(p.cuts.get(0).out,p.cuts.get(1).in);
        }
    }
    @Test public void frameShapes(){
        Project p=demo();p.resolution=1080;assertEquals(1920,p.width());assertEquals(1080,p.height());
        p.shape=1;assertEquals(1920,p.height());assertEquals(1080,p.width());p.shape=2;assertEquals(p.width(),p.height());
    }

    @Test public void serialGradesSurviveSplitAndBypass() throws Exception{
        Project p=demo();Project.Clip c=p.current();c.grade[0]=22;c.addNode();
        c.grade[1]=31;c.addNode();c.grade[3]=16;c.disabled=4;
        c.selectNode(1);c.removeNode();assertEquals(2,c.disabled);
        p.seek(500);p.cut(0);assertEquals(16,p.current().grade[3]);
        p.current().grade[3]=0;assertEquals(16,p.cuts.get(0).grade[3]);
        Project restored=Project.load(p.save());assertEquals(2,restored.current().nodes.size());
        assertEquals(22,restored.current().nodes.get(0)[0]);
    }

    @Test public void insertAtPlayheadAndReplace(){
        Project p=demo();p.seek(4500);Project.Clip src=p.bin.get(0).copy();src.in=2500;src.out=3500;
        p.insert(src,false);assertEquals(3,p.cuts.size());assertEquals(4500,p.cursor);
        assertEquals(11000,p.total());assertEquals(5500,p.cuts.get(2).in);
        p.insert(p.bin.get(0),true);assertEquals(20000,p.total());assertEquals(1,p.selected);
    }
    @Test public void deliveryAndSecondarySettings() throws Exception{
        Project p=demo();p.codec=1;p.mbps=20;p.fps=24;p.current().grade[Project.WIDTH]=37;
        p.current().grade[Project.CURVE]=11;p.current().grade[Project.WINDOW]=-1;
        Project copy=Project.load(p.save());assertEquals(20,copy.mbps);assertEquals(24,copy.fps);
        assertEquals(1,copy.codec);assertArrayEquals(p.current().grade,copy.current().grade);
    }
    @Test public void twoShotsShareOverlayTrack(){
        Project p=demo();Layer a=new Layer(p.current(),0),b=new Layer(p.current(),0);
        assertTrue(p.place(a,7000));assertEquals(10000,a.end());
        assertTrue(p.place(b,1000));assertEquals(7000,b.end());
        assertFalse(p.place(a,2000));assertEquals(7000,a.at);
        assertEquals(b,p.layers.get(0));
    }
    @Test public void opacityAndMotion(){
        Layer l=new Layer(demo().current(),1000);l.motion=true;l.x=-100;l.endX=100;l.fade=500;
        assertEquals(0,l.frame(6000)[0],.001);
        assertEquals(.5,l.frame(1250)[3],.001);
        assertEquals(0,l.frame(11000)[3],.001);
    }
    @Test public void layersAndEffectsPersist() throws Exception{
        Project p=demo();p.current().glow=27;p.current().soundFade=600;
        Layer l=new Layer(p.current(),0);p.place(l,500);l.endSize=80;l.motion=true;
        Project q=Project.load(p.save());assertTrue(q.layered());assertEquals(80,q.layers.get(0).endSize);
        assertEquals(27,q.current().glow);assertEquals(600,q.current().soundFade);
        assertEquals(p.save(),q.save());
    }
    @Test public void keysInterpolateAndMove()throws Exception{
        Project p=demo();Layer l=new Layer(p.current(),1000);p.place(l,1000);
        l.motion=true;l.x=-100;l.endX=80;l.interpolation=1;l.addKey(2000);
        assertEquals(-60,l.keys.get(2000L)[0]);
        l.keys.get(2000L)[0]=100;
        assertEquals(0,l.frame(2000)[0],.001);
        assertEquals(1,l.frame(3000)[0],.001);
        l.interpolation=2;assertEquals(-1,l.frame(2999)[0],.001);
        p.place(l,500);Layer copy=Project.load(p.save()).layers.get(0);
        assertEquals(1,copy.frame(2500)[0],.001);assertEquals(2,copy.interpolation);
    }
    @Test public void oldClipLoadsWithNeutralProcessing() throws Exception{
        org.json.JSONObject j=demo().current().json();j.remove("strip");
        org.json.JSONArray g=new org.json.JSONArray();for(int i=0;i<28;i++)g.put(i);
        j.put("nodes",new org.json.JSONArray().put(g));
        Project.Clip c=new Project.Clip(j);
        assertEquals(27,c.grade[27]);assertArrayEquals(new int[5],c.strip);
        for(int i=28;i<c.grade.length;i++)assertEquals(0,c.grade[i]);
        c.strip[0]=6;c.grade[Project.SAT_MIN]=35;
        Project.Clip other=c.copy();other.strip[0]=0;
        assertEquals(6,c.strip[0]);assertEquals(35,other.grade[Project.SAT_MIN]);
    }
    @Test public void flashIsIgnoredButHardCutDetected(){
        SceneScan s=new SceneScan(.39f);
        int[] dark={0,0},white={0xffffff,0xffffff};
        int[][] frames={dark,dark,white,dark,dark,white,white,white};
        for(int i=0;i<frames.length;i++)s.sample(i*150,frames[i]);
        assertEquals(java.util.Collections.singletonList(750L),s.points);
    }
    @Test public void sceneReviewRespectsInAndSpeed(){
        Project p=demo();p.current().speed=200;
        java.util.List<Long> cuts=java.util.Arrays.asList(3000L,7000L);
        SceneScan.apply(p,cuts,false);assertTrue(p.markers.contains(1000L));assertTrue(p.markers.contains(3000L));
        SceneScan.apply(p,cuts,true);assertEquals(5000,p.total());assertEquals(3,p.cuts.size());
        assertEquals(3000,p.cuts.get(1).in);assertEquals(7000,p.cuts.get(1).out);
    }
    @Test public void compressorPreservesStereoBalance(){
        ChannelStrip processor=new ChannelStrip(48000,2,new int[]{0,0,0,20,3});
        float[] x={0,0};
        for(int i=0;i<12000;i++){x[0]=.8f;x[1]=.4f;processor.process(x);}
        assertEquals(.168,x[0],.002);assertEquals(x[0],2*x[1],.0001);
    }
    @Test public void eqBoostsMidBandAndLeavesSilentChannelSilent(){
        ChannelStrip processor=new ChannelStrip(48000,2,new int[]{0,6,0,0,0});
        float[] x={0,0};double sum=0;
        for(int i=0;i<4800;i++){
            x[0]=(float)(.1*Math.sin(i*Math.PI/20));processor.process(x);
            if(i>=2400)sum+=x[0]*x[0];
        }
        assertEquals(.141,Math.sqrt(sum/2400),.002);assertEquals(0,x[1],.00001);
    }
    @Test public void concurrentTracksPersist()throws Exception{
        Project p=demo();Layer a=new Layer(p.current(),0),b=new Layer(p.current(),0);
        b.track=1;b.keyMode=3;b.edge=75;
        assertTrue(p.place(a,0));assertTrue(p.place(b,0));
        assertEquals(b,p.layerAt(3000,1));assertEquals(a,p.layerAt(3000));
        p.audio.add(new Bed(p.current().copy(),700));
        p.audio.add(new Bed(p.current().copy(),900));
        Project q=Project.load(p.save());
        assertEquals(1,q.highest());assertEquals(3,q.layerAt(0,1).keyMode);
        assertEquals(900,q.audio.get(1).at);assertEquals(p.save(),q.save());
    }
    @Test public void rampPreservesSplits()throws Exception{
        for(int end:new int[]{25,80,150,400}){
            Project p=demo();Project.Clip c=p.current();c.endRate=end;c.rampIn=c.in;c.rampOut=c.out;
            long time=p.total();Ramp r=new Ramp(c);
            for(long t=0;t<time;t+=83)assertEquals(t,r.duration(c.in,c.sourceAt(t)),3);
            p.seek(time/2);assertTrue(p.cut(0));assertEquals(time,p.total(),1);
            assertEquals(p.total(),Project.load(p.save()).total());
        }
    }
    @Test public void lutChannelsAndMix()throws Exception{
        String data="LUT_3D_SIZE 2\n0 0 0\n0 0 1\n0 1 0\n0 1 1\n1 0 0\n1 0 1\n1 1 0\n1 1 1\n";
        int[] pixels=Cube.parse(new java.io.StringReader(data));
        assertEquals(0xff0000ff,pixels[4]);assertEquals(0xffff0000,pixels[1]);
        java.io.File file=java.io.File.createTempFile("test",".rgb");
        try{Cube.store(pixels,file);assertEquals(0xffff0000,Cube.load(file,0)[4]);
            assertArrayEquals(pixels,Cube.load(file,100));}finally{file.delete();}
    }
    @Test(expected=java.io.IOException.class) public void rejectIncompleteLut()throws Exception{
        Cube.parse(new java.io.StringReader("LUT_3D_SIZE 33\n0 0 0"));
    }
    @Test public void flowFollowsTranslation(){
        int[] a=new int[128*128],b=a.clone();java.util.Random r=new java.util.Random(124);
        for(int i=0;i<a.length;i++)a[i]=r.nextInt(256);
        for(int y=3;y<128;y++)for(int x=0;x<124;x++)b[y*128+x]=a[(y-3)*128+x+4];
        Motion m=new Motion();m.update(a,b,2);assertEquals(-4,m.x,0);assertEquals(3,m.y,0);
        Motion shake=new Motion();shake.update(a,b,1);assertEquals(-3.4,shake.x,.001);assertEquals(2.55,shake.y,.001);
        shake.update(b,new int[b.length],1);assertEquals(0,shake.x,0);
    }
    @Test public void captionTimingSurvivesSplit()throws Exception{
        Project p=demo();p.current().speed=200;p.current().cues.add(new Cue(1500,3500,"Bonjour"));
        assertTrue(Cue.srt(p).contains("00:00:00,250 --> 00:00:01,250"));
        p.seek(750);assertTrue(p.cut(0));
        java.util.List<Cue> lines=Cue.timeline(Project.load(p.save()));
        assertEquals(2,lines.size());assertEquals(750,lines.get(0).to);
        assertEquals(750,lines.get(1).from);assertEquals(1250,lines.get(1).to);
    }
    @Test public void wordGapsStartNewCaptions()throws Exception{
        java.util.List<Cue> lines=new java.util.ArrayList<>();
        Cue.collect(lines,"{'result':[{'word':'one','start':0,'end':0.4},{'word':'two','start':0.5,'end':0.9},{'word':'three','start':1.8,'end':2.2}]}",2300);
        assertEquals(2,lines.size());assertEquals("one two",lines.get(0).text);
        assertEquals(4100,lines.get(1).from);
    }
    @Test public void layerPassesPersist()throws Exception{
        Project p=demo();p.current().voice=68;p.current().flow=true;p.burn=false;p.hdr=true;
        Layer l=new Layer(p.current(),0);p.place(l,0);l.rotation=35;
        l.passes.add(new int[]{1,0,20,0,0,50,45,3,1});
        Project q=Project.load(p.save());assertTrue(q.hdr);assertFalse(q.burn);
        assertTrue(q.current().flow);assertEquals(68,q.current().voice);
        assertEquals(35,q.layers.get(0).rotation);
        assertArrayEquals(l.passes.get(0),q.layers.get(0).passes.get(0));
    }
    @Test public void sideChannelSuppressed(){
        float[] frame={.5f,-.5f};new Focus(48000,100).process(frame);
        assertEquals(0,frame[0],.0001);assertEquals(0,frame[1],.0001);
        frame=new float[]{.5f,-.5f};new Focus(48000,0).process(frame);
        assertEquals(.5,frame[0],.0001);
    }
    @Test public void patchDoesNotCopyMaskedPixels(){
        int[] pixels=new int[64*64];java.util.Arrays.fill(pixels,0xff123456);
        for(int y=26;y<42;y++)for(int x=20;x<40;x++)pixels[y*64+x]=0xffff0000;
        PatchFill.apply(pixels,64,64,20,26,40,42);
        for(int color:pixels)assertEquals(0xff123456,color);
    }
    @Test public void speechTransformMatchesToneAndRoundTrips(){
        float[] x=new float[512],y=new float[512];
        for(int i=0;i<512;i++)x[i]=(float)Math.cos(2*Math.PI*17*i/512);
        float[] original=x.clone();
        SpeechNet.fft(x,y,false);
        assertEquals(256,x[17],.001);assertEquals(256,x[495],.001);
        SpeechNet.fft(x,y,true);assertArrayEquals(original,x,.00001f);
    }
    @Test public void branchAndOutputKeepSeparateSettings()throws Exception{
        Project p=demo();Layer l=new Layer(p.current(),0);p.layers.add(l);
        l.mode=3;l.mix=42;l.passes.add(NodePass.create(4));l.branch.add(NodePass.create(2));l.post.add(NodePass.create(5));
        Layer copy=Project.load(p.save()).layers.get(0);
        assertEquals(3,copy.mode);assertEquals(42,copy.mix);
        assertArrayEquals(l.passes.get(0),copy.passes.get(0));
        assertArrayEquals(l.branch.get(0),copy.branch.get(0));
        assertArrayEquals(l.post.get(0),copy.post.get(0));
        copy.branch.get(0)[2]=75;assertEquals(40,l.branch.get(0)[2]);
    }
    @Test public void localEffectsFollowShotCopies()throws Exception{
        Project p=demo();Project.Clip c=p.current();c.ai=c.repair=true;c.rx=-31;c.ey=33;c.rw=27;c.stem=2;
        Project.Clip d=Project.load(p.save()).current();
        assertTrue(d.ai&&d.repair);assertEquals(-31,d.rx);assertEquals(33,d.ey);
        assertEquals(27,d.rw);assertEquals(2,d.stem);
        assertFalse(p.bin.get(0).ai);
    }
    @Test public void hdrTrimIsOptInAndPersistent()throws Exception{
        Project p=demo();assertFalse(p.master);p.hdr=p.master=true;p.peak=100;p.ev=-100;p.chroma=85;p.knee=62;
        Project q=Project.load(p.save());assertTrue(q.master&&q.hdr);
        assertEquals(100,q.peak);assertEquals(-100,q.ev);assertEquals(85,q.chroma);assertEquals(62,q.knee);
    }
}
