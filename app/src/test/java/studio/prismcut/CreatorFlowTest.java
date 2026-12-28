package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.atomic.*;
import java.util.zip.*;
import org.json.*;
import studio.prismcut.Project.Clip;
public class CreatorFlowTest {
 static Clip video(){
  Clip c=new Clip();c.uri="content://example/foo";c.length=c.out=12000;c.name="Shot";c.mime="video/mp4";return c;
 }
 @Test public void speechAndMarkers(){
  Project p=new Project();Clip c=video();c.cues.add(new Cue(1500,2500,"Hello"));c.cues.add(new Cue(3000,3500,"World"));p.append(c);
  p.tracks.locks.add(Tracks.video(0));p.layers.add(new Layer(c,0));p.layers.get(0).track=1;
  String before=p.save();
  List<Layer> shots=Creator.plan(p,List.of(c,c),10);
  assertEquals(2,shots.size());assertEquals(1500,shots.get(0).at);assertEquals(3000,shots.get(0).end());assertEquals(2,shots.get(1).track);assertEquals(before,p.save());
  p.markers.add(800L);p.markers.add(11500L);shots=Creator.plan(p,List.of(c,c),11);
  assertEquals(800,shots.get(0).at);assertEquals(12000,shots.get(1).end());
 }
 @Test public void cutawaysAreBounded()throws Exception{
  for(int k=0;k<Creator.cuts.length;k++){
   if(k==10||k==11)continue;
   Project p=new Project();Clip c=video();p.append(c);p.seek(10000);p.layers.addAll(Creator.plan(p,Collections.nCopies(6,c),k));
   long end=10000;
   for(Layer l:Project.load(p.save()).layers){assertEquals(end,l.at);assertTrue(l.end()<=12000);end=l.end();}
   assertEquals(12000,end);
  }
 }
 @Test public void allFormats()throws Exception{
  Clip c=video(),still=video();still.mime="image/jpeg";
  for(int k=0;k<Creator.names.length;k++)for(int f=0;f<Creator.formats.length;f++){
   Project p=Project.load(Creator.assemble(List.of(c,still),k,f,Creator.prompts[k].split("[|]")).save());
   assertEquals(3,p.titles.size());assertEquals(3,p.markers.size());assertEquals(Creator.shapes[f],p.shape);assertEquals(p.total(),p.titles.get(2).end);
   assertEquals(12000,c.out);
  }
 }
 @Test public void subtitles()throws Exception{
  for(int i=0;i<Creator.styles.length;i++){Title t=Creator.style(i).copy();assertEquals(76,t.y);assertEquals(i==3||i==11,t.highlight!=0);}
 }
 @Test public void desktopRoundTrip()throws Exception{
  Project p=new Project();p.append(video());p.append(video());p.cuts.get(1).name="Detail";
  JSONObject edit=Portable.desktop(p);JSONArray cuts=edit.getJSONArray("cuts");cuts.remove(0);cuts.getJSONObject(0).put("start",1200);
  Project next=Portable.apply(p,edit);assertEquals("Detail",next.current().name);assertEquals(10800,next.total());assertEquals(24000,p.total());
  cuts.getJSONObject(0).put("end",15000);assertThrows(IOException.class,()->Portable.apply(p,edit));
  edit.put("source","another");assertThrows(IOException.class,()->Portable.apply(p,edit));
 }
 @Test public void archiveRoundTrip()throws Exception{
  Project p=new Project();p.append(video());p.audio.add(new Bed(video(),200));p.layers.add(new Layer(video(),1000));Portable.link(p,(v,f)->"media/0.mp4");
  ByteArrayOutputStream data=new ByteArrayOutputStream();
  try(ZipOutputStream zip=new ZipOutputStream(data)){
   zip.putNextEntry(new ZipEntry("media/0.mp4"));
   String hash=Portable.stream(new ByteArrayInputStream(new byte[400]),zip,new AtomicBoolean(),null);zip.closeEntry();
   byte[] content=new JSONObject().put("files",new JSONObject().put("media/0.mp4",hash)).put("project",p.save()).toString().getBytes();
   Portable.put(zip,"project.json",content);Portable.put(zip,"signature",Exchange.tag("example".getBytes(),content));
  }
  File dir=java.nio.file.Files.createTempDirectory("roundtrip").toFile();
  try{
   assertThrows(IOException.class,()->Portable.restore(new ByteArrayInputStream(data.toByteArray()),dir,"wrong",new AtomicBoolean(),n->{}));assertEquals(0,dir.list().length);
   Project q=Portable.restore(new ByteArrayInputStream(data.toByteArray()),dir,"example",new AtomicBoolean(),n->{});
   assertEquals(1,dir.list().length);assertEquals(q.current().uri,q.audio.get(0).clip.uri);assertEquals(q.current().uri,q.layers.get(0).clip.uri);
  }finally{for(File f:dir.listFiles())f.delete();dir.delete();}
 }
}
