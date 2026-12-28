package studio.prismcut;
import org.json.*;
import java.util.*;

/** One silent V2 shot. Coordinates use a -100 to 100 frame, independent of resolution. */
final class Layer {
    final Roto roto=new Roto(),secondary=new Roto();
    boolean second;
    Roto activeMask(){return second?secondary:roto;}
    Project.Clip clip;
    long at;
    int x=54,y=-54,size=38,opacity=100,endX=54,endY=-54,endSize=38,endOpacity=100,fade=0;
    final ArrayList<int[]> passes=new ArrayList<>();int rotation,mode,mix=100;
    final ArrayList<int[]> branch=new ArrayList<>(),post=new ArrayList<>();
    final ArrayList<int[]> route=new ArrayList<>();
    final IdentityHashMap<int[],Anim> animation=new IdentityHashMap<>();
    final IdentityHashMap<int[],String> plates=new IdentityHashMap<>();
    JSONArray sources(){
        JSONArray a=new JSONArray();
        for(int[] node:route)a.put(plates.getOrDefault(node,""));
        return a;
    }
    boolean custom,bridge;
    int output;
    boolean motion=false;
    Layer(Project.Clip source,long start){clip=source.copy();at=start;clip.speed=100;clip.endRate=0;}
    long end(){return at+clip.duration();}
    // Interior keys use milliseconds relative to this overlay, so moving preserves timing.
    final TreeMap<Long,int[]> keys=new TreeMap<>();
    int interpolation;
    int keyMode,edge=50,track;
    float[] transform(long offset){
        int[] left={x,y,size,opacity},right={endX,endY,endSize,endOpacity};
        long a=0,b=clip.duration();
        if(motion){
            Map.Entry<Long,int[]> prev=keys.floorEntry(offset),next=keys.higherEntry(offset);
            if(prev!=null&&prev.getKey()<b){a=prev.getKey();left=prev.getValue();}
            if(next!=null&&next.getKey()<b){b=next.getKey();right=next.getValue();}
        }
        float t=motion?Math.max(0,Math.min(1,(offset-a)/(float)Math.max(1,b-a))):0;
        float k=interpolation==1?t:interpolation==2?(t>=1?1:0):t*t*(3-2*t);
        float[] result=new float[4];
        for(int i=0;i<4;i++)result[i]=left[i]+(right[i]-left[i])*k;
        return result;
    }
    void addKey(long offset){
        if(offset<=0||offset>=clip.duration()||keys.containsKey(offset))return;
        float[] t=transform(offset);
        keys.put(offset,new int[]{Math.round(t[0]),Math.round(t[1]),Math.round(t[2]),Math.round(t[3])});
    }
    float[] frame(long time){
        float[] v=transform(time-at);
        float a=v[3]/100f;
        if(time<at||time>=end())a=0;
        else if(fade>0)a*=Math.min(1,Math.min(time-at,end()-time)/(float)Math.min(fade,Math.max(1,clip.duration()/2)));
        return new float[]{v[0]/100f,-v[1]/100f,v[2]/100f,a};
    }
    JSONObject json()throws JSONException{
        JSONArray stops=new JSONArray();
        for(Map.Entry<Long,int[]> entry:keys.entrySet()){
            JSONArray arr=new JSONArray().put(entry.getKey());
            for(int v:entry.getValue())arr.put(v);
            stops.put(arr);
        }
        return new JSONObject().put("anim",Anim.save(this)).put("roto",roto.json()).put("secondary",secondary.json()).put("bridge",bridge).put("custom",custom).put("output",output).put("route",write(route)).put("plates",sources()).put("mode",mode).put("mix",mix).put("branch",write(branch)).put("post",write(post)).put("passes",write(passes)).put("rotation",rotation).put("keyMode",keyMode).put("edge",edge).put("track",track).put("keys",stops).put("interpolation",interpolation).put("clip",clip.json()).put("at",at).put("x",x).put("y",y).put("size",size)
            .put("opacity",opacity).put("motion",motion).put("endX",endX).put("endY",endY)
            .put("endSize",endSize).put("endOpacity",endOpacity).put("fade",fade);
    }
    Layer(JSONObject j)throws JSONException{
        roto.read(j.optJSONObject("roto"));secondary.read(j.optJSONObject("secondary"));bridge=j.optBoolean("bridge");rotation=j.optInt("rotation");
        custom=j.optBoolean("custom");output=j.optInt("output");read(j.optJSONArray("route"),route);
        Anim.load(this,j.optJSONArray("anim"));
        JSONArray platesJson=j.optJSONArray("plates");
        if(platesJson!=null)for(int i=0;i<route.size();i++){
            String uri=platesJson.optString(i,"");
            if(!uri.isEmpty())plates.put(route.get(i),uri);
        }
        mode=j.optInt("mode");mix=j.optInt("mix",100);
        read(j.optJSONArray("passes"),passes);read(j.optJSONArray("branch"),branch);read(j.optJSONArray("post"),post);
        keyMode=j.optInt("keyMode");edge=j.optInt("edge",50);track=j.optInt("track");interpolation=j.optInt("interpolation");
        if(track<0||track>4095||mode<0||mode>=Fork.modes.length||keyMode<0||keyMode>=Cutout.names.length)
            throw new JSONException("Invalid overlay settings");
        JSONArray stops=j.optJSONArray("keys");
        if(stops!=null)for(int i=0;i<stops.length();i++){
            JSONArray arr=stops.getJSONArray(i);
            keys.put(arr.getLong(0),new int[]{arr.getInt(1),arr.getInt(2),arr.getInt(3),arr.getInt(4)});
        }
        clip=new Project.Clip(j.getJSONObject("clip"));at=j.getLong("at");x=j.getInt("x");y=j.getInt("y");
        size=j.getInt("size");opacity=j.getInt("opacity");motion=j.getBoolean("motion");
        endX=j.getInt("endX");endY=j.getInt("endY");endSize=j.getInt("endSize");
        endOpacity=j.getInt("endOpacity");fade=j.getInt("fade");
    }
    static JSONArray write(List<int[]> list)throws JSONException{
        JSONArray stack=new JSONArray();
        for(int[] n:list){JSONArray row=new JSONArray();for(int x:n)row.put(x);stack.put(row);}
        return stack;
    }
    static void read(JSONArray stack,List<int[]> passes)throws JSONException{
        if(stack!=null)for(int i=0;i<stack.length();i++){
            JSONArray row=stack.getJSONArray(i);int[] pass=new int[row.length()];
            for(int k=0;k<pass.length;k++)pass[k]=row.getInt(k);
            passes.add(pass);
        }
    }
}
