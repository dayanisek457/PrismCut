package studio.prismcut;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import java.nio.ByteBuffer;
final class MatrixAudio extends BaseAudioProcessor {
    static final String[] names={"Stereo","Swap L/R","Left to both","Right to both","Mono sum","Mid cancelled"};
    final int mode,pan;
    MatrixAudio(Project.Clip c){mode=c.mapping;pan=c.pan;}
    @Override protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{
        if(f.encoding!=C.ENCODING_PCM_16BIT&&f.encoding!=C.ENCODING_PCM_FLOAT)throw new UnhandledAudioFormatException(f);
        return f;
    }
    static float map(int mode,float a,float b,boolean right){
        switch(mode){
            case 1:return right?a:b;
            case 2:return a;
            case 3:return b;
            case 4:return (a+b)*.5f;
            case 5:return (a-b)*.5f;
            default:return right?b:a;
        }
    }
    @Override public void queueInput(ByteBuffer input){
        ByteBuffer out=replaceOutputBuffer(input.remaining());
        if(inputAudioFormat.channelCount!=2){out.put(input);out.flip();return;}
        boolean f=inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT;
        while(input.hasRemaining()){
            float a=f?input.getFloat():input.getShort(),b=f?input.getFloat():input.getShort();
            float l=map(mode,a,b,false)*Math.min(1,1-pan*.01f),r=map(mode,a,b,true)*Math.min(1,1+pan*.01f);
            if(f)out.putFloat(l).putFloat(r);else out.putShort((short)l).putShort((short)r);
        }
        out.flip();
    }
}
