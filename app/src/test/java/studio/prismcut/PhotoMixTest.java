package studio.prismcut;
import org.junit.Test;
import java.io.*;
import java.util.Arrays;
import static org.junit.Assert.*;

public class PhotoMixTest {
    @Test public void delayedPiperAndResampledTail()throws Exception{
        File src=File.createTempFile("take",".wav"),dst=File.createTempFile("mix",".wav");
        try{
            try(RandomAccessFile f=new RandomAccessFile(src,"rw")){
                new AudioLane.Writer(f,0,1100,0,1100).header(22050,1);
                byte[] audio=new byte[48510];Arrays.fill(audio,(byte)10);f.write(audio);
            }
            try(RandomAccessFile f=new RandomAccessFile(src,"r");RandomAccessFile out=new RandomAccessFile(dst,"rw")){
                assertTrue(AudioLane.copyWave(f,new AudioLane.Writer(out,4200,12000,0,1100)));
            }
            PhotoAudio.Input input=new PhotoAudio.Input(dst,4200,1100,0,50);
            try{
                long heard=0;
                for(int at=0;at<576000;at+=1024){
                    float[] block=new float[2048];input.mix(block,at,Math.min(1024,576000-at));
                    for(int i=0;i<1024;i++){
                        if(block[2*i]!=0){
                            assertTrue(at+i>=201600&&at+i<254400);
                            assertEquals(block[2*i],block[2*i+1],0);
                            assertTrue(block[2*i]<=1285);heard++;
                        }
                    }
                }
                assertEquals(52800,heard);
            }finally{input.file.close();}
        }finally{src.delete();dst.delete();}
    }
    @Test public void gentleAutoPreservesNeutralPixels(){
        int[] g=new int[Project.COUNT];g[Project.SAT]=4;
        float[] m=Grade.balanceMatrix(g);
        for(int i=0;i<3;i++)assertEquals(1,m[i]+m[i+4]+m[i+8],.00001);
        Project.Clip c=new Project.Clip();c.replaceGrade(g);
        assertTrue(AutoLook.alreadyApplied(c,g));
    }
}
