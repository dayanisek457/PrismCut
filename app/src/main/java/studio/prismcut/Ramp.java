package studio.prismcut;

/** Piecewise speed map anchored to source time. Splitting a clip retains the original curve. */
final class Ramp {
    final int start,end,count;
    final long a,b;
    Ramp(Project.Clip c){
        start=c.speed;end=c.endRate==0?start:c.endRate;
        a=c.rampIn;b=c.rampOut;
        count=(int)Math.min(32,Math.max(1,(b-a)/80));
    }
    int rate(long source){
        if(start==end||b<=a)return start;
        if(source>=b)return end;
        long index=Math.max(0,(source-a)*count/(b-a));
        return Math.round(start+(end-start)*index/(float)Math.max(1,count-1));
    }
    long next(long source){
        if(start==end||source>=b||b<=a)return Long.MAX_VALUE;
        long i=Math.max(0,(source-a)*count/(b-a))+1;
        return a+(i*(b-a)+count-1)/count;
    }
    long duration(long from,long to){
        double t=0;
        for(long pos=from;pos<to;){
            long limit=Math.min(to,next(pos));
            t+=(limit-pos)*100.0/rate(pos);pos=limit;
        }
        return Math.round(t);
    }
    long source(long from,long to,long offset){
        double remaining=offset;
        for(long pos=from;pos<to;){
            long limit=Math.min(to,next(pos));
            double duration=(limit-pos)*100.0/rate(pos);
            if(remaining<=duration)return pos+Math.round(remaining*rate(pos)/100.0);
            remaining-=duration;pos=limit;
        }
        return to;
    }
}
