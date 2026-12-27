package studio.prismcut;
import org.junit.Test;
import java.io.*;
import java.util.*;
import java.nio.*;
import static org.junit.Assert.*;

public class TimelineRepairTest {
    @Test public void delayedStereoHasSilenceAtBothEndsAndExactTrim()throws Exception{
        File f=File.createTempFile("aligned",".wav");
        try(RandomAccessFile out=new RandomAccessFile(f,"rw")){
            AudioLane.Writer writer=new AudioLane.Writer(out,300,1000,100,2);
            ByteBuffer pcm=ByteBuffer.allocate(32*4).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<32;i++)pcm.putShort((short)i).putShort((short)-i);
            pcm.flip();writer.add(pcm,8000,2,false,99000);
            assertEquals(32044,out.length());out.seek(44+300*32-4);
            assertEquals(0,out.readInt());
            for(int i=8;i<24;i++){
                assertEquals(i,Short.reverseBytes(out.readShort()));
                assertEquals(-i,Short.reverseBytes(out.readShort()));
            }
            assertEquals(0,out.readInt());
        }finally{f.delete();}
    }
    @Test public void clipAudioAtProjectEnd()throws Exception{
        File f=File.createTempFile("clamp",".wav");
        try(RandomAccessFile out=new RandomAccessFile(f,"rw")){
            AudioLane.Writer writer=new AudioLane.Writer(out,999,1000,0,1);
            ByteBuffer pcm=ByteBuffer.allocate(400).order(ByteOrder.LITTLE_ENDIAN);
            pcm.putFloat(1.2f).putFloat(-2f).rewind();writer.add(pcm,44100,1,true,0);
            assertEquals(88244,out.length());out.seek(44+44055*2);
            assertEquals(32767,Short.reverseBytes(out.readShort()));
            assertEquals(-32768,Short.reverseBytes(out.readShort()));
        }finally{f.delete();}
    }
    @Test public void recoveryDrainsBothStreams(){
        assertEquals(0,SplitExport.next(0,0));assertEquals(1,SplitExport.next(40,20));
        assertEquals(0,SplitExport.next(40,-1));assertEquals(1,SplitExport.next(-1,20));
        assertEquals(-1,SplitExport.next(-1,-1));
    }
    @Test public void presetEnablesOnlyEditedNode(){
        Project.Clip c=new Project.Clip();c.addNode();c.disabled=3;
        c.replaceGrade(Arrays.copyOf(CreativeHub.recipes[0],Project.COUNT));
        assertEquals(1,c.disabled);assertEquals(-100,c.grade[Project.SAT]);
    }
    @Test public void preserveContrastAndNeutrals(){
        AutoLook stats=new AutoLook();int[] frame=new int[100];Arrays.fill(frame,0xff484848);
        Arrays.fill(frame,0,20,0xffffffff);Arrays.fill(frame,20,40,0xff000000);stats.sample(frame);
        assertArrayEquals(new int[Project.COUNT],stats.grade(null));
    }
}
