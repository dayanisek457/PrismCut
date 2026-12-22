package studio.prismcut;
import java.util.*;

/** Compare adjacent low-resolution samples, requiring a new look to persist for another sample. */
final class SceneScan {
    static float difference(int[] a,int[] b){
        int[] hist=new int[64];long total=0;
        for(int i=0;i<a.length;i++){
            int u=a[i],v=b[i];
            hist[bucket(u)]++;hist[bucket(v)]--;
            for(int shift=0;shift<=16;shift+=8)total+=Math.abs(((u>>>shift)&255)-((v>>>shift)&255));
        }
        int delta=0;for(int n:hist)delta+=Math.abs(n);
        return (float)(.65*total/(765*a.length)+.35*delta/(2*a.length));
    }
    private static int bucket(int v){return ((v>>18)&48)|((v>>12)&12)|((v>>6)&3);}
    private int[] prior,before,last;
    private long lastTime;
    private final float threshold;
    final ArrayList<Long> points=new ArrayList<>();
    SceneScan(float threshold){this.threshold=threshold;}
    void sample(long time,int[] pixels){
        if(before!=null && (points.isEmpty()||lastTime-points.get(points.size()-1)>=400)){
            float jump=difference(before,last);
            if(jump>=threshold && (prior==null||difference(prior,before)<jump*.75f) && difference(before,pixels)>=threshold*.8f
                && difference(last,pixels)<jump*.75f)points.add(lastTime);
        }
        prior=before;before=last;last=pixels;lastTime=time;
    }
    static void apply(Project project,List<Long> times,boolean split){
        int index=project.selected;
        Project.Clip c=project.current();
        long start=project.start(index),end=c.out;
        for(int i=times.size()-1;i>=0;i--){
            long pos=times.get(i);
            if(pos-c.in<80||end-pos<80)continue;
            if(split){
                Project.Clip next=c.copy();next.in=pos;next.out=end;
                project.cuts.add(index+1,next);c.out=end=pos;
            }else project.markers.add(start+Math.round((pos-c.in)*100.0/c.speed));
        }
        project.seek(project.cursor);
    }
}
