package studio.prismcut;
import java.util.*;
/** Merge speech intervals and ramp the music around each caption. */
final class Duck {
    final TreeMap<Long,Long> windows=new TreeMap<>();
    final float depth;
    Duck(Project p){
        depth=p.duck*.01f;
        for(Cue q:Cue.timeline(p)){
            long a=q.from-p.musicStart,b=q.to-p.musicStart;
            if(!windows.isEmpty()&&windows.lastEntry().getValue()+220>=a){
                windows.put(windows.lastKey(),Math.max(b,windows.lastEntry().getValue()));
            }else windows.put(a,b);
        }
    }
    float gain(long ms){
        Map.Entry<Long,Long> prev=windows.floorEntry(ms);
        Long next=windows.higherKey(ms);
        float release=prev==null?0:1-(ms-prev.getValue())/450f;
        float attack=next==null?0:1-(next-ms)/180f;
        return 1-depth*Math.min(1,Math.max(0,Math.max(attack,release)));
    }
}
