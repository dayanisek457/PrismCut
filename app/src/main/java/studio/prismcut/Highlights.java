package studio.prismcut;
import java.util.*;

/** Deterministic rough cut from the scene scanner's sampled frames. */
final class Highlights {
    final TreeMap<Long,Float> scores=new TreeMap<>();
    private int[] previous;
    void sample(long time,int[] pixels){
        double light=0,contrast=0;
        for(int p:pixels){
            double l=((p>>16&255)*.299+(p>>8&255)*.587+(p&255)*.114)/255;
            light+=l;contrast+=l*l;
        }
        light/=pixels.length;
        contrast=Math.sqrt(Math.max(0,contrast/pixels.length-light*light));
        float motion=previous==null?0:SceneScan.difference(previous,pixels);
        // Reject abrupt cuts, prefer sustained activity and visible detail.
        double score=1-Math.abs(light-.5)*1.6+contrast*2+Math.min(.2,motion)*3-(motion>.4?.6:0);
        scores.put(time,(float)score);previous=pixels;
    }
    Project reel(Project p,List<Long> boundaries,int target){
        Project.Clip c=p.current();
        ArrayList<Long> ends=new ArrayList<>(boundaries);ends.add(c.out);
        TreeMap<Long,Float> candidates=new TreeMap<>();
        long from=c.in;
        for(long end:ends){
            if(end-from>=2000){
                for(long at=from;at<=end-2000;at+=500){
                    Collection<Float> samples=scores.subMap(at,true,at+2000,false).values();
                    if(samples.isEmpty())continue;
                    float sum=0;for(float x:samples)sum+=x;
                    candidates.put(at,sum/samples.size());
                }
            }
            from=end;
        }
        ArrayList<Long> ordered=new ArrayList<>(candidates.keySet());
        ordered.sort((a,b)->Float.compare(candidates.get(b),candidates.get(a)));
        TreeSet<Long> keep=new TreeSet<>();
        for(long at:ordered){
            if(!keep.subSet(at-1999,true,at+1999,true).isEmpty())continue;
            keep.add(at);if(keep.size()>=target)break;
        }
        Project out=new Project();out.name=p.name+" · Highlights";out.shape=p.shape;out.resolution=p.resolution;
        out.caption=p.caption.copy();out.burn=p.burn;out.bin.add(c.copy());
        for(long at:keep){
            Project.Clip shot=c.copy();shot.in=at;shot.out=at+2000;shot.speed=100;shot.endRate=0;shot.fade=0;
            shot.cues.removeIf(q->q.from>=shot.out||q.to<=shot.in);
            out.cuts.add(shot);
        }
        return out;
    }
}
