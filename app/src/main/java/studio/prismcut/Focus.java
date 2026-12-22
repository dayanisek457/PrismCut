package studio.prismcut;

/** Center extraction with speech-band filtering and a soft expander. */
final class Focus {
    final float high,low,mix,release,attack;
    float bass,band,env;
    Focus(int rate,int percent){
        mix=percent*.01f;high=alpha(rate,110);low=alpha(rate,5300);
        release=alpha(rate,1.3);attack=alpha(rate,80);
    }
    static float alpha(int rate,double hz){return (float)(1-Math.exp(-2*Math.PI*hz/rate));}
    void process(float[] frame){
        float mid=frame.length==1?frame[0]:(frame[0]+frame[1])*.5f;
        bass+=high*(mid-bass);band+=low*(mid-bass-band);
        float level=Math.abs(band);
        env+=(level>env?attack:release)*(level-env);
        float gain=Math.min(1,env/.015f);
        float voice=band*(.12f+.88f*gain);
        for(int i=0;i<Math.min(2,frame.length);i++)frame[i]+=mix*(voice-frame[i]);
    }
}
