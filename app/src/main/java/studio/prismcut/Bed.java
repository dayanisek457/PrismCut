package studio.prismcut;
import org.json.*;
final class Bed {
    Project.Clip clip;
    long at;
    Bed(Project.Clip c,long start){clip=c;at=start;}
    Bed(JSONObject j)throws JSONException{clip=new Project.Clip(j.getJSONObject("clip"));at=j.getLong("at");}
    JSONObject json()throws JSONException{return new JSONObject().put("clip",clip.json()).put("at",at);}
}
