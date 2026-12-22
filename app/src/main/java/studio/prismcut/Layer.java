package studio.prismcut;
import org.json.*;
import java.util.*;

/** One silent V2 shot. Coordinates use a -100 to 100 frame, independent of resolution. */
final class Layer {
    Project.Clip clip;
    long at;
    int x=54,y=-54,size=38,opacity=100,endX=54,endY=-54,endSize=38,endOpacity=100,fade=0;
    boolean motion=false;
    Layer(Project.Clip source,long start){clip=source.copy();at=start;clip.speed=100;}
    long end(){return at+clip.duration();}
    float[] frame(long time){
        float t=Math.max(0,Math.min(1,(time-at)/(float)Math.max(1,clip.duration())));
        float k=motion?t*t*(3-2*t):0;
        float a=(opacity+(endOpacity-opacity)*k)/100f;
        if(time<at||time>=end())a=0;
        else if(fade>0)a*=Math.min(1,Math.min(time-at,end()-time)/(float)Math.min(fade,Math.max(1,clip.duration()/2)));
        return new float[]{(x+(endX-x)*k)/100f,-(y+(endY-y)*k)/100f,(size+(endSize-size)*k)/100f,a};
    }
    JSONObject json()throws JSONException{
        return new JSONObject().put("clip",clip.json()).put("at",at).put("x",x).put("y",y).put("size",size)
            .put("opacity",opacity).put("motion",motion).put("endX",endX).put("endY",endY)
            .put("endSize",endSize).put("endOpacity",endOpacity).put("fade",fade);
    }
    Layer(JSONObject j)throws JSONException{
        clip=new Project.Clip(j.getJSONObject("clip"));at=j.getLong("at");x=j.getInt("x");y=j.getInt("y");
        size=j.getInt("size");opacity=j.getInt("opacity");motion=j.getBoolean("motion");
        endX=j.getInt("endX");endY=j.getInt("endY");endSize=j.getInt("endSize");
        endOpacity=j.getInt("endOpacity");fade=j.getInt("fade");
    }
}
