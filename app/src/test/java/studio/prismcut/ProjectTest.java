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
    @Test public void speechRestoresGainAndPolarity(){
        float[] x={.2f,.05f,-.2f,-.05f};
        float[][] y={{-400,0,400,0},{0,500,0,-500}};
        Speakers.align(x,y,4);
        for(int i=0;i<4;i++)assertEquals(x[i],y[0][i]+y[1][i],.0001);
        assertEquals(44,Speakers.header(16000).length);
    }
    @Test public void speechOverlapTracksPermutation(){
        float[][] a=new float[2][Speakers.OVER];
        a[0][5]=.5f;a[1][17]=.3f;
        assertTrue(Speakers.swap(a,new float[][]{a[1],a[0]}));assertFalse(Speakers.swap(a,a));
    }
    @Test public void graphSkipsOrphansAndBypassesAndReusesSurfaces()throws Exception{
        Project p=demo();Layer l=new Layer(p.current(),0);p.layers.add(l);l.custom=true;
        l.route.add(Routing.add(4,0));l.route.add(Routing.add(3,1));
        l.route.add(Routing.add(5,1));l.route.add(Routing.add(6,2));l.route.get(3)[10]=3;
        l.route.add(Routing.add(4,4));l.route.add(Routing.add(6,5));l.route.get(5)[10]=1;
        l.route.add(Routing.add(5,6));l.output=6;
        Layer other=Project.load(p.save()).layers.get(0);
        assertTrue(other.custom);Routing r=new Routing(other);
        assertEquals(7,r.steps.size());assertEquals(4,r.buffers);
        for(Routing.Step s:r.steps){assertNotEquals(s.dest,s.a);if(s.node[0]==6)assertNotEquals(s.dest,s.b);}
        other.route.get(2)[1]=1;assertEquals(5,new Routing(other).steps.size());
        Routing.remove(other,0);assertEquals(5,other.output);assertEquals(0,other.route.get(4)[10]);
        assertEquals(4,new Routing(other).steps.size());
    }
    @Test(expected=IllegalArgumentException.class) public void graphRejectsFeedback(){
        Layer l=new Layer(demo().current(),0);l.route.add(Routing.add(0,1));l.output=1;new Routing(l);
    }
    @Test public void staticMetadataAndTemporaryMonitor()throws Exception{
        Project p=demo();p.monitor=p.patches=p.metadata=true;p.red=870;p.cll=867;p.fall=312;
        p.current().gan=true;p.current().stability=63;
        Project q=Project.load(p.save());assertTrue(q.metadata);assertFalse(q.monitor||q.patches);
        assertEquals(1000,q.red);assertTrue(q.current().gan);assertEquals(63,q.current().stability);
        java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(Mastering.boxes(q.p3,q.nits,q.black,q.cll,q.fall));
        assertEquals(44,b.capacity());assertEquals(10000000,b.getInt(24));
        assertEquals(867,b.getShort(40));assertEquals(312,b.getShort(42));
    }
    @Test(expected=java.io.IOException.class) public void rejectImpossibleLightLevel()throws Exception{
        Mastering.boxes(false,1000,10,250,450);
    }
    @Test public void tabletCaptureFitsEsrganBudget(){
        assertArrayEquals(new int[]{1280,720},Limits.capture(3840,2160,true));
        assertArrayEquals(new int[]{720,1280},Limits.capture(2160,3840,true));
        assertArrayEquals(new int[]{960,960},Limits.capture(2250,2250,true));
        assertArrayEquals(new int[]{900,508},Limits.capture(900,508,true));
        int[] panel=Limits.capture(3200,2120,true);assertTrue(panel[0]*panel[1]<=921600);
    }
    @Test public void stripPngDecodesOddRows()throws Exception{
        int[] line=new int[171];
        java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
        try(StripPng png=new StripPng(data,167,323)){
            for(int y=0;y<323;y++){
                for(int x=0;x<167;x++)line[x+4]=(x*239+y*9013)*71237;
                png.write(line,4);
            }
        }
        java.io.DataInputStream file=new java.io.DataInputStream(new java.io.ByteArrayInputStream(data.toByteArray()));
        assertEquals(0x89504e470d0a1a0aL,file.readLong());
        java.io.ByteArrayOutputStream packed=new java.io.ByteArrayOutputStream();
        while(file.available()>0){
            int n=file.readInt();byte[] part=new byte[n+4];file.readFully(part);
            java.util.zip.CRC32 crc=new java.util.zip.CRC32();crc.update(part);
            assertEquals((int)crc.getValue(),file.readInt());
            if(java.nio.ByteBuffer.wrap(part).getInt()==0x49444154)packed.write(part,4,n);
        }
        java.io.InputStream stream=new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(packed.toByteArray()));
        for(int y=0;y<323;y++){
            assertEquals(0,stream.read());
            for(int x=0;x<167;x++)
                assertEquals(0xffffff&((x*239+y*9013)*71237),(stream.read()<<16)|(stream.read()<<8)|stream.read());
        }
        assertEquals(-1,stream.read());
    }
    @Test public void patchNearAllEdges(){
        int[] image=new int[24*24];java.util.Arrays.fill(image,0xff443322);
        for(int x:new int[]{3,17})for(int y:new int[]{3,17}){
            image[y*24+x]=0xff880077;PatchFill.apply(image,24,24,x,y,x+4,y+4);
            assertEquals(0xff443322,image[y*24+x]);
        }
    }
    @Test public void titlesRoundTripAndLegacyDefaults()throws Exception{
        Project p=demo();Title t=new Title("Hello\nÉté ✈️",150,4000).preset(2);
        t.animate=true;t.endSize=20;t.file="/test/face.ttf";t.upper=true;t.exit=5;t.rotation=-18;t.ink=0xff87a2bc;
        p.titles.add(t);p.caption.preset(4);p.current().motion=true;p.current().flipY=true;p.current().transition=1;
        Project q=Project.load(p.save());assertEquals(p.save(),q.save());
        q.titles.get(0).x=70;assertEquals(50,t.x);
        org.json.JSONObject j=new org.json.JSONObject(p.save());j.remove("titles");j.remove("caption");
        Project legacy=Project.load(j.toString());assertFalse(legacy.hasTitles());assertEquals(85,legacy.caption.y);
    }
    @Test public void textTimingAndClamping(){
        Project p=demo();Title t=new Title("Cut",100,500);p.titles.add(t);
        assertFalse(t.visible(99));assertTrue(t.visible(100));assertFalse(t.visible(500));
        assertEquals(.5,t.phase(200,false),.0001);assertEquals(.5,t.phase(400,true),.0001);
        assertEquals(.5,t.fraction(300),.0001);
        t.move(9999,10000);assertEquals(9600,t.start);assertEquals(10000,t.end);
        t.move(-500,200);assertEquals(0,t.start);assertEquals(200,t.end);
        t.hidden=true;assertFalse(p.hasTitles());
    }
    @Test public void importedSubtitlesCrossShotsAndFollowSpeed(){
        Project p=demo();p.seek(5000);p.cut(0);p.current().speed=200;
        String raw="\ufeff1\r\n00:00:04,000 --> 00:00:06,500\r\nUn\r\nDeux\r\n\r\n2\r\n00:00:06.750 --> 00:00:08.000\r\nTrois";
        assertEquals(2,Cue.importSrt(p,raw));assertEquals(3,Cue.timeline(p).size());
        assertEquals(4000,Cue.timeline(p).get(0).from);assertEquals(6500,Cue.timeline(p).get(1).to);
        assertEquals(7500,Cue.timeline(p).get(2).to);assertEquals("Un\nDeux",Cue.timeline(p).get(0).text);
        assertTrue(Cue.srt(p).contains("00:00:06,750 --> 00:00:07,500"));
        assertEquals(0,Cue.importSrt(p,"missing timecode"));
    }
    @Test public void cameraMotionAndDimensions(){
        Project p=demo();Project.Clip c=p.current();c.motion=true;c.endZoom=200;c.endPanX=60;c.endPanY=-80;
        assertArrayEquals(new float[]{1,0,0},c.camera(0),.0001f);
        assertArrayEquals(new float[]{1.5f,.3f,.4f},c.camera(5000000),.0001f);
        c.speed=200;assertEquals(2,c.camera(5000000)[0],.0001);
        p.resolution=1080;p.shape=3;assertEquals(1350,p.height());p.shape=4;assertEquals(1440,p.width());
        p.shape=5;assertEquals(1620,p.width());
    }
    @Test public void highlightsRespectBoundaries(){
        Project p=demo();Highlights scan=new Highlights();
        for(int i=1000;i<11000;i+=250)scan.sample(i,new int[]{0xffaabbcc,0xff444444});
        Project result=scan.reel(p,java.util.List.of(4000L,8500L),5);
        assertEquals(4,result.cuts.size());assertEquals(8000,result.total());
        long end=1000;for(Project.Clip c:result.cuts){
            assertTrue(c.in>=end);assertTrue(c.out<=11000);
            assertFalse(c.in<4000&&c.out>4000);assertFalse(c.in<8500&&c.out>8500);end=c.out;
        }
        assertEquals(10000,p.total());
    }
    @Test public void precisionTrims(){
        Project p=demo();p.seek(3000);p.cut(0);p.seek(6000);p.cut(0);p.select(1);
        assertTrue(EditOps.trim(p,0,500));assertEquals(4500,p.current().in);
        assertTrue(EditOps.trim(p,1,100));assertEquals(7100,p.cuts.get(2).in);
        assertTrue(EditOps.trim(p,2,100));assertEquals(4100,p.cuts.get(0).out);
        assertEquals(10000,p.total());String state=p.save();assertFalse(EditOps.trim(p,2,-9000));assertEquals(state,p.save());
    }
    @Test public void joinAndDissolve()throws Exception{
        Project p=demo();p.seek(5000);p.cut(0);p.select(0);
        assertTrue(EditOps.join(p));assertEquals(10000,p.total());
        p.append(p.current());p.select(0);assertTrue(EditOps.dissolve(p,500));
        Layer bridge=Project.load(p.save()).layers.get(0);assertTrue(bridge.bridge);
        assertEquals(.5f,bridge.frame(10250)[3],.001f);assertEquals(20000,p.total());
    }
    @Test public void interiorKeysKeepSourceTime()throws Exception{
        Project p=demo();Keys k=p.current().keys;k.insert(1000);k.insert(9000)[0]=200;
        assertEquals(150,p.current().pose(4000000)[0],.001);
        k.easing=2;assertEquals(100,k.at(6000)[0],.001);
        k.easing=1;p.seek(2000);p.cut(0);
        Project loaded=Project.load(p.save());assertEquals(150,loaded.current().pose(2000000)[0],.001);
        assertEquals(200,loaded.current().pose(9000000)[0],.001);
    }
    @Test public void beatDetectionAndCut(){
        EditOps.Beats b=new EditOps.Beats();short[] pulse=new short[16000];
        for(int i=0;i<320;i++)pulse[i+8000]=15000;
        b.feed(pulse,pulse.length,0);b.feed(pulse,pulse.length,0);
        assertEquals(java.util.List.of(500L,1500L),new java.util.ArrayList<>(b.points));
        Project p=demo();p.music=p.current().copy();p.append(p.current());
        Project q=EditOps.montage(p,b.points);assertEquals(1500,q.total());assertEquals(0,q.current().gain);
    }
    @Test public void duckAndSelects()throws Exception{
        Project p=demo();p.duck=80;p.musicStart=500;p.current().cues.add(new Cue(2000,3000,"Hi"));
        Duck d=new Duck(Project.load(p.save()));assertEquals(.2,d.gain(600),.001);assertEquals(1,d.gain(2100),.001);
        Project q=EditOps.selects(p,new boolean[]{true});assertEquals(1000,q.total());assertEquals(10000,p.total());
    }
    @Test public void edlTiming(){
        Project p=demo();p.fps=24;p.seek(5500);p.cut(0);
        String s=EditOps.edl(p);assertTrue(s.contains("00:00:06:12"));assertTrue(s.contains("00:00:05:12"));
        assertTrue(s.contains("002  AX000001"));assertTrue(s.contains("00:00:10:00"));
    }

    @Test public void angleCutMaintainsClock(){
        Project p=demo();p.seek(2400);Project.Clip b=p.current().copy();b.uri="second";
        p.studio.sync.put(b.uri,2100L);assertFalse(Studio.switchTo(p,b));assertEquals(1,p.cuts.size());
        p.studio.sync.put(b.uri,600L);assertTrue(Studio.switchTo(p,b));
        assertEquals(3000,p.current().in);assertEquals(10000,p.total());assertEquals(2,p.cuts.size());
    }
    @Test public void easingHasIndependentTimeAxis(){
        assertEquals(.5f,Studio.bezier(.5f,new int[]{20,0,80,100}),.001);
        assertTrue(Studio.bezier(.5f,new int[]{80,0,100,20})<.2f);
    }
    @Test public void groupOrdering(){
        Project p=demo();p.current().bus=1;p.studio.levels[1]=80;p.studio.master=50;
        assertEquals(40,p.studio.gain(p.current(),100));p.studio.solo=1;assertEquals(0,p.studio.gain(p.current(),100));
        p.studio.solo=2;p.studio.mute=2;assertEquals(0,p.studio.gain(p.current(),100));
    }
    @Test public void snapshotAndRoto()throws Exception{
        Project p=demo();Layer l=new Layer(p.current(),0);p.layers.add(l);
        l.roto.keys.put(0L,Roto.DEFAULT.clone());int[] end=Roto.DEFAULT.clone();end[0]=450;l.roto.keys.put(2000L,end);
        p.current().keys.handles[0]=61;p.studio.sync.put("other",120L);p.studio.levels[2]=81;
        byte[] key=new byte[32],data=Exchange.pack(p,key);Project q=Exchange.unpack(data,key);
        assertEquals(350,q.layers.get(0).roto.at(1000)[0]);assertEquals(61,q.current().keys.handles[0]);
        assertEquals(120L,(long)q.studio.sync.get("other"));assertEquals(81,q.studio.levels[2]);
        data[36]^=1;try{Exchange.unpack(data,key);fail();}catch(java.io.IOException expected){}
    }
    @Test public void xmlHasTrimmedFramePositions()throws Exception{
        Project p=demo();p.current().name="A & B <1>";p.fps=25;
        String s=Exchange.xml(p);assertTrue(s.contains("A &amp; B &lt;1&gt;"));assertTrue(s.contains("<end>250</end><in>25</in><out>275</out>"));
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new java.io.ByteArrayInputStream(s.getBytes("UTF-8")));
    }
    @Test public void neutralPatch(){
        assertArrayEquals(new int[]{800,1000,1000},Studio.balance(100,80,80));
        try{Studio.balance(100,0,80);fail();}catch(IllegalArgumentException expected){}
    }

    @Test public void imageMergePrunesUnusedBranch()throws Exception{
        Layer l=new Layer(demo().current(),0);
        l.route.add(Routing.add(1,0));int[] merge=Routing.add(Routing.MERGE,0);
        merge[Routing.B]=1;l.route.add(merge);l.output=2;
        assertEquals(2,new Routing(l).steps.size());l.plates.put(merge,"content://still");
        Layer copy=new Layer(l.json());assertEquals(1,new Routing(copy).steps.size());
        Routing.remove(copy,0);assertEquals("content://still",copy.plates.get(copy.route.get(0)));
        Routing.remove(copy,0);assertTrue(copy.plates.isEmpty());
    }
    @Test public void stereoMatrix(){
        assertEquals(3f,MatrixAudio.map(1,1,3,false),0);
        assertEquals(2f,MatrixAudio.map(4,1,3,true),0);
        assertEquals(0f,MatrixAudio.map(5,3,3,false),0);
    }

    @Test public void liveSwitchesKeepDurationAndAssignment(){
        Project p=demo();p.current().bus=2;Project.Clip a=p.current().copy(),b=a.copy();b.uri="other";b.bus=0;
        p.studio.sync.put("other",400L);
        java.util.TreeMap<Long,Integer> cuts=new java.util.TreeMap<>();
        cuts.put(1250L,1);cuts.put(2000L,0);cuts.put(5000L,1);
        assertTrue(Live.conform(p,cuts,new Project.Clip[]{a,b}));
        assertEquals(4,p.cuts.size());assertEquals(10000,p.total());
        assertEquals(1650,p.cuts.get(1).in);assertEquals(3000,p.cuts.get(2).in);
        assertEquals(2,p.cuts.get(3).bus);
    }
    @Test public void maskFlowFollowsTranslation(){
        int[] a=new int[16384],b=a.clone();java.util.Random r=new java.util.Random(27);
        for(int i=0;i<a.length;i++)a[i]=r.nextInt(256);
        for(int y=4;y<128;y++)for(int x=0;x<125;x++)b[y*128+x+3]=a[(y-4)*128+x];
        int[] shape=Follow.advance(a,b,Roto.DEFAULT);
        assertNotNull(shape);assertEquals(274,shape[0]);assertEquals(281,shape[1]);
        assertNull(Follow.advance(new int[16384],b,Roto.DEFAULT));
    }
    @Test public void processOnlySelectedAudio()throws Exception{
        Project p=demo();p.studio.master=45;p.studio.mute=1;p.studio.fx[0][2]=-4;
        Project q=Buses.isolate(p,0);assertEquals(100,q.studio.master);assertEquals(0,q.studio.mute);
        assertEquals(-4,q.studio.fx[0][2]);assertEquals(1,q.studio.solo);assertEquals(1,p.studio.mute);
        assertEquals(45,Buses.isolate(p,4).studio.master);
        try{Buses.isolate(p,3);fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void xmlRoundTripWithRepeatedSource()throws Exception{
        Project p=demo();p.fps=25;p.bin.get(0).name=p.current().name="A & B.mp4";
        p.seek(3200);p.cut(0);Project q=Conform.read(Exchange.xml(p),p);
        assertEquals(25,q.fps);assertEquals(10000,q.total());assertEquals(4200,q.cuts.get(1).in);
        assertEquals(1,q.bin.size());assertEquals("A & B.mp4",q.current().name);
    }
    @Test public void xmlRejectsAmbiguousAndUnsafeInputs()throws Exception{
        Project p=demo();String xml=Exchange.xml(p);Project.Clip other=p.current().copy();other.uri="different";p.bin.add(other);
        try{Conform.read(xml,p);fail();}catch(java.io.IOException expected){}
        p.bin.remove(1);
        for(String invalid:new String[]{xml.replace("<start>0","<start>1"),xml.replace("FALSE","TRUE"),"<!DOCTYPE xmeml SYSTEM 'external'>"+xml}){
            try{Conform.read(invalid,p);fail();}catch(java.io.IOException expected){}
        }
    }
    @Test public void pqResponseIsBounded(){
        assertArrayEquals(new float[]{.01f,.0203f,.04f,.1f},Response.inverse(Response.reference),.00001f);
        float[] fit=Response.inverse(new float[]{0,90,195,390,950});
        assertTrue(fit[0]>.01f);assertEquals(.1f,fit[3],.00001f);
        try{Response.inverse(new float[]{0,100,Float.NaN,400,1000});fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void nodeAnimationSurvivesPersistenceAndDeletion()throws Exception{
        Layer l=new Layer(demo().current(),0);int[] node=Routing.add(7,0);l.route.add(node);
        Anim a=new Anim();l.animation.put(node,a);a.keys.put(0L,node.clone());node[3]=90;a.keys.put(3000L,node.clone());
        Layer copy=new Layer(l.json());int[] v=copy.route.get(0);
        assertEquals(45,Anim.sample(v,copy.animation.get(v),1500)[3]);
        assertEquals(90,Anim.sample(v,copy.animation.get(v),4200)[3]);
        Routing.remove(copy,0);assertTrue(copy.animation.isEmpty());
    }
    @Test public void cameraSyncRejectsAmbiguousSignals(){
        double[] a=new double[900],b=new double[1100];java.util.Random r=new java.util.Random(43);
        for(int i=0;i<a.length;i++){a[i]=r.nextDouble()*4;b[i+81]=a[i]*.7+3;}
        assertEquals(81,Sync.lag(a,b));assertEquals(-81,Sync.lag(b,a));
        assertEquals(Integer.MIN_VALUE,Sync.lag(new double[900],b));
        for(int i=0;i<900;i++)a[i]=i%30;
        assertEquals(Integer.MIN_VALUE,Sync.lag(a,a));
    }
    @Test public void shapeChangesWithLocalMotion()throws Exception{
        int[] a=new int[16384],b=a.clone();java.util.Random r=new java.util.Random(12);
        for(int i=0;i<a.length;i++)a[i]=r.nextInt(256);
        for(int y=0;y<128;y++)for(int x=0;x<124;x++)b[y*128+x+(x>80?4:1)]=a[y*128+x];
        int[] p=Follow.deform(a,b,Roto.DEFAULT);assertNotNull(p);assertTrue(p[4]-p[0]>500);
        Roto original=new Roto(),copy=new Roto();original.deform=true;copy.read(original.json());assertTrue(copy.deform);
    }
    @Test public void movieMergePersists()throws Exception{
        Layer l=new Layer(demo().current(),0);int[] m=Routing.add(Routing.MERGE,0);l.route.add(m);l.output=1;
        String id=Plate.encode("content://example/video",600,2000);l.plates.put(m,id);
        Layer copy=new Layer(l.json());assertEquals(id,copy.plates.get(copy.route.get(0)));
        assertEquals(1999L,Plate.position(600,2000,3100));assertEquals(1200L,Plate.position(600,2000,600));
    }
    @Test public void audioPairsDoNotCross()throws Exception{
        Project p=demo();p.studio.liveMix=true;assertTrue(Project.load(p.save()).studio.liveMix);
        java.nio.ByteBuffer src=java.nio.ByteBuffer.allocate(4).putShort((short)3000).putShort((short)-6000);
        java.nio.ByteBuffer pairs=java.nio.ByteBuffer.allocate(16);
        src.flip();new Submix(2).process(src,pairs,2,false);
        assertEquals(3000,pairs.getShort(8));assertEquals(0,pairs.getShort(0));assertEquals(0,pairs.getShort(12));
        pairs.putShort(4,(short)1200);java.nio.ByteBuffer out=java.nio.ByteBuffer.allocate(4);
        Submix sum=new Submix(p.studio);sum.resetStrips(48000);pairs.flip();sum.process(pairs,out,8,false);
        assertEquals(4200,out.getShort(0));assertEquals(-6000,out.getShort(2));
        p.audio.add(new Bed(p.current().copy(),1000));assertFalse(Submix.supported(p));
    }
    @Test public void premiereReadOnlyCut()throws Exception{
        String xml="<PremiereData><Sequence/><VideoClipTrackItem ObjectID='1'><TrackItem><End>254016000000</End></TrackItem><SubClip ObjectRef='2'/></VideoClipTrackItem><SubClip ObjectID='2'><Clip ObjectRef='3'/></SubClip><VideoClip ObjectID='3'><Clip><InPoint>508032000000</InPoint><Source ObjectRef='4'/></Clip></VideoClip><VideoMediaSource ObjectID='4'><Media ObjectURef='abc'/></VideoMediaSource><Media ObjectUID='abc'><FilePath>/folder/One</FilePath></Media></PremiereData>";
        java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
        try(java.util.zip.GZIPOutputStream gzip=new java.util.zip.GZIPOutputStream(data)){gzip.write(xml.getBytes("UTF-8"));}
        Project edit=new NativeEdit().load(data.toByteArray(),demo());
        assertEquals(2000,edit.current().in);assertEquals(1000,edit.total());
    }
    @Test public void resolveReadOnlyCut()throws Exception{
        String xml="<Sm2SequenceContainer><VideoTrackVec><ListMgt::Sm2TiVideoClip><Name>One</Name><Start>86400</Start><In>25</In><Duration>75</Duration></ListMgt::Sm2TiVideoClip></VideoTrackVec></Sm2SequenceContainer>";
        java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
        try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(data)){
            zip.putNextEntry(new java.util.zip.ZipEntry("SeqContainer/one.xml"));zip.write(xml.getBytes("UTF-8"));zip.closeEntry();
        }
        Project p=demo();p.fps=25;Project edit=new NativeEdit().load(data.toByteArray(),p);
        assertEquals(1000,edit.current().in);assertEquals(3000,edit.total());
    }
    @Test public void boundedNativeReader()throws Exception{
        try{NativeEdit.read(new java.io.ByteArrayInputStream(new byte[101]),100);fail();}catch(java.io.IOException expected){}
        try{NativeEdit.parse("<!DOCTYPE x><x/>".getBytes("UTF-8"));fail();}catch(java.io.IOException expected){}
    }
    @Test public void meterReport(){
        assertTrue(Response.report(new float[]{0,105,203,400,900}).contains("10.0%"));
        try{Response.report(new float[]{1,2,Float.NaN,4,5});fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void creativeLooksAndEdgesSurviveReload()throws Exception{
        Project p=demo();
        for(int i=0;i<Project.Clip.transitions.length;i++){
            Project.Clip c=p.current();c.transition=i;c.fade=200;
            c.style=i%Project.Clip.styles.length;c.intensity=63;
            Project.Clip restored=Project.load(p.save()).current();
            assertEquals(i,restored.transition);assertEquals(200,restored.fade);
            assertEquals(c.style,restored.style);assertEquals(63,restored.intensity);
        }
    }
    @Test public void liveFontCatalogSearch()throws Exception{
        String raw="""
        {"familyMetadataList":[{"family":"Sample","category":"Display","subsets":["latin"],"fonts":{"400i":{},"700":{}}}]}
        """;
        FontShelf.Family item=FontShelf.parse(raw).get(0);
        assertTrue(item.matches("LATIN sam display"));assertFalse(item.matches("serif"));assertEquals(700,item.weight());
        String url="https://fonts.gstatic.com/s/sample/test.ttf";
        assertEquals(url,FontShelf.source("src: url("+url+") format('truetype');"));
        try{FontShelf.source("url(https://example.com/s/file.ttf)");fail();}catch(java.io.IOException expected){}
    }
}
