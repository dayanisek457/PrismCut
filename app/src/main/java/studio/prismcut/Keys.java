package studio.prismcut;
import java.util.*;
import org.json.*;

/** Source time keeps interior keys attached to the same frames after a split. */
final class Keys {
    int easing;final int[] handles={25,10,75,90};
    final TreeMap<Long,int[]> points=new TreeMap<>();
    static final String[] modes={"Ease","Linear","Hold","Bézier"};
    void read(JSONObject j)throws JSONException{
        JSONArray curve=j.optJSONArray("handles");if(curve!=null)for(int i=0;i<4;i++)handles[i]=curve.getInt(i);
        easing=j.optInt("ease");JSONArray a=j.optJSONArray("keys");if(a==null)return;
        for(int i=0;i<a.length();i++){
            JSONArray row=a.getJSONArray(i);int[] v=new int[6];
            for(int n=0;n<v.length;n++)v[n]=row.getInt(n+1);points.put(row.getLong(0),v);
        }
    }
    JSONArray json(){
        JSONArray a=new JSONArray();
        for(Map.Entry<Long,int[]> q:points.entrySet()){
            JSONArray row=new JSONArray().put(q.getKey());for(int v:q.getValue())row.put(v);a.put(row);
        }
        return a;
    }
    float[] at(long time){
        Map.Entry<Long,int[]> a=points.floorEntry(time),b=points.ceilingEntry(time);
        if(a==null)a=b;if(b==null)b=a;
        if(a==null)return new float[]{100,0,0,0,100,0};
        float k=(time-a.getKey())/(float)Math.max(1,b.getKey()-a.getKey());
        if(easing==0)k=k*k*(3-2*k);else if(easing==2)k=0;else if(easing==3)k=Studio.bezier(k,handles);
        float[] v=new float[6];for(int i=0;i<6;i++)v[i]=a.getValue()[i]+k*(b.getValue()[i]-a.getValue()[i]);return v;
    }
    int[] insert(long time){
        float[] v=at(time);int[] key=new int[v.length];for(int i=0;i<v.length;i++)key[i]=Math.round(v[i]);points.put(time,key);return key;
    }
}
