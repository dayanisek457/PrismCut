package studio.prismcut;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import java.nio.ByteBuffer;
import java.util.*;

/** Give each group its own stereo pair through Media3's summing stage. */
final class Submix extends BaseAudioProcessor {
    final int bus;
    final int[][] settings=new int[4][];
    final ChannelStrip[] strips=new ChannelStrip[4];
    final float[][] sends=new float[4][4];
    final float[] mix=new float[8];
    final float[] pair=new float[2];
    Submix(int bus){this.bus=bus;}
    Submix(Studio s){bus=-1;for(int i=0;i<4;i++){
        settings[i]=s.fx[i].clone();
        for(int k=0;k<4;k++)if(i!=k&&(s.mute&(1<<k))==0&&(s.solo==0||(s.solo&(1<<k))!=0))
            sends[i][k]=s.sends[i][k]*s.levels[k]*.0001f;
    }}
    static boolean supported(Project p){
        if(p.music!=null&&p.musicStart!=0)return false;
        for(Bed b:p.audio)if(b.at!=0)return false;
        for(Project.Clip c:p.cuts)if(c.still())return false;
        return true;
    }
    static List<androidx.media3.common.audio.AudioProcessor> route(List<androidx.media3.common.audio.AudioProcessor> chain,int bus,boolean enable){
        if(enable)chain.add(new Submix(bus));return chain;
    }
    @Override protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{
        if((f.encoding!=C.ENCODING_PCM_16BIT&&f.encoding!=C.ENCODING_PCM_FLOAT)
            ||(bus<0?f.channelCount!=8:f.channelCount!=1&&f.channelCount!=2&&f.channelCount!=8))
            throw new UnhandledAudioFormatException(f);
        return new AudioFormat(f.sampleRate,bus<0?2:8,f.encoding);
    }
    void resetStrips(int rate){
        if(bus<0)for(int i=0;i<4;i++)strips[i]=Arrays.equals(settings[i],new int[5])?null:new ChannelStrip(rate,2,settings[i]);
    }
    @Override protected void onFlush(StreamMetadata metadata){if(inputAudioFormat!=AudioFormat.NOT_SET)resetStrips(inputAudioFormat.sampleRate);}
    static float read(ByteBuffer b,boolean fp){return fp?b.getFloat():b.getShort()/32768f;}
    static void put(ByteBuffer b,boolean fp,float v){
        v=Math.max(-1f,Math.min(1f,v));
        if(fp)b.putFloat(v);else b.putShort((short)Math.min(32767,Math.round(v*32768)));
    }
    void process(ByteBuffer src,ByteBuffer out,int channels,boolean fp){
        while(src.hasRemaining()){
            if(bus>=0){
                float l=read(src,fp),r=channels==1?l:read(src,fp);
                for(int i=2;i<channels;i++)read(src,fp);
                for(int i=0;i<4;i++){put(out,fp,i==bus?l:0);put(out,fp,i==bus?r:0);}
            }else{
                float l=0,r=0;
                Arrays.fill(mix,0);
                for(int i=0;i<4;i++){
                    float a=read(src,fp),b=read(src,fp);
                    mix[i*2]+=a;mix[i*2+1]+=b;
                    // One hop only. Destinations never feed their received audio back.
                    for(int k=0;k<4;k++)if(sends[i][k]!=0){
                        mix[k*2]+=a*sends[i][k];mix[k*2+1]+=b*sends[i][k];
                    }
                }
                for(int i=0;i<4;i++){
                    pair[0]=mix[2*i];pair[1]=mix[2*i+1];
                    if(strips[i]!=null)strips[i].process(pair);
                    l+=pair[0];r+=pair[1];
                }
                put(out,fp,l);put(out,fp,r);
            }
        }
    }
    @Override public void queueInput(ByteBuffer input){
        ByteBuffer out=replaceOutputBuffer(input.remaining()/inputAudioFormat.bytesPerFrame*outputAudioFormat.bytesPerFrame);
        process(input,out,inputAudioFormat.channelCount,inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT);out.flip();
    }
}
