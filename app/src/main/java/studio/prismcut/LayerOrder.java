package studio.prismcut;
import java.util.*;

/** Insert only the selected overlay between neighbours. Never trim a destination clip. */
final class LayerOrder {
    static boolean overlaps(Layer a,Layer b){return a.at<b.end()&&b.at<a.end();}
    static String move(Project p,Layer item,int step,boolean apply){
        if(!p.layers.contains(item))return "Select an overlay";
        if(p.tracks.locks.contains(Tracks.video(item.track)))return "Unlock this track first";
        TreeMap<Integer,List<Layer>> tracks=new TreeMap<>();
        TreeSet<Integer> visible=new TreeSet<>();
        for(Layer other:p.layers)if(other!=item){
            tracks.computeIfAbsent(other.track,k->new ArrayList<>()).add(other);
            if(overlaps(item,other))visible.add(other.track);
        }
        Integer target=step>0?visible.higher(item.track):visible.lower(item.track);
        if(target==null)return step>0?"Already in front":"Already at the back";
        if(Math.abs(step)>1)target=step>0?visible.last():visible.first();
        // Keep existing lane numbers where possible. Skip empty locked lanes.
        List<Integer> ids=new ArrayList<>(tracks.keySet());
        int index=ids.indexOf(target)+(step>0?1:0);
        List<List<Layer>> groups=new ArrayList<>(tracks.values());
        groups.add(index,Collections.singletonList(item));
        if(!tracks.containsKey(item.track))ids.add(item.track);
        else{
            int free=p.highest()+1;
            while(p.tracks.locks.contains(Tracks.video(free)))free++;
            ids.add(free);
        }
        Collections.sort(ids);
        for(int i=0;i<groups.size();i++)for(Layer l:groups.get(i)){
            if(l.track!=ids.get(i)&&p.tracks.locks.contains(Tracks.video(l.track)))
                return Tracks.video(l.track)+" is locked";
        }
        if(apply)for(int i=0;i<groups.size();i++)for(Layer l:groups.get(i))l.track=ids.get(i);
        return null;
    }
}
