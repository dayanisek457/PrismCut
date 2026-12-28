package studio.prismcut;
import org.junit.Test;
import org.json.*;
import java.nio.*;
import java.io.*;
import static org.junit.Assert.*;

public class ReliabilityTest {
    @Test public void delayedSurroundAcrossOddDecoderBuffers()throws Exception{
        File file=File.createTempFile("surround",".wav");
        try(RandomAccessFile out=new RandomAccessFile(file,"rw")){
            AudioLane.Writer writer=new AudioLane.Writer(out,2,6,0,2);
            for(int offset=0;offset<192;offset+=3){
                ByteBuffer pcm=ByteBuffer.allocate(36).order(ByteOrder.LITTLE_ENDIAN);
                for(int n=0;n<3;n++)pcm.putShort((short)(offset+n<96?12000:0)).putShort((short)-12000)
                    .putShort((short)0).putShort((short)30000).putInt(0);
                pcm.flip();writer.add(pcm,96000,6,false,Math.round(offset*1000000.0/96000));
            }
            assertEquals(48000,writer.rate);assertEquals(2,writer.channels);
            assertEquals(44+288*4,out.length());out.seek(44);
            for(int i=0;i<288;i++){
                int l=Short.reverseBytes(out.readShort()),r=Short.reverseBytes(out.readShort());
                assertEquals(i>=96&&i<144?5437:0,l,1);
                assertEquals(i>=96&&i<192?-5437:0,r,1);
            }
        }finally{file.delete();}
    }
    @Test public void oldIndicesStayEditable()throws Exception{
        Project.Clip clip=CreatorFlowTest.video();
        JSONObject json=clip.json().put("transition",800).put("nodes",new JSONArray()).put("activeNode",-1);
        Project.Clip restored=new Project.Clip(json);
        assertEquals(0,restored.transition);assertEquals(1,restored.nodes.size());assertSame(restored.nodes.get(0),restored.grade);
        JSONObject title=new Title("Hello",0,2000).json();
        title.getJSONArray("style").put(8,999).put(9,-1).put(17,100).put(18,100);
        Title safe=new Title(title);
        assertEquals(0,safe.font);assertEquals(1,safe.align);assertEquals(0,safe.enter);assertEquals(0,safe.exit);
        for(int i=0;i<Project.Clip.transitions.length;i++){
            clip.transition=i;assertEquals(i,clip.copy().transition);
        }
    }
    @Test public void shortRangesAndOverlaysRemainPlayable(){
        Project.Clip clip=CreatorFlowTest.video();clip.out=1;clip.speed=400;
        assertEquals(1,clip.duration());
        clip.out=clip.length;clip.endRate=50;clip.rampOut=clip.out;
        Layer overlay=new Layer(clip,0);assertEquals(clip.length,overlay.end());
        assertEquals(50,clip.endRate);assertEquals(0,overlay.clip.endRate);
    }
}
