package studio.prismcut;

/** Three peaking filters per channel followed by a linked peak compressor. */
final class ChannelStrip {
    private static final class Peak {
        final double b0,b1,b2,a2;
        double z1,z2;
        Peak(int rate,int hz,int db){
            double w=2*Math.PI*Math.min(hz,.4*rate)/rate;
            double a=Math.pow(10,db/40.0),alpha=Math.sin(w)/1.6,d=1+alpha/a;
            b0=(1+alpha*a)/d;b1=-2*Math.cos(w)/d;b2=(1-alpha*a)/d;a2=(1-alpha/a)/d;
        }
        double process(double x){
            double y=x*b0+z1;
            z1=b1*(x-y)+z2;z2=b2*x-a2*y;return y;
        }
    }
    private final Peak[][] filters;
    private final double attack,release,threshold,slope;
    private double envelope;
    ChannelStrip(int rate,int channels,int[] values){
        filters=new Peak[channels][3];
        int[] frequencies={120,1200,6500};
        for(Peak[] bank:filters)for(int j=0;j<3;j++)
            if(values[j]!=0)bank[j]=new Peak(rate,frequencies[j],values[j]);
        threshold=Math.pow(10,-values[3]/20.0);
        slope=values[3]==0?0:1.0-1.0/(values[4]+1);
        attack=Math.exp(-1.0/(rate*.005));release=Math.exp(-1.0/(rate*.120));
    }
    void process(float[] frame){
        double peak=0;
        for(int i=0;i<frame.length;i++){
            double x=frame[i];
            for(Peak f:filters[i])if(f!=null)x=f.process(x);
            frame[i]=(float)x;peak=Math.max(peak,Math.abs(x));
        }
        double alpha=peak>envelope?attack:release;
        envelope=alpha*envelope+(1-alpha)*peak;
        double gain=envelope>threshold?Math.pow(threshold/envelope,slope):1;
        for(int i=0;i<frame.length;i++)frame[i]=(float)Math.max(-1,Math.min(1,frame[i]*gain));
    }
}
