package studio.prismcut;
import android.content.Context;
import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import java.io.*;
import java.util.*;
import java.nio.*;
import org.tensorflow.lite.Interpreter;

/** DTLN, 16 kHz, 512 sample rectangular window with 128 sample hop. */
final class SpeechNet extends BaseAudioProcessor {
    static final class Stage {
        final Interpreter net;
        final ByteBuffer input,output,state=Cutout.direct(2048),next=Cutout.direct(2048);
        final Object[] inputs;
        final Map<Integer,Object> outputs;
        Stage(Context context,int id,int length) throws IOException {
            try(InputStream s=context.getAssets().open("dt"+id+".tflite")){
                ByteBuffer model=Cutout.direct(s.available());
                byte[] buf=new byte[8192];
                for(int n;(n=s.read(buf))>0;)model.put(buf,0,n);
                model.rewind();
                net=new Interpreter(model,new Interpreter.Options().setNumThreads(1));
            }
            input=Cutout.direct(4*length);output=Cutout.direct(4*length);
            inputs=new Object[]{input,state};
            outputs=new HashMap<>();outputs.put(0,output);outputs.put(1,next);
        }
        void run(){
            input.rewind();output.clear();state.rewind();next.clear();
            net.runForMultipleInputsOutputs(inputs,outputs);
            state.clear();next.rewind();state.put(next);output.rewind();
        }
    }
    static void fft(float[] re,float[] im,boolean inverse){
        int n=re.length;
        for(int i=1,j=0;i<n;i++){
            int b=n>>1;while((j&b)!=0){j^=b;b>>=1;}j^=b;
            if(i<j){
                float v=re[i];re[i]=re[j];re[j]=v;
                v=im[i];im[i]=im[j];im[j]=v;
            }
        }
        for(int len=2;len<=n;len*=2){
            double angle=(inverse?2:-2)*Math.PI/len,c=Math.cos(angle),s=Math.sin(angle);
            for(int start=0;start<n;start+=len){
                double a=1,b=0;
                for(int i=start;i<start+len/2;i++){
                    int j=i+len/2;
                    float x=(float)(re[j]*a-im[j]*b),y=(float)(re[j]*b+im[j]*a);
                    re[j]=re[i]-x;im[j]=im[i]-y;re[i]+=x;im[i]+=y;
                    double t=a*c-b*s;b=b*c+a*s;a=t;
                }
            }
        }
        if(inverse)for(int i=0;i<n;i++){re[i]/=n;im[i]/=n;}
    }
    final Context ctx;
    final boolean residual;
    Stage first,second;
    final float[] window=new float[512],re=new float[512],im=new float[512],ola=new float[512];
    int hop,rate,channels,bytes,skip,phase;
    long received,sent;
    float sum;
    float[] ring;
    SpeechNet(Context context,int mode){ctx=context.getApplicationContext();residual=mode==2;}
    protected AudioFormat onConfigure(AudioFormat f)throws UnhandledAudioFormatException{
        if(f.sampleRate<16000||(f.encoding!=C.ENCODING_PCM_16BIT&&f.encoding!=C.ENCODING_PCM_FLOAT))
            throw new UnhandledAudioFormatException(f);
        return f;
    }
    void close(){
        if(first!=null)first.net.close();if(second!=null)second.net.close();
        first=second=null;
    }
    protected void onReset(){close();}
    protected void onFlush(StreamMetadata metadata){
        close();if(inputAudioFormat==AudioFormat.NOT_SET)return;
        rate=inputAudioFormat.sampleRate;channels=inputAudioFormat.channelCount;
        bytes=inputAudioFormat.bytesPerFrame;
        ring=new float[(rate/20+8)*channels];
        produced=received=sent=0;hop=phase=0;skip=384;sum=0;
        Arrays.fill(window,0);Arrays.fill(ola,0);
    }
    void sample(float value,ByteBuffer out){
        window[384+hop++]=value;if(hop<128)return;hop=0;
        if(first==null)try{
            first=new Stage(ctx,1,257);second=new Stage(ctx,2,512);
        }catch(IOException e){close();throw new IllegalStateException(e);}
        System.arraycopy(window,0,re,0,512);Arrays.fill(im,0);fft(re,im,false);
        first.input.clear();
        for(int i=0;i<=256;i++)first.input.putFloat((float)Math.hypot(re[i],im[i]));
        first.run();
        for(int i=0;i<=256;i++){
            float mask=first.output.getFloat();re[i]*=mask;im[i]*=mask;
            if(i>0&&i<256){re[512-i]=re[i];im[512-i]=-im[i];}
        }
        fft(re,im,true);second.input.clear();
        for(float x:re)second.input.putFloat(x);
        second.run();
        for(int i=0;i<512;i++)ola[i]+=second.output.getFloat();
        for(int i=0;i<128;i++){
            if(skip>0){skip--;continue;}
            while(sent<received&&sent*16000L<(produced+1)*rate){
                float fraction=(sent*16000L-produced*rate)/(float)rate;
                float voice=ola[i]+(ola[i+1]-ola[i])*fraction;
                for(int j=0;j<channels;j++){
                    float x=residual?ring[(int)((sent*channels+j)%ring.length)]-voice:voice;
                    x=Math.max(-1,Math.min(1,x));
                    if(bytes==4*channels)out.putFloat(x);else out.putShort((short)Math.round(x*32767));
                }
                sent++;
            }
            produced++;
        }
        System.arraycopy(window,128,window,0,384);System.arraycopy(ola,128,ola,0,384);Arrays.fill(ola,384,512,0);
    }
    long produced;
    public void queueInput(ByteBuffer input){
        ByteBuffer out=replaceOutputBuffer(input.remaining()+(int)(received-sent)*bytes);
        while(input.hasRemaining()){
            float mono=0;
            for(int c=0;c<channels;c++){
                float value=bytes==4*channels?input.getFloat():input.getShort()/32768f;
                ring[(int)((received*channels+c)%ring.length)]=value;mono+=value/channels;
            }
            received++;
            int take=Math.min(16000,rate-phase);sum+=mono*take;phase+=take;
            if(phase==rate){sample(sum/rate,out);phase=16000-take;sum=mono*phase;}
        }
        out.flip();
    }
    protected void onQueueEndOfStream(){
        ByteBuffer out=replaceOutputBuffer((int)(received-sent)*bytes);
        if(phase>0)sample(sum/phase,out);
        while(sent<received)sample(0,out);
        out.flip();close();
    }
}
