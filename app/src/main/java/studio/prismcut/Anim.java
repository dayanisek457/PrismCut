package studio.prismcut;
import java.util.*;
import org.json.*;
import static studio.prismcut.Editor.*;

final class Anim {
    final TreeMap<Long,int[]> keys=new TreeMap<>();
    static int[] sample(int[] node,Anim a,long t){
        if(a==null||a.keys.isEmpty())return node;
        Map.Entry<Long,int[]> lo=a.keys.floorEntry(t),hi=a.keys.ceilingEntry(t);
        if(lo==null)lo=hi;if(hi==null)hi=lo;
        int[] out=node.clone();
        float f=(t-lo.getKey())/(float)Math.max(1,hi.getKey()-lo.getKey());
        for(int i=2;i<=7;i++)out[i]=Math.round(lo.getValue()[i]*(1-f)+hi.getValue()[i]*f);
        return out;
    }
    static JSONArray save(Layer l)throws JSONException{
        JSONArray rows=new JSONArray();
        for(int i=0;i<l.route.size();i++){
            Anim a=l.animation.get(l.route.get(i));if(a==null)continue;
            for(Map.Entry<Long,int[]> k:a.keys.entrySet())rows.put(new JSONArray().put(i).put(k.getKey()).put(new JSONArray(k.getValue())));
        }
        return rows;
    }
    static void load(Layer l,JSONArray rows)throws JSONException{
        if(rows==null)return;
        for(int i=0;i<rows.length();i++){
            JSONArray row=rows.getJSONArray(i);int[] v=l.route.get(row.getInt(0)),key=v.clone();
            for(int j=2;j<=7;j++)key[j]=row.getJSONArray(2).getInt(j);
            l.animation.computeIfAbsent(v,n->new Anim()).keys.put(row.getLong(1),key);
        }
    }
    static void panel(Editor e,Layer l,int[] v){
        Anim a=l.animation.get(v);
        e.full(e.side,"◆  Set node key  ·  "+(a==null?0:a.keys.size()),()->{
            long t=e.p.cursor-l.at;if(t<0||t>=l.clip.duration()){e.toast("Seek inside this overlay");return;}
            e.change(()->l.animation.computeIfAbsent(v,n->new Anim()).keys.put(t,v.clone()));
        },ACTIVE);
        if(a==null||a.keys.isEmpty())return;
        e.hint(e.side,"Adjust controls and set a key to update the animation. Stored keys override the sliders.");
        e.full(e.side,"Node keys",()->{
            Long[] times=a.keys.keySet().toArray(new Long[0]);
            e.type.pick("Choose key",a.keys.keySet().stream().map(Timeline::time).toArray(String[]::new),i->
                e.type.pick("Key action",new String[]{"Seek and load controls","Delete","Clear animation"},k->{
                    if(k==0){e.seek(l.at+times[i]);e.change(()->System.arraycopy(a.keys.get(times[i]),2,v,2,6));}
                    else e.change(()->{if(k==1)a.keys.remove(times[i]);else l.animation.remove(v);});
                }));
        },BUTTON);
    }
}
