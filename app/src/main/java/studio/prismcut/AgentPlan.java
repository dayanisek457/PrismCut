package studio.prismcut;
import org.json.*;
import java.util.*;
import static studio.prismcut.Project.*;

/** No Android context, paths, filenames, transcript, credentials or arbitrary execution exposed to tools. */
final class AgentPlan {
    final Project draft;
    final String original;
    final List<String> edits=new ArrayList<>();
    static final List<String> ratios=Arrays.asList("16:9","9:16","1:1","4:5","4:3","3:2");
    static final String[] params={"exposure","contrast","saturation","warmth","tint","zoom","volume","look","strength","transition","fadeMs","sharpen","glow","grain","denoise","audioFadeMs"};
    static final int[] high={100,100,100,100,100,300,150,Clip.styles.length-1,100,Clip.transitions.length-1,2000,100,100,100,100,3000};
    static int low(int i){return i<5?-100:i==5?100:0;}
    AgentPlan(Project source)throws Exception{original=source.save();draft=Project.load(original);}
    static JSONObject context()throws Exception{
        JSONObject limits=new JSONObject();
        for(int i=0;i<params.length;i++)limits.put(params[i],low(i)+".."+high[i]);
        return new JSONObject().put("limits",limits).put("ranges",limits+" exposure 50 per stop. Look IDs from zero "+Arrays.toString(Clip.styles)
            +". Transition IDs from zero "+Arrays.toString(Clip.transitions)+". Set fadeMs to enable clip edges.")
            .put("titles","Styles from zero "+Arrays.toString(Title.styles));
    }
    JSONObject inspect(int first)throws Exception{
        JSONArray clips=new JSONArray();long at=draft.start(first-1);
        for(int i=first-1;i<Math.min(draft.cuts.size(),first+19);i++){
            Clip c=draft.cuts.get(i);
            JSONObject info=new JSONObject().put("clip",i+1).put("start",at).put("duration",c.duration()).put("photo",c.still());
            int[] values={c.grade[0],c.grade[1],c.grade[2],c.grade[3],c.grade[4],c.zoom,c.gain,c.style,c.intensity,c.transition,c.fade,c.sharpen,c.glow,c.grain,c.noise,c.soundFade};
            for(int j=0;j<params.length;j++)info.put(params[j],values[j]);
            clips.put(info);at+=c.duration();
        }
        return new JSONObject().put("duration",draft.total()).put("selected",draft.selected+1).put("playhead",draft.cursor)
            .put("ratio",ratios.get(draft.shape)).put("locked",new JSONArray(draft.tracks.locks)).put("hdr",draft.hdr)
            .put("count",draft.cuts.size()).put("clips",clips).put("titles",draft.titles.size()).put("markers",draft.markers.size());
    }
    static int number(JSONObject a,String k,long min,long max){
        Object o=a.opt(k);
        if(o instanceof Number n&&n.doubleValue()==n.intValue()&&n.intValue()>=min&&n.intValue()<=max)return n.intValue();
        throw new IllegalArgumentException(k+" must be an integer in "+min+".."+max);
    }
    void check(String lane){
        if(draft.tracks.locks.contains(lane))throw new IllegalArgumentException(lane+" locked");
        if(draft.hdr&&!lane.equals(Tracks.MARK))throw new IllegalArgumentException("Only markers on HDR projects");
    }
    JSONObject run(String tool,JSONObject a)throws Exception{
        long total=draft.total();String summary;
        switch(tool){
            case "inspect":return inspect(number(a,"first",1,draft.cuts.size()));
            case "marker":{
                check(Tracks.MARK);int ms=number(a,"ms",0,total-1);
                if(!draft.markers.add((long)ms))return new JSONObject().put("alreadyPresent",true);
                summary="Marker at "+ms+" ms";break;
            }
            case "split":{
                check(Tracks.MAIN);int ms=number(a,"ms",1,total-1);long old=draft.cursor;
                draft.seek(ms);Clip c=draft.current();
                if(c.endRate!=0||c.speed!=100||!draft.cut(0)){
                    draft.seek(old);throw new IllegalArgumentException("Split requires normal speed and 80 ms either side");
                }
                draft.seek(old);summary="Split at "+ms+" ms";break;
            }
            case "canvas":{
                check(Tracks.MAIN);int ratio=ratios.indexOf(a.getString("ratio"));
                if(ratio<0)throw new IllegalArgumentException("Invalid aspect ratio");
                draft.shape=ratio;summary="Canvas "+ratios.get(ratio);break;
            }
            case "title":{
                check(Tracks.TEXT);String text=a.getString("text").trim();
                if(text.isEmpty()||text.length()>240)throw new IllegalArgumentException("Title length must be 1–240");
                int start=number(a,"start",0,total-1),end=number(a,"end",start+1,total),style=number(a,"style",0,Title.styles.length-1);
                draft.titles.add(new Title(text,start,end).preset(style));
                summary=Title.styles[style]+" “"+text+"” "+start+"–"+end+" ms";break;
            }
            case "adjust":{
                check(Tracks.MAIN);int n=number(a,"clip",1,draft.cuts.size());Clip c=draft.cuts.get(n-1);
                int i=Arrays.asList(params).indexOf(a.getString("parameter"));
                if(i<0)throw new IllegalArgumentException("Unknown parameter");
                int v=number(a,"value",low(i),high[i]);
                if(c.still()&&(i==6||i==15))throw new IllegalArgumentException("No photo audio");
                if(i==5&&!c.keys.points.isEmpty())throw new IllegalArgumentException("Zoom is keyframed");
                switch(i){
                    case 5->c.zoom=v;case 6->c.gain=v;case 7->c.style=v;case 8->c.intensity=v;
                    case 9->c.transition=v;case 10->c.fade=v;case 11->c.sharpen=v;case 12->c.glow=v;
                    case 13->c.grain=v;case 14->c.noise=v;case 15->c.soundFade=v;default->c.grade[i]=v;
                }
                summary="Clip "+n+" · "+params[i]+" → "+(i==7?Clip.styles[v]:i==9?Clip.transitions[v]:v);break;
            }
            default:throw new IllegalArgumentException("Unknown tool");
        }
        edits.add(summary);
        return new JSONObject().put("draft",summary);
    }
}
