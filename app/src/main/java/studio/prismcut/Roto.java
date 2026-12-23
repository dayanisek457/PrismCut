package studio.prismcut;
import org.json.*;
import java.util.*;

final class Roto {
    final TreeMap<Long,int[]> keys=new TreeMap<>();
    boolean inverse,disabled,deform;
    int feather=2,grow;boolean smooth;
    static final int[] DEFAULT={250,250,500,250,750,250,750,500,750,750,500,750,250,750,250,500};
    int[] at(long time){
        Map.Entry<Long,int[]> a=keys.floorEntry(time),b=keys.ceilingEntry(time);
        if(a==null)a=b;if(b==null)b=a;if(a==null)return DEFAULT.clone();
        float k=(time-a.getKey())/(float)Math.max(1,b.getKey()-a.getKey());
        if(smooth)k=k*k*(3-2*k);
        int[] v=new int[16];for(int i=0;i<16;i++)v[i]=Math.round(a.getValue()[i]*(1-k)+b.getValue()[i]*k);return v;
    }
    void read(JSONObject j)throws JSONException{
        if(j==null)return;
        grow=j.optInt("grow");smooth=j.optBoolean("smooth");deform=j.optBoolean("deform");inverse=j.optBoolean("inverse");disabled=j.optBoolean("disabled");feather=j.optInt("feather");
        JSONArray a=j.getJSONArray("frames");
        for(int i=0;i<a.length();i++){
            JSONArray row=a.getJSONArray(i);int[] v=new int[16];
            for(int n=0;n<16;n++)v[n]=row.getInt(n+1);keys.put(row.getLong(0),v);
        }
    }
    JSONObject json()throws JSONException{
        JSONArray a=new JSONArray();
        for(Map.Entry<Long,int[]> q:keys.entrySet()){
            JSONArray row=new JSONArray().put(q.getKey());for(int v:q.getValue())row.put(v);a.put(row);
        }
        return new JSONObject().put("grow",grow).put("smooth",smooth).put("deform",deform).put("frames",a).put("inverse",inverse).put("disabled",disabled).put("feather",feather);
    }
}
