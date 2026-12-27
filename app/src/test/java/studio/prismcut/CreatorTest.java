package studio.prismcut;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.io.*;
import java.util.zip.*;

public class CreatorTest {
    Project.Clip clip(long in,long out,int speed){
        Project.Clip c=new Project.Clip();c.in=in;c.length=c.out=out;c.speed=speed;c.mime="video/mp4";c.uri="content://fixture";return c;
    }
    @Test public void captionAcrossCutsWithTrims(){
        Project p=new Project();p.append(clip(500,2500,200));p.append(clip(200,2200,100));
        Bed audio=new Bed(clip(600,5000,100),500);
        Cue q=new Cue(700,1500,"hello world");q.words.add(new Cue(700,950,"hello"));q.words.add(new Cue(1120,1500,"world"));
        Map<Project.Clip,List<Cue>> mapped=Transcript.map(p,audio,Collections.singletonList(q));
        assertEquals(2,mapped.size());mapped.forEach((c,list)->c.cues.addAll(list));
        List<Cue> lines=Cue.timeline(p);assertEquals(600,lines.get(0).from);assertEquals(850,lines.get(0).to);
        assertEquals(1020,lines.get(1).from);assertEquals(1400,lines.get(1).to);
        assertEquals("world",lines.get(1).text);
    }
    @Test public void voiceOutsideEdit(){
        Project p=new Project();p.append(clip(0,2000,100));
        assertTrue(Transcript.map(p,new Bed(clip(0,2000,100),2500),List.of(new Cue(0,1200,"a"))).isEmpty());
    }
    @Test public void fillerReview(){
        for(String s:new String[]{"Umm,","Euh…","Hmm","uh","Erm"})assertTrue(s,Transcript.filler(s));
        for(String s:new String[]{"human","Europe","umbrella","humble","un","like"})assertFalse(s,Transcript.filler(s));
    }
    @Test public void recipesPersist()throws Exception{
        for(int i=0;i<QuickStyles.names.length;i++){
            Project.Clip c=clip(100,2500,100);c.grade[0]=23;QuickStyles.apply(c,i);
            Project.Clip copy=c.copy();assertEquals(23,copy.grade[0]);assertEquals(c.style,copy.style);
            assertTrue(copy.style<Project.Clip.styles.length);assertEquals(2400,copy.duration());
        }
    }
    @Test public void setupProgressAndCancel()throws Exception{
        File dir=java.nio.file.Files.createTempDirectory("prism-test").toFile();
        try{
            try(RandomAccessFile f=new RandomAccessFile(new File(dir,SpeechPacks.ids[0]+".onnx"),"rw")){f.setLength(1100000);}
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(ZipOutputStream zip=new ZipOutputStream(data)){
                for(String path:new String[]{"espeak-ng-data/phontab",SpeechPacks.ids[0]+".tokens"}){
                    zip.putNextEntry(new ZipEntry(path));zip.write(42);zip.closeEntry();
                }
            }
            ArrayList<Integer> phases=new ArrayList<>();
            SpeechPacks.unpack(new ByteArrayInputStream(data.toByteArray()),dir,0,new AtomicBoolean(),phases::add);
            assertEquals(Integer.valueOf(99),phases.get(phases.size()-1));assertTrue(SpeechPacks.valid(dir,0));
            try{SpeechPacks.unpack(new ByteArrayInputStream(data.toByteArray()),dir,0,new AtomicBoolean(true),phases::add);fail();}
            catch(InterruptedIOException expected){}
        }finally{SpeechPacks.clean(dir);}
    }
}
