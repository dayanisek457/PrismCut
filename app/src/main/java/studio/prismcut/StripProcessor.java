package studio.prismcut;

import java.nio.ByteBuffer;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;

final class StripProcessor extends BaseAudioProcessor {
    private final int[] values;
    private ChannelStrip strip;
    private float[] frame;
    StripProcessor(int[] settings){values=settings.clone();}
    @Override protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{
        if(f.encoding!=C.ENCODING_PCM_16BIT && f.encoding!=C.ENCODING_PCM_FLOAT)
            throw new UnhandledAudioFormatException(f);
        return f;
    }
    @Override protected void onFlush(StreamMetadata metadata){
        if(inputAudioFormat==AudioFormat.NOT_SET)return;
        frame=new float[inputAudioFormat.channelCount];
        strip=new ChannelStrip(inputAudioFormat.sampleRate,frame.length,values);
    }
    @Override public void queueInput(ByteBuffer input){
        boolean floating=inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT;
        ByteBuffer output=replaceOutputBuffer(input.remaining());
        while(input.hasRemaining()){
            for(int i=0;i<frame.length;i++)frame[i]=floating?input.getFloat():input.getShort()/32768f;
            strip.process(frame);
            for(float x:frame)if(floating)output.putFloat(x);
            else output.putShort((short)Math.min(32767,Math.round(32768*x)));
        }
        output.flip();
    }
}
