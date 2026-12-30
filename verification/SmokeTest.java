package studio.prismcut;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import android.view.*;
import android.graphics.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w1280dp-h800dp-land-mdpi")
public class SmokeTest {
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void editingModes()throws Exception{
    Editor e=photo();e.home();
    e.prefs.edit().putBoolean("uiMotion",false).apply();
    String before=e.p.save();
    PreferencesPanel settings=new PreferencesPanel(e);settings.show();
    View body=settings.dialog.findViewById(android.R.id.content);
    measure(body,342,610);screen(body,"settings34");
    Assert.assertEquals(Workspace.BALANCED,e.workspace.mode);
    int liteHeight=0;
    for(int mode:new int[]{0,2,1}){
        control(settings.list,Workspace.names[mode]).performClick();
        measure(e.root,360,740);screen(e.root,"mode34-"+mode);
        Assert.assertEquals(mode,e.workspace.mode);
        Assert.assertEquals(mode,e.prefs.getInt("workspace",-1));
        Assert.assertEquals(before,e.p.save());Assert.assertTrue(e.undo.isEmpty());
        Assert.assertTrue(e.monitor.getHeight()>130);
        Assert.assertTrue(e.project.getWidth()>70);
        if(mode==0){
            liteHeight=e.monitor.getHeight();
            Assert.assertEquals(View.GONE,e.strip.getVisibility());
            Assert.assertTrue(control(e.transport,"Auto").getWidth()>42);
        }
        if(mode==1){
            Assert.assertEquals(5,e.tools.getChildCount());
            Assert.assertTrue(liteHeight-e.monitor.getHeight()>=30);
        }
        if(mode==2)Assert.assertNotNull(control(e.tools,"Trim"));
    }
    settings.close();
    QuickActions quick=new QuickActions(e);quick.show();
    View q=quick.dialog.findViewById(android.R.id.content);
    measure(q,360,414);screen(q,"auto34");
    for(int k:new int[]{1,2,0}){quick.select(k);measure(q,360,414);Assert.assertEquals(4,quick.body.getChildCount());}
    control(quick.body,"Slow zoom, Animate this photo").performClick();
    Assert.assertTrue(e.p.current().motion);e.history(e.undo,e.redo);Assert.assertFalse(e.p.current().motion);
    e.workspace.select(0);
    Editor again=Robolectric.buildActivity(Editor.class).create().get();
    Assert.assertEquals(Workspace.LITE,again.workspace.mode);
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void wideStudio()throws Exception{
    Editor e=photo();e.prefs.edit().putBoolean("uiMotion",false).apply();
    e.workspace.select(2);e.openClipTools();
    measure(e.root,1280,800);screen(e.root,"wide34");
    Assert.assertEquals(View.VISIBLE,e.workspace.rail.getVisibility());
    Assert.assertEquals(View.GONE,e.bottom.getVisibility());
    Assert.assertTrue(e.monitor.getWidth()>620);
    e.pro.open(0);control(e.workspace.dock,"Keys").performClick();
    Assert.assertEquals(8,e.page);Assert.assertEquals(1,e.pro.mode);
    e.workspace.select(1);Assert.assertEquals(View.GONE,e.workspace.rail.getVisibility());
    Assert.assertEquals(View.VISIBLE,e.bottom.getVisibility());
 }
 @Test @Config(sdk=34,qualifiers="w320dp-h640dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void narrowPicker()throws Exception{
    Editor e=photo();
    SubjectMap map=new SubjectMap();
    for(int y=70;y<170;y++)for(int x=80;x<160;x++)map.labels[y*257+x]=15;
    SmartSubject.picker(e,e.p.current(),Bitmap.createBitmap(257,257,Bitmap.Config.ARGB_8888),map,4,0);
    android.app.AlertDialog d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    View body=d.findViewById(android.R.id.content);
    measure(body,310,580);
    View image=control(body,"Select a subject in the original frame");
    Assert.assertTrue(image.getHeight()>130);
    Assert.assertFalse(d.getButton(-1).isEnabled());
    for(float x:new float[]{.5f,.1f,.5f}){
        MotionEvent tap=MotionEvent.obtain(0,0,MotionEvent.ACTION_UP,image.getWidth()*x,image.getHeight()*.5f,0);
        image.dispatchTouchEvent(tap);tap.recycle();
        Assert.assertEquals(x==.5f,d.getButton(-1).isEnabled());
    }
    screen(body,"tap34");d.getButton(-1).performClick();
    Assert.assertEquals(15,e.p.current().mask.seed.label());
    Assert.assertEquals(4,e.p.current().backdrop);
    Assert.assertEquals(1,e.undo.size());
 }
 @Test public void automationRespectsPriorEdits(){
    Editor e=photo();Project.Clip c=e.p.current();
    e.p.tracks.locks.add(Tracks.MAIN);QuickActions.motion(e);QuickActions.fades(e);
    Assert.assertFalse(c.motion);Assert.assertEquals(0,c.fade);
    e.p.tracks.locks.clear();c.transition=3;c.fade=200;
    e.p.cuts.get(0).zoom=150;
    QuickActions.motion(e);QuickActions.motion(e);
    Assert.assertEquals(1,e.undo.size());Assert.assertTrue(c.motion);
    QuickActions.fades(e);Assert.assertEquals(200,c.fade);Assert.assertEquals(3,c.transition);
    Assert.assertEquals(150,e.p.cuts.get(0).zoom);
    SmartSubject.apply(e,c,new SubjectMap.Region(15,.4f,.4f,.2f,2),4);
    Assert.assertEquals(3,c.subject);Assert.assertEquals(4,c.backdrop);
    e.history(e.undo,e.redo);Assert.assertEquals(0,e.p.current().subject);
 }
 static View control(View v,String name){
    if(name.contentEquals(String.valueOf(v.getContentDescription())))return v;
    if(v instanceof android.widget.TextView&&((android.widget.TextView)v).getText().toString().startsWith(name))return v;
    if(v instanceof ViewGroup){
        ViewGroup group=(ViewGroup)v;
        for(int i=0;i<group.getChildCount();i++){
            View found=control(group.getChildAt(i),name);
            if(found!=null)return found;
        }
    }
    return null;
 }
 static Editor photo(){
    Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
    Project.Clip video=e.p.current().copy();
    Project.Clip c=video.copy();c.mime="image/jpeg";c.name="Sunrise";c.in=1500;c.out=c.length=5500;
    e.p.append(c);e.p.append(video);e.p.seek(122000);e.refresh();e.openClipTools();return e;
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void photoControlsAndSelection()throws Exception{
    Editor e=photo();
    measure(e.root,360,740);screen(e.root,"photo33");
    Assert.assertEquals(View.VISIBLE,e.timeline.getVisibility());
    Assert.assertTrue(e.side.getHeight()<=e.sideScroll.getHeight());
    Assert.assertNull(control(e.side,"Nodes"));
    Project.Clip c=e.p.current();
    control(e.side,"Fit").performClick();Assert.assertTrue(e.undo.isEmpty());
    control(e.side,"Fill").performClick();Assert.assertTrue(c.fill);
    control(e.side,"Rotate 90 degrees").performClick();Assert.assertEquals(90,c.turn);
    Assert.assertEquals(122000,e.p.cursor);
    control(e.side,"Tools").performClick();measure(e.root,360,740);screen(e.root,"photoTools33");
    control(e.side,"Color").performClick();Assert.assertTrue(e.colorPage());e.bypass=true;
    e.gotoPage(4);Assert.assertFalse(e.bypass);Assert.assertFalse(e.colorPage());
    Assert.assertNotNull(control(e.side,"Duration"));
    Assert.assertEquals(View.GONE,e.dock.getVisibility());
    View stale=control(e.side,"Rotate 90 degrees");
    e.seek(124000);stale.performClick();
    Assert.assertEquals(90,c.turn);Assert.assertEquals(0,e.p.current().turn);
    Assert.assertNull(control(e.side,"Duration"));
    Assert.assertNotNull(control(e.side,"Edit video"));
 }
 @Test public void photoTimingUndoAndRipple()throws Exception{
    Editor e=photo();e.p.tracks.ripple=true;e.p.markers.add(125000L);e.persist();
    Project.Clip c=e.p.current();
    ClipPanel.duration(e,c);
    android.app.AlertDialog d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    d.getButton(-2).performClick();
    Assert.assertTrue(e.undo.isEmpty());Assert.assertEquals(4000,c.duration());
    ClipPanel.resize(e,c,1250);
    Assert.assertEquals(1500,c.in);Assert.assertEquals(2750,c.out);Assert.assertEquals(5500,c.length);
    Assert.assertEquals(121249,e.p.cursor);Assert.assertSame(c,e.p.current());
    Assert.assertTrue(e.p.markers.contains(122250L));Assert.assertEquals(1,e.undo.size());
    e.history(e.undo,e.redo);Assert.assertEquals(4000,e.p.current().duration());
    Assert.assertTrue(e.p.markers.contains(125000L));
    e.p.tracks.locks.add(Tracks.MAIN);ClipPanel.resize(e,e.p.current(),3000);
    Assert.assertEquals(4000,e.p.current().duration());Assert.assertTrue(e.undo.isEmpty());
    e.p.tracks.locks.clear();ClipPanel.resize(e,e.p.current(),8250);
    Project after=Project.load(e.p.save());Assert.assertEquals(9750,after.cuts.get(1).length);
    Assert.assertEquals(8250,after.cuts.get(1).duration());
 }
 @Test public void allToolsRemainReachable(){
    Editor e=photo();Navigator n=new Navigator(e);
    java.util.Set<String> visible=new java.util.HashSet<>();
    for(String section:Navigator.groups){
        control(n.tabs,section).performClick();
        for(Navigator.Route r:n.routes)if(control(n.list,r.name())!=null)visible.add(r.name());
    }
    Assert.assertEquals(27,visible.size());Assert.assertEquals(n.routes.size(),visible.size());
    n.search.setText("rotate");Assert.assertNotNull(control(n.list,"Photo"));
    n.search.setText("track lock");Assert.assertNotNull(control(n.list,"Track locks"));
    n.search.setText("");Assert.assertNotNull(control(n.list,"Settings"));n.dialog.dismiss();
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void overlayOrderMaskAndRelight()throws Exception{
    Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
    Layer a=new Layer(e.p.current(),0),b=new Layer(e.p.current(),0);b.track=1;
    e.p.layers.add(a);e.p.layers.add(b);e.editing=a;e.gotoPage(5);
    Looks.order(e,a,1);Assert.assertEquals(1,e.lane);
    measure(e.root,360,740);screen(e.root,"order31");
    CreativeHub hub=new CreativeHub(e,"Masks");hub.filter("circle");hub.shown.get(0).action.run();
    Assert.assertEquals(1,a.clip.lens.shape);Assert.assertFalse(e.p.current().lens.active());
    measure(e.root,360,740);screen(e.root,"mask31");
    int saves=e.undo.size();
    for(int action:new int[]{0,2,1}){
        MotionEvent ev=MotionEvent.obtain(10,20,action,action==0?60:110,75,0);
        e.monitor.dispatchTouchEvent(ev);ev.recycle();
    }
    Assert.assertTrue(a.clip.lens.x>50);Assert.assertEquals(saves+1,e.undo.size());
    LensPacks.apply(e,2,LensPacks.lights[0]::apply);
    Assert.assertEquals(48,a.clip.lens.light);
    for(boolean preview:new boolean[]{true,false}){
        var graph=Render.graph(e,e.p,false,preview);
        Assert.assertTrue(graph.sequences.get(0).editedMediaItems.get(0).effects.videoEffects.stream().anyMatch(f->f instanceof Lens));
    }
    Looks.open(e,3);measure(e.root,360,740);screen(e.root,"motion31");
    e.history(e.undo,e.redo);Assert.assertEquals(0,e.p.layers.get(0).clip.lens.light);
 }
 @Test public void exportWithoutPreviewCache()throws Exception{
    Editor e=Robolectric.buildActivity(Editor.class).create().get();
    Project p=new Project();
    Project.Clip pic=new Project.Clip();pic.mime="image/webp";pic.uri="file:///test.webp";pic.out=pic.length=4000;
    for(int i=0;i<3;i++)p.append(pic);
    java.io.File file=java.io.File.createTempFile("piper",".wav",e.getFilesDir());
    java.util.List<PhotoAudio.Input> inputs=new java.util.ArrayList<>();
    try{
       try(java.io.RandomAccessFile f=new java.io.RandomAccessFile(file,"rw")){
           new AudioLane.Writer(f,0,1100,0,1100).header(22050,1);
           byte[] bytes=new byte[48510];java.util.Arrays.fill(bytes,(byte)10);f.write(bytes);
       }
       Project.Clip sound=new Project.Clip();sound.uri=android.net.Uri.fromFile(file).toString();
       sound.name="Piper";sound.mime="audio/wav";sound.out=sound.length=1100;sound.pan=100;
       p.audio.add(new Bed(sound,4200));p.audio.add(new Bed(sound.copy(),13000));
       p=Project.load(p.save());
       Assert.assertTrue(PhotoAudio.supports(p));
       for(Bed b:p.audio)PhotoAudio.add(e,inputs,p,b.clip,b.at,0,100,false,()->false);
       Assert.assertEquals(1,inputs.size());
       long heard=0;
       for(int at=0;at<576000;at+=1024){
          float[] block=new float[2048];inputs.get(0).mix(block,at,Math.min(1024,576000-at));
          for(int i=0;i<1024;i++){
             Assert.assertEquals(0,block[i*2],0);
             if(block[i*2+1]!=0){Assert.assertTrue(at+i>=201600&&at+i<254400);heard++;}
          }
       }
       Assert.assertEquals(52800,heard);
       file.delete();
       try{PhotoAudio.add(e,inputs,p,sound,4200,0,100,false,()->false);Assert.fail();}
       catch(java.io.IOException expected){Assert.assertTrue(expected.getMessage().contains("Piper at 4200 ms"));}
    }finally{
       file.delete();
       for(PhotoAudio.Input input:inputs){input.file.close();input.temp.delete();}
    }
 }
 @Test public void photoNarrationExport()throws Exception{
    Editor e=Robolectric.buildActivity(Editor.class).create().get();
    Project p=new Project();
    Project.Clip c=new Project.Clip();c.mime="image/webp";c.uri="file:///test.webp";c.out=c.length=4000;
    for(int i=0;i<3;i++)p.append(c);
    Project.Clip song=new Project.Clip();song.aligned=new Project.Clip();song.mime="audio/wav";song.out=song.length=1100;
    p.audio.add(new Bed(song,4200));Assert.assertTrue(PhotoAudio.supports(p));
    var seq=Render.graph(e,p,false,false,Render.PICTURE_ONLY).sequences;
    Assert.assertEquals(1,seq.size());
    var items=seq.get(0).editedMediaItems;Assert.assertEquals(3,items.size());
    Assert.assertNotEquals(items.get(0).mediaItem.mediaId,items.get(1).mediaItem.mediaId);
    song.stem=1;Assert.assertTrue(PhotoAudio.supports(p));
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 public void selectStillAndReplace(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  Project.Clip still=e.p.current().copy();still.mime="image/jpeg";still.name="Photo";still.out=still.length=4000;
  e.p.append(still);e.p.seek(0);e.gotoPage(2);measure(e.root,360,740);
  Timeline tl=e.timeline;tl.updateLanes();
  for(int action:new int[]{0,1}){
    MotionEvent m=MotionEvent.obtain(100,120+action,action,tl.x(121000),tl.mainTop()+8,0);
    tl.onTouchEvent(m);m.recycle();
  }
  Assert.assertEquals(0,e.page);Assert.assertTrue(e.showInspector);Assert.assertEquals("Photo",e.p.current().name);
  Project.Clip incoming=still.copy();incoming.name="Replacement";incoming.out=incoming.length=2000;
  e.acceptTarget(incoming,3);Assert.assertEquals(2,e.p.cuts.size());Assert.assertEquals("Replacement",e.p.current().name);
  Assert.assertEquals(122000,e.p.total());e.history(e.undo,e.redo);Assert.assertEquals("Photo",e.p.current().name);
 }
 @Test public void stillEffectsAndSplitGraphs(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  Project.Clip c=e.p.current();c.mime="image/png";c.disabled=1;
  CreativeHub h=new CreativeHub(e,"Color");
  h.all.stream().filter(k->k.id.equals("Color/Monochrome")).findFirst().get().action.run();
  h.all.stream().filter(k->k.id.equals("Effects/"+Project.Clip.styles[3])).findFirst().get().action.run();
  Project.Clip song=new Project.Clip();song.uri="file:///take.wav";song.mime="audio/wav";song.length=song.out=3000;
  song.aligned=song.copy();song.aligned.length=song.aligned.out=e.p.total();e.p.audio.add(new Bed(song,1000));
  for(boolean preview:new boolean[]{true,false}){
    var graph=Render.graph(e,e.p,false,preview);
    var fx=graph.sequences.get(0).editedMediaItems.get(0).effects.videoEffects;
    Assert.assertTrue(fx.stream().anyMatch(x->x instanceof Grade));Assert.assertTrue(fx.stream().anyMatch(x->x instanceof Filters));
    var lane=graph.sequences.get(1).editedMediaItems;Assert.assertEquals(1,lane.size());
    Assert.assertEquals(120000000L,lane.get(0).durationUs);
  }
  Assert.assertEquals(1,Render.graph(e,e.p,false,false,Render.PICTURE_ONLY).sequences.size());
  Assert.assertEquals(1,Render.graph(e,e.p,false,false,4).sequences.size());
 }
 @Test public void recordModes(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  RecordPanel panel=new RecordPanel(e,1,true);
  panel.prompt.setChecked(true);Assert.assertEquals(View.VISIBLE,panel.script.getVisibility());
  panel.mic.setChecked(false);Assert.assertFalse(panel.prompt.isEnabled());Assert.assertFalse(panel.prompt.isChecked());
  Assert.assertTrue(panel.next.isEnabled());panel.camera.setChecked(false);Assert.assertFalse(panel.next.isEnabled());
  panel.mic.setChecked(true);Assert.assertTrue(panel.next.isEnabled());Assert.assertTrue(panel.prompt.isEnabled());
  panel.dialog.dismiss();
 }
 @Test public void ratioBeforeNextLayout(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  e.monitor.layout(0,0,320,240);e.p.shape=0;e.fit();int w=e.screen.getLayoutParams().width;
  e.screen.layout(0,0,w,e.screen.getLayoutParams().height);
  e.p.shape=1;e.fit();Assert.assertTrue(e.screen.getLayoutParams().width<w);
  e.p.shape=0;e.fit();Assert.assertEquals(w,e.screen.getLayoutParams().width);
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void addDestinations()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);e.p.bin.add(e.p.current().copy());e.p.seek(2000);
  AddMedia add=new AddMedia(e,false);add.draw(1);measure(add.body,360,360);screen(add.body,"add26");
  Assert.assertEquals(7,add.body.getChildCount());add.dialog.dismiss();
  e.acceptMedia(e.p.current().copy(),false,true);Assert.assertEquals(2,e.p.cuts.size());
  Stock s=new Stock(e,false);s.show();s.provider=1;s.imageType=2;s.controls();
  Assert.assertTrue(((android.widget.TextView)s.filters.getChildAt(1)).getText().toString().contains("Vectors"));
  s.provider=2;s.controls();Assert.assertEquals(2,s.filters.getChildCount());s.dialog.dismiss();
  Pexels.setup(e,()->{});org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().dismiss();
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void discoverMedia()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  Navigator nav=new Navigator(e);
  View body=nav.dialog.findViewById(android.R.id.content);
  measure(body,360,540);screen(body,"nav25");
  nav.search.setText("pexels");Assert.assertEquals(3,nav.list.getChildCount());nav.dialog.dismiss();
  Stock s=new Stock(e,false);s.show();s.list.removeAllViews();s.video=true;s.controls();
  Stock.Hit h=new Stock.Hit(new org.json.JSONObject("{user:{name:'Example video'},duration:13,video_files:[{width:1280,height:720,file_type:'video/mp4',link:'https://videos.pexels.com/demo'}]}"),true,true);
  s.cards(java.util.Arrays.asList(h,h,h),0,"Pexels",true);
  body=s.dialog.findViewById(android.R.id.content);measure(body,360,640);screen(body,"stock25");
  Assert.assertEquals(2,s.list.getChildCount());s.dialog.dismiss();
  Freesound sounds=new Freesound(e);sounds.show();sounds.list.removeAllViews();
  sounds.card(new Freesound.Sound("Rain on a window","Example","https://cdn.freesound.org/demo","",12.3));
  body=sounds.dialog.findViewById(android.R.id.content);measure(body,360,640);screen(body,"sound25");
  Assert.assertEquals(1,sounds.list.getChildCount());sounds.dialog.dismiss();
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void familyNamesInOwnFaces()throws Exception{
  String path=System.getProperty("prism.catalog");org.junit.Assume.assumeTrue(path!=null);
  java.io.File[] files=new java.io.File(path,"sample25").listFiles();
  org.junit.Assume.assumeTrue(files!=null&&files.length>=2);
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);e.type.add("Title preview",0);
  FontShelf f=new FontShelf(e,e.type.current());f.dir.mkdirs();
  java.nio.file.Files.copy(new java.io.File(path,"catalog16").toPath(),new java.io.File(f.dir,"index.json").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  f.show();e.io.submit(()->{}).get();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  f.all=new java.util.ArrayList<>();
  java.io.File cache=new java.io.File(e.getCacheDir(),"typeSamples");cache.mkdirs();
  for(java.io.File file:files){
   String name=file.getName().replace(".ttf","");
   java.nio.file.Files.copy(file.toPath(),new java.io.File(cache,file.getName()).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
   FontShelf.Family family=new FontShelf.Family(name,"Sample","",0,400);f.all.add(family);
   f.loadName(family);Assert.assertNotNull(f.faces.get(name));Assert.assertFalse(f.file(family).exists());
  }
  f.filter();View body=f.dialog.findViewById(android.R.id.content);measure(body,360,700);screen(body,"fonts25");
  android.widget.LinearLayout first=(android.widget.LinearLayout)f.adapter.getView(0,null,f.list);
  f.adapter.getView(1,first,f.list);
  Assert.assertSame(f.faces.get(f.all.get(1).name()),((android.widget.TextView)first.getChildAt(0)).getTypeface());
  f.dialog.dismiss();
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void swipeStackAndVisitHome()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  for(int n=0;n<6;n++){Layer layer=new Layer(e.p.current(),0);layer.track=n;e.p.layers.add(layer);}
  for(int n=0;n<4;n++)e.p.titles.add(new Title("Highlights",0,2000));
  e.refresh();measure(e.root,360,740);Timeline t=e.timeline;t.updateLanes();
  String saved=e.p.save();
  for(int a:new int[]{0,2,1}){
   MotionEvent event=MotionEvent.obtain(100,110,a,150,a==0?130:50,0);
   t.dispatchTouchEvent(event);event.recycle();
  }
  Assert.assertEquals(80,t.vertical,0.1);Assert.assertEquals(saved,e.p.save());
  e.gotoPage(7);measure(e.root,360,740);screen(e.root,"stack24");
  e.projects();View home=e.dashboard.dialog.findViewById(android.R.id.content);
  measure(home,360,700);screen(home,"home24");e.dashboard.dialog.dismiss();
  ProjectHome.queue.submit(()->{}).get();
  java.io.File[] files=ProjectHome.versions(e.dashboard.folder(e.key));
  Assert.assertEquals(4,Project.load(ProjectHome.read(files[0])).titles.size());
 }
 @Test public void revisionRotationAndRecovery()throws Exception{
  java.io.File dir=java.nio.file.Files.createTempDirectory("history").toFile();
  for(int i=0;i<152;i++)ProjectHome.append(dir,"project"+i,2000);
  ProjectHome.append(dir,"project151",3000);
  java.io.File[] versions=ProjectHome.versions(dir);
  Assert.assertEquals(150,versions.length);
  Assert.assertEquals("project2",ProjectHome.read(versions[149]));
  Assert.assertEquals("project151",ProjectHome.read(versions[0]));
  java.nio.file.Files.write(versions[0].toPath(),new byte[]{0});
  ProjectHome.append(dir,"new",3000);
  Assert.assertEquals("new",ProjectHome.read(ProjectHome.versions(dir)[0]));
  for(java.io.File file:dir.listFiles())file.delete();
  dir.delete();
 }
 @Test public void studioPacksPreserveTimingAndTrim()throws Exception{
  Project.Clip c=new Project.Clip();c.in=500;c.out=5000;
  c.keys.points.putAll(StudioPacks.punches(c,new java.util.TreeSet<>(java.util.Arrays.asList(0L,500L,510L,4400L,4870L))));
  Assert.assertEquals(8,c.keys.points.size());Assert.assertEquals(119,c.keys.points.get(650L)[0]);
  Assert.assertEquals(100,c.keys.points.get(4999L)[0]);
  Title dst=new Title("Keep",10,5020);dst.x=11;dst.hidden=true;
  for(int n=0;n<24;n++){
   Title badge=StudioPacks.badge(n,500,700);StudioPacks.copyStyle(badge,dst);
   Assert.assertEquals(badge.box,dst.box);Assert.assertTrue(dst.hidden);Assert.assertEquals(11,dst.x);
   Assert.assertEquals("Keep",dst.text);Assert.assertEquals(5020,dst.end);
  }
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void highlightMovesAcrossRepeatedWords()throws Exception{
  Project p=new Project();Project.Clip c=new Project.Clip();c.length=c.out=2000;c.uri="content://example/foo";c.mime="video/mp4";
  Cue line=new Cue(0,2000,"YES YES");
  line.words.add(new Cue(0,1000,"YES"));line.words.add(new Cue(1000,2000,"YES"));c.cues.add(line);p.append(c);
  p.caption=new Title();p.caption.highlight=Color.RED;p.caption.size=15;
  p=Project.load(p.save());Captions graph=new Captions(p,Cue.display(p));
  Bitmap bmp=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888);
  for(int n=0;n<2;n++){
   graph.onDraw(new Canvas(bmp),500000+n*1000000);int left=0,right=0;
   for(int y=0;y<360;y++)for(int x=0;x<640;x++){
    int color=bmp.getPixel(x,y);
    if(Color.red(color)>200&&Color.green(color)<50&&Color.alpha(color)>150){if(x<320)left++;else right++;}
   }
   Assert.assertTrue(n==0?left>right:right>left);
  }
 }
 static void tapRow(PreferencesPanel menu,String text){
  for(int i=0;i<menu.list.getChildCount();i++){
   View item=menu.list.getChildAt(i);
   if(item instanceof android.widget.LinearLayout row && row.getChildAt(0) instanceof android.widget.TextView title && title.getText().toString().equals(text)){
    Assert.assertTrue(row.performClick());return;
   }
  }
  Assert.fail(text);
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 public void settingsDestinations(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();
  String[] links={"Proxy manager","Mixer and routing","Caption style","HDR and bitrate"};
  int[] groups={2,5,5,4},pages={8,2,7,3};
  for(int i=0;i<links.length;i++){
   e.poolOpen=true;e.expanded=true;
   PreferencesPanel menu=new PreferencesPanel(e);menu.show();
   tapRow(menu,menu.names[groups[i]]);Assert.assertEquals(groups[i],menu.page);
   menu.back.performClick();Assert.assertEquals(0,menu.page);
   tapRow(menu,menu.names[groups[i]]);tapRow(menu,links[i]);
   Assert.assertFalse(menu.dialog.isShowing());Assert.assertEquals(pages[i],e.page);
   Assert.assertEquals(View.VISIBLE,e.sideScroll.getVisibility());
   if(i==0)Assert.assertEquals(3,e.pro.mode);
   if(i==1)Assert.assertEquals(3,e.panels[2]);
   if(i==2)Assert.assertTrue(e.type.captions);
   if(i==3)Assert.assertEquals(1,e.panels[3]);
  }
 }
 @Test public void voiceAndAgentChoices(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Director agent=new Director(e);Assert.assertEquals(32,agent.budget());
  agent.prefs.edit().putInt("budget",6).apply();Assert.assertEquals(128,agent.budget());
  e.audioRecorder.open();
  android.app.AlertDialog d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
  Assert.assertTrue(d.isShowing());d.dismiss();
  Project.Clip c=new Project.Clip();c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.media.speak("Check the selected voice",0);
  d=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
  Assert.assertEquals(5,d.getListView().getCount());Assert.assertNull(e.media.engine);d.dismiss();
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 public void stockAndTimeline() throws Exception {
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Assert.assertEquals("image/png",Editor.mediaType("Sample.PNG","application/octet-stream",false));
  Assert.assertEquals("image/webp",Editor.mediaType("sample.webp",null,false));
  Assert.assertEquals("video/mp4",Editor.mediaType("wrong.jpg","Video/MP4; extra",false));
  Assert.assertEquals("audio/wav",Editor.mediaType("take.wav",null,true));
  Stock s=new Stock(e,false);s.show();s.query.setText("Paris");s.search(1);s.filters.getChildAt(1).performClick();
  Assert.assertTrue(s.video);Assert.assertEquals(4,s.filters.getChildCount());s.dialog.dismiss();
  java.io.File photo=new java.io.File(e.getFilesDir(),"stock.jpg");
  try(java.io.OutputStream stream=new java.io.FileOutputStream(photo)){
    Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,90,stream);
  }
  Project.Clip c=e.read(android.net.Uri.fromFile(photo),false);
  Assert.assertTrue(c.still());e.acceptMedia(c,false);e.p.seek(1500);e.acceptMedia(c,true);
  Assert.assertEquals(1,e.p.layers.size());Assert.assertEquals(1500,e.p.layers.get(0).at);
  e.p.seek(2000);e.acceptMedia(c,false);Assert.assertEquals(3,e.p.cuts.size());Assert.assertEquals(8000,e.p.total());
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 public void settingsAndTabs(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.p.layers.add(new Layer(c,0));e.refresh();
  PreferencesPanel menu=new PreferencesPanel(e);menu.show();
  for(int id=0;id<10;id++){menu.display(id);Assert.assertTrue(menu.list.getChildCount()>0);}
  menu.display(1);menu.list.getChildAt(0).performClick();
  Assert.assertTrue(e.pro.snap);Assert.assertTrue(e.prefs.getBoolean("snap",false));menu.close();
  int[] counts={4,3,4,4,3,3};
  for(int page=0;page<6;page++)for(int k=0;k<counts[page];k++){
    e.panels[page]=k;e.gotoPage(page);Assert.assertTrue(e.side.getChildCount()>1);
    e.root.measure(View.MeasureSpec.makeMeasureSpec(360,1073741824),View.MeasureSpec.makeMeasureSpec(740,1073741824));
    e.root.layout(0,0,360,740);
  }
  new Director(e).open(true);Assert.assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
 }
 @Test @Config(sdk=34,qualifiers="w740dp-h360dp-land-mdpi")
 public void compactLandscape(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();
  for(int workspace:new int[]{0,2,1}){
   e.workspace.select(workspace);
   for(int page:new int[]{0,6,2,1,3,7,5,8,4,0}){
   e.gotoPage(page);e.inspector(false);
   e.root.measure(View.MeasureSpec.makeMeasureSpec(740,1073741824),View.MeasureSpec.makeMeasureSpec(360,1073741824));
   e.root.layout(0,0,740,360);
   Assert.assertTrue(e.monitor.getHeight()>130);
   if(page==0){Assert.assertTrue(e.timeline.getWidth()>300);Assert.assertTrue(e.compact.isShown()||e.compact.getVisibility()==0);}
   if(page==1)Assert.assertSame(e.side,e.dock.getParent());
   }
  }
 }
 @Test public void agentSheet()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  e.agent();Assert.assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
  android.widget.EditText key=new android.widget.EditText(e);key.setText("AQ.test-example-1234");
  Assert.assertEquals("AQ.test-example-1234",e.director.credential(key));
  key.setText("invalid\nexample-123");Assert.assertNull(e.director.credential(key));
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void phoneWorkspace()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Sunrise";c.uri="content://test";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();
  for(int page:new int[]{0,6,2,1,3,7,5,8,4}){
   e.gotoPage(page);
   for(int i=0;i<2;i++){
    e.root.measure(View.MeasureSpec.makeMeasureSpec(360,1073741824),View.MeasureSpec.makeMeasureSpec(740,1073741824));
    e.root.layout(0,0,360,740);e.fit();
   }
   Assert.assertTrue(e.monitor.getHeight()>100);
   Assert.assertTrue(e.project.getWidth()>40);
   if(page==0){
    Assert.assertEquals(5,e.tools.getChildCount());
    Assert.assertTrue(e.tools.getChildAt(0).getWidth()>=52);
   }
   if(Boolean.getBoolean("prism.screenshots")){
    Bitmap image=Bitmap.createBitmap(360,740,Bitmap.Config.ARGB_8888);e.root.draw(new Canvas(image));
    try(java.io.FileOutputStream out=new java.io.FileOutputStream("build/phone"+page+".png")){image.compress(Bitmap.CompressFormat.PNG,100,out);}
   }
  }
  e.home();Assert.assertEquals(0,e.page);Assert.assertFalse(e.showInspector);
  c.out=1000;e.placeOverlay(c,false);
  e.root.measure(View.MeasureSpec.makeMeasureSpec(360,1073741824),View.MeasureSpec.makeMeasureSpec(740,1073741824));e.root.layout(0,0,360,740);
  Timeline tl=e.timeline;
  for(int action:new int[]{0,2,1}){
    MotionEvent m=MotionEvent.obtain(100,110,action,tl.x(action==0?250:2250),52,0);tl.onTouchEvent(m);m.recycle();
  }
  Assert.assertEquals(2000,e.editing.at,2);e.history(e.undo,e.redo);Assert.assertEquals(0,e.p.layers.get(0).at);
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void googleFontsOffline()throws Exception{
  String path=System.getProperty("prism.catalog");
  org.junit.Assume.assumeTrue(path!=null);
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.type.add("Title preview",0);FontShelf shelf=new FontShelf(e,e.type.current());
  shelf.dir.mkdirs();java.io.File dir=new java.io.File(path);
  java.nio.file.Files.copy(new java.io.File(dir,"catalog16").toPath(),new java.io.File(shelf.dir,"index.json").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  java.nio.file.Files.copy(new java.io.File(dir,"live16.ttf").toPath(),new java.io.File(shelf.dir,"DM Sans.ttf").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  shelf.show();e.io.submit(()->{}).get();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  System.out.println("Catalog size "+shelf.all.size());Assert.assertTrue(shelf.all.size()>1500);
  shelf.query.setText("DM Sans");shelf.group="Saved";shelf.filter();Assert.assertEquals(1,shelf.results.size());
  shelf.preview(shelf.results.get(0));e.io.submit(()->{}).get();Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  Assert.assertTrue(shelf.apply.isEnabled());shelf.apply.performClick();
  Assert.assertTrue(Project.load(e.p.save()).titles.get(0).file.endsWith("/DM Sans.ttf"));
 }
 @Test @Config(sdk=34,qualifiers="w800dp-h1280dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void portrait()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Evening.mp4";c.uri="content://example/foo";c.length=c.out=12000;c.mime="video/mp4";e.p.append(c);
  e.p.seek(2000);e.p.tracks.locks.add("V2");e.placeOverlay(c,true);e.placeOverlay(c,false);
  Assert.assertEquals(1,e.p.cuts.size());Assert.assertEquals(2,e.p.layers.size());
  Assert.assertEquals(2,e.lane);Assert.assertEquals(2000,e.editing.at);
  for(int page:new int[]{0,1,2,3,4,5,6,7,8}){
   e.gotoPage(page);
   for(int i=0;i<2;i++){
    e.root.measure(View.MeasureSpec.makeMeasureSpec(800,1073741824),View.MeasureSpec.makeMeasureSpec(1280,1073741824));
    e.root.layout(0,0,800,1280);e.fit();
   }
   Assert.assertTrue(e.monitor.getHeight()>180);
   if(page!=0)Assert.assertTrue(e.sideScroll.getHeight()>165);
   if(Boolean.getBoolean("prism.screenshots")){
    Bitmap image=Bitmap.createBitmap(800,1280,Bitmap.Config.ARGB_8888);e.root.draw(new Canvas(image));
    try(java.io.FileOutputStream out=new java.io.FileOutputStream("build/portrait"+page+".png")){image.compress(Bitmap.CompressFormat.PNG,100,out);}
   }
  }
  Timeline tl=e.timeline;
  float px=tl.x(5000);tl.scaleAt(px,px,4);Assert.assertEquals(px,tl.x(5000),.1f);
  long time=e.p.cursor;float old=tl.scroll;
  for(int act:new int[]{0,2,1}){
   MotionEvent event=MotionEvent.obtain(10,30+act,act,act==0?400:510,90,0);
   tl.onTouchEvent(event);event.recycle();
  }
  Assert.assertEquals(time,e.p.cursor);Assert.assertEquals(old-110,tl.scroll,.1f);
 }
 static int gestures;
 static void exercise(View v){
  if(v instanceof Wheel||v instanceof Curves||v instanceof android.widget.SeekBar){
    View root=v.getRootView();
    for(int act:new int[]{0,2,2,1,0,2,3}){
      MotionEvent m=MotionEvent.obtain(100,120+act,act,v.getWidth()*(.4f+act*.19f),v.getHeight()*.7f,0);
      v.dispatchTouchEvent(m);m.recycle();
    }
    Assert.assertSame("Control detached while handling a gesture",root,v.getRootView());gestures++;
  }else if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;
   for(int i=0;i<group.getChildCount();i++)exercise(group.getChildAt(i));
  }
 }
 @Test public void grade(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();e.gotoPage(1);
  for(int j=0;j<4;j++){
   e.palette=j;e.inspector(true);e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));e.root.layout(0,0,1280,800);
   e.root.draw(new Canvas(Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)));
   gestures=0;exercise(e.dock);exercise(e.side);Assert.assertTrue(gestures>0);
   e.p.current().grade[0]=10;e.commitSlider();e.p.current().addNode();e.applyEdit();
  }
  for(int k:new int[]{0,2,3,4,5,6})e.gotoPage(k);
 }
 @Test public void textAndTimeline(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();e.gotoPage(7);e.type.add("Title\nLine two",0);Title title=e.type.current();title.enter=1;title.exit=2;e.sections.add("Position & typography");
  for(int j=0;j<4;j++){
   e.type.tab=j;e.inspector(true);e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));e.root.layout(0,0,1280,800);
   e.root.draw(new Canvas(Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)));
   if(j<3){gestures=0;exercise(e.side);Assert.assertTrue(gestures>0);}
  }
  Timeline tl=e.timeline;
  for(int a:new int[]{0,2,1}){
   MotionEvent event=MotionEvent.obtain(100,110,a,tl.x(a==0?1500:2500),55,0);
   tl.dispatchTouchEvent(event);event.recycle();
  }
  Assert.assertEquals(1000,title.start,2);Assert.assertEquals(3000,title.duration());
  e.history(e.undo,e.redo);Assert.assertEquals(0,e.type.current().start);
  e.type.captions=true;e.inspector(true);
  for(int k:new int[]{0,2,3,4,5,6,7})e.gotoPage(k);
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void renderedOverlay(){
  Project p=new Project();Title t=new Title("Hello\nÉté",500,3000).preset(5);p.titles.add(t);t.y=50;
  Captions graph=new Captions(p,java.util.Collections.emptyList());
  Bitmap b=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
  graph.onDraw(c,499000);Assert.assertEquals(0,b.getPixel(320,180));
  graph.onDraw(c,510000);Assert.assertTrue(Color.alpha(b.getPixel(320,180))>0);
  graph.onDraw(c,3000000);Assert.assertEquals(0,b.getPixel(320,180));
  graph.configure(new androidx.media3.common.util.Size(640,360));
  Assert.assertTrue(Color.alpha(graph.getBitmap(1000000).getPixel(320,180))>0);
  Assert.assertEquals(0,graph.getBitmap(3000000).getPixel(320,180));
  for(int i=0;i<Title.styles.length;i++)for(int j=0;j<Title.moves.length;j++){
   t.preset(i);t.enter=t.exit=j;t.animate=true;t.endSize=20;t.rotation=-12;
   Captions out=new Captions(p,java.util.Collections.emptyList());
   out.onDraw(c,760000);out.onDraw(c,2880000);
  }
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void tabletLayout()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Evening.mp4";c.uri="content://example/foo";c.length=c.out=12000;c.mime="video/mp4";e.p.append(c);
  e.p.name="Evening light";e.refresh();e.p.seek(2000);e.type.add("A summer evening",3);e.p.seek(3400);
  e.p.audio.add(new Bed(c.copy(),1000));e.trimAudio(e.p.audio.get(0),0);
  Assert.assertEquals(2,e.p.audio.size());Assert.assertEquals(3400,e.p.audio.get(1).at);
  Assert.assertEquals(2400,e.p.audio.get(1).clip.in);
  for(int page:new int[]{7,2,0}){
   e.gotoPage(page);
   for(int i=0;i<2;i++){
    e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));
    e.root.layout(0,0,1280,800);e.fit();
   }
   Assert.assertTrue(e.monitor.getHeight()>180);
   Bitmap image=Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888);
   e.root.draw(new Canvas(image));
   int bright=0;
   for(int y=4;y<40;y++)for(int x=470;x<810;x++)if(Color.red(image.getPixel(x,y))>150)bright++;
   Assert.assertTrue("Project name should be visible",bright>10);
   if(Boolean.getBoolean("prism.screenshots"))try(java.io.FileOutputStream out=new java.io.FileOutputStream("build/workspace"+page+".png")){
    image.compress(Bitmap.CompressFormat.PNG,100,out);
   }
  }
 }
 @Test public void precisionWorkspace(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.p.current().keys.insert(0);e.refresh();
  for(int mode=0;mode<3;mode++){
   e.pro.open(mode);e.pro.key=0;e.inspector(true);
   e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));
   e.root.layout(0,0,1280,800);e.root.draw(new Canvas(Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)));
   if(mode==1){gestures=0;exercise(e.side);Assert.assertEquals(6,gestures);}
  }
 }

 @Test public void dragDraftHandles(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  for(boolean curve:new boolean[]{true,false}){
   Handles h=new Handles(e,curve?new int[]{25,10,75,90}:Roto.DEFAULT.clone(),null,curve);
   h.layout(0,0,500,500);h.draw(new Canvas(Bitmap.createBitmap(500,500,Bitmap.Config.ARGB_8888)));
   for(int a:new int[]{0,2,1,0,2,3}){
    MotionEvent m=MotionEvent.obtain(0,5,a,a==2?250:h.x(0),a==2?250:h.y(0),0);
    h.dispatchTouchEvent(m);m.recycle();
   }
   Assert.assertEquals(-1,h.selected);Assert.assertEquals(curve?50:500,h.points[0]);
  }
 }

 @Test public void busGraphAndEditingControls()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Angle";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.p.studio.fx[4][1]=3;e.p.studio.fx[2][2]=-2;
  Project.Clip music=c.copy();music.mime="audio/mp4";music.bus=2;e.p.audio.add(new Bed(music,500));
  for(int target:new int[]{0,2,4}){
    Project q=Buses.isolate(e.p,target);
    androidx.media3.transformer.Composition graph=Render.graph(e,q,false,false,target);
    Assert.assertEquals(target==0?1:2,graph.sequences.size());
    Assert.assertEquals(target==0?0:1,graph.effects.audioProcessors.size());
  }
  e.refresh();e.page=2;e.inspector(true);
  Layer l=new Layer(c,0);l.custom=true;l.route.add(Routing.add(7,0));l.output=1;
  e.routing(l);e.root.measure(View.MeasureSpec.makeMeasureSpec(1280,1073741824),View.MeasureSpec.makeMeasureSpec(800,1073741824));e.root.layout(0,0,1280,800);
  e.root.draw(new Canvas(Bitmap.createBitmap(1280,800,Bitmap.Config.ARGB_8888)));
 }
 @Test public void repeatedGesturesCoalesceUntilLastRelease(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Test";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.refresh();e.gotoPage(1);e.palette=1;
  for(int base:new int[]{Project.CURVE,Project.RED,Project.GREEN,Project.BLUE}){
   e.curveBase=base;e.inspector(true);
   e.beginSlider();e.endSlider();Assert.assertTrue(e.ui.hasCallbacks(e.redraw));
   e.beginSlider();e.beginSlider();e.endSlider();Assert.assertFalse(e.ui.hasCallbacks(e.redraw));
   e.endSlider();Assert.assertTrue(e.ui.hasCallbacks(e.redraw));
  }
 }
 @Test public void manualPreviewWaitsForExplicitAction(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Manual";c.uri="content://example/foo";c.length=c.out=5000;c.mime="video/mp4";e.p.append(c);
  e.prefs.edit().putBoolean("manualGrade",true).apply();
  e.refresh();e.gotoPage(1);e.beginSlider();e.p.current().grade[0]=23;e.endSlider();
  Assert.assertFalse(e.ui.hasCallbacks(e.redraw));Assert.assertTrue(e.uiPending);
  Assert.assertEquals(View.VISIBLE,e.status.getVisibility());e.status.performClick();
  Assert.assertFalse(e.uiPending);
 }
 @Test public void lockedOrConflictingEditsRestoreWholeProject()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://test/1";c.mime="video/mp4";c.length=c.out=1500;
  e.p.append(c);e.p.append(c);e.p.select(0);e.p.tracks.ripple=true;
  e.p.layers.add(new Layer(c,700));e.p.markers.add(1900L);e.persist();Assert.assertEquals(700,e.p.layers.get(0).at);
  e.change(e.p::remove);Assert.assertEquals(2,e.p.cuts.size());Assert.assertTrue(e.p.markers.contains(1900L));
  e.p.tracks.locks.add("V2");e.persist();e.change(e.p::remove);Assert.assertEquals(1,e.p.cuts.size());
  Assert.assertEquals(700,e.p.layers.get(0).at);Assert.assertTrue(e.p.markers.contains(400L));
  e.history(e.undo,e.redo);Assert.assertEquals(2,e.p.cuts.size());Assert.assertTrue(e.p.markers.contains(1900L));
 }
 static void measure(View v,int w,int h){
  v.measure(View.MeasureSpec.makeMeasureSpec(w,1073741824),View.MeasureSpec.makeMeasureSpec(h,1073741824));v.layout(0,0,w,h);
 }
 static void shot(Editor e){
  Project.Clip c=new Project.Clip();c.name="Fixture";c.uri="content://example/foo";c.length=c.out=120000;c.mime="video/mp4";e.p.append(c);e.refresh();
 }
 static void screen(View v,String name)throws Exception{
  if(!Boolean.getBoolean("prism.screenshots"))return;
  Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
  try(java.io.FileOutputStream out=new java.io.FileOutputStream("build/"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,out);}
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void narrationVisibleAndDraggable()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);measure(e.root,360,740);
  Project.Clip song=new Project.Clip();song.mime="audio/wav";song.uri="file:///temp.wav";song.name="Piper · Narration";song.length=song.out=3000;
  e.expanded=true;e.poolOpen=true;
  e.insertAudio(song.copy(),0);e.insertAudio(song.copy(),116000);e.insertAudio(song,e.p.total()-1);
  Timeline tl=e.timeline;measure(e.root,360,740);tl.reveal(e.p.audio.get(2));
  Assert.assertTrue(e.p.audio.get(2).at==117000&&e.p.cursor==117000);
  Assert.assertEquals(2,e.panels[2]);Assert.assertEquals(2,e.audioLane);Assert.assertEquals(3,tl.rows());
  Assert.assertEquals(0,tl.firstLane());Assert.assertEquals(View.VISIBLE,tl.getVisibility());
  Assert.assertTrue(tl.x(117000)>=52&&tl.x(120000)-tl.x(117000)>65);
  screen(e.root,"voice22");
  Bitmap b=Bitmap.createBitmap(360,tl.getHeight(),Bitmap.Config.ARGB_8888);tl.draw(new Canvas(b));
  Assert.assertEquals(0xff16786d,b.getPixel((int)tl.x(118000),(int)tl.audioTop()+63));
  for(int a:new int[]{0,2,1}){
   MotionEvent event=MotionEvent.obtain(100,110,a,tl.x(a==0?118000:116000),tl.audioTop()+74,0);
   tl.dispatchTouchEvent(event);event.recycle();
  }
  Assert.assertEquals(115000,e.p.audio.get(2).at,2);
  Assert.assertEquals(117000,e.p.cursor);
  e.history(e.undo,e.redo);Assert.assertEquals(117000,e.p.audio.get(2).at);
  e.p.tracks.locks.add(Tracks.AUDIO);e.insertAudio(song,0);Assert.assertEquals(3,e.p.audio.size());
 }
 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 public void librarySearchSaveApply()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  CreativeHub h=new CreativeHub(e,"All");h.show();View body=h.dialog.findViewById(android.R.id.content);
  measure(body,360,700);screen(body,"library22");
  java.util.HashSet<String> ids=new java.util.HashSet<>();
  for(CreativeHub.Card item:h.all)Assert.assertTrue(item.id,ids.add(item.id));
  Assert.assertTrue(h.grid.getChildCount()>=4);Assert.assertEquals(495,ids.size());
  for(int i=2;i<CreativeHub.groups.length;i++){
    h.select(i);Assert.assertTrue(CreativeHub.groups[i],h.shown.size()>=12);
    for(CreativeHub.Card item:h.shown){
      Assert.assertEquals(CreativeHub.groups[i],item.group);Assert.assertNotNull(item.action);
    }
  }
  h.select(0);
  h.query.setText("díagonal-band");Assert.assertEquals("Diagonal band",h.shown.get(0).name);h.query.setText("");
  h.select(15);measure(body,360,700);screen(body,"libraryMasks31");h.select(0);
  h.query.setText("remove background");Assert.assertEquals(1,h.shown.size());
  h.favorite(h.shown.get(0));h.query.setText("");h.select(1);Assert.assertEquals("Background remover",h.shown.get(0).name);
  h.select(4);measure(body,360,700);screen(body,"templates22");
  for(int section:new int[]{7,8}){h.select(section);measure(body,360,700);screen(body,"motion"+section);}
  h.select(6);h.query.setText("plane");h.launch(h.shown.get(0));Assert.assertEquals("✈️",e.type.current().text);
  CreativeHub saved=new CreativeHub(e,"Saved");saved.filter("");Assert.assertEquals(1,saved.shown.size());
  CreativeHub fx=new CreativeHub(e,"Presets");fx.show();fx.query.setText("street");fx.launch(fx.shown.get(0));Assert.assertEquals(38,e.p.current().sharpen);
 }
 @Test @Config(sdk=34,qualifiers="w740dp-h360dp-land-mdpi")
 public void compactExtractAndUndo(){
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  Project.Clip c=e.p.current();e.insertAudio(c.copy(),0,c);measure(e.root,740,360);
  Assert.assertEquals(0,c.gain);Assert.assertEquals(1,e.p.audio.size());Assert.assertTrue(e.timeline.isShown()||e.compact.getVisibility()==View.VISIBLE);
  Assert.assertTrue(e.timeline.getWidth()>120);e.history(e.undo,e.redo);
  Assert.assertEquals(100,e.p.current().gain);Assert.assertTrue(e.p.audio.isEmpty());
 }

 @Test @Config(sdk=34,qualifiers="w360dp-h740dp-port-mdpi")
 public void overlayEditsAndCatalogRoundTrip()throws Exception{
  Editor e=Robolectric.buildActivity(Editor.class).create().get();shot(e);
  Layer layer=new Layer(e.p.current(),0);e.p.layers.add(layer);e.editing=layer;e.page=5;
  CreativeHub hub=new CreativeHub(e,"All");
  for(String id:new String[]{"Effects/Big pixels","Masks/Diagonal band","Lighting/Candle pool"}){
   hub.all.stream().filter(k->k.id.equals(id)).findFirst().get().action.run();
  }
  Project p=Project.load(e.p.save());
  Assert.assertEquals(0,p.current().pixel);
  Assert.assertEquals(46,p.layers.get(0).clip.pixel);
  Assert.assertEquals(4,p.layers.get(0).clip.lens.shape);
  Assert.assertEquals(63,p.layers.get(0).clip.lens.light);
  Assert.assertEquals(2,Render.graph(e,p,false,false).sequences.size());
  e.history(e.undo,e.redo);Assert.assertEquals(0,e.p.layers.get(0).clip.lens.light);
  e.history(e.redo,e.undo);Assert.assertEquals(63,e.p.layers.get(0).clip.lens.light);
 }
}
