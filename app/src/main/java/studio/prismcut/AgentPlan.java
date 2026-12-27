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
            .put("titles","Styles from zero "+Arrays.toString(Title.styles)).put("moves",Arrays.toString(Title.moves));
    }
    JSONObject inspect(int first)throws Exception{
        JSONArray clips=new JSONArray();long at=draft.start(first-1);
        for(int i=first-1;i<Math.min(draft.cuts.size(),first+19);i++){
            Clip c=draft.cuts.get(i);
            JSONObject info=new JSONObject().put("clip",i+1).put("start",at).put("duration",c.duration()).put("photo",c.still()).put("keyCount",c.keys.points.size()).put("motion",c.motion).put("fill",c.fill).put("turn",c.turn).put("flipX",c.flipX).put("flipY",c.flipY).put("captions",c.cues.size());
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
            case "layers":{
                JSONArray t=new JSONArray(),v=new JSONArray(),b=new JSONArray();
                int start=number(a,"first",1,100000)-1;
                for(int i=start;i<start+20;i++){
                    if(i<draft.titles.size()){
                        Title z=draft.titles.get(i);
                        t.put(new JSONObject().put("id",i+1).put("from",z.start).put("to",z.end).put("x",z.x).put("y",z.y).put("size",z.size));
                    }
                    if(i<draft.layers.size()){
                        Layer l=draft.layers.get(i);
                        v.put(new JSONObject().put("id",i+1).put("track",Tracks.video(l.track)).put("from",l.at).put("to",l.end())
                            .put("x",l.x).put("y",l.y).put("size",l.size).put("opacity",l.opacity).put("keyframed",!l.keys.isEmpty()));
                    }
                    if(i<draft.audio.size()){
                        Bed bed=draft.audio.get(i);
                        b.put(new JSONObject().put("id",i+1).put("at",bed.at).put("volume",bed.clip.gain));
                    }
                }
                return new JSONObject().put("titles",t).put("overlays",v).put("audio",b).put("music",draft.music!=null)
                    .put("musicGain",draft.musicGain).put("duck",draft.duck).put("captions",draft.burn).put("resolution",draft.resolution).put("fps",draft.fps);
            }
            case "layout":{
                check(Tracks.TEXT);
                int id=number(a,"id",0,draft.titles.size()),x=number(a,"x",0,100),y=number(a,"y",0,100),size=number(a,"size",2,32);
                Title t=id==0?draft.caption:draft.titles.get(id-1);
                t.x=x;t.y=y;t.size=size;
                summary=(id==0?"Caption style":"Title "+id)+" · position "+x+", "+y+" · size "+size+"%";break;
            }
            case "overlay":{
                int id=number(a,"id",1,draft.layers.size());
                Layer l=draft.layers.get(id-1);check(Tracks.video(l.track));
                if(!l.keys.isEmpty())throw new IllegalArgumentException("Overlay keyframes take precedence");
                int x=number(a,"x",-100,100),y=number(a,"y",-100,100),size=number(a,"size",5,160),alpha=number(a,"opacity",0,100);
                l.x=x;l.y=y;l.size=size;l.opacity=alpha;
                summary="Overlay "+id+" · position "+x+", "+y+" · size "+size+"% · opacity "+alpha+"%";break;
            }
            case "mix":{
                int id=number(a,"id",0,draft.audio.size()),gain=number(a,"volume",0,id==0?100:150),fade=number(a,"fadeMs",0,5000);
                if(id==0){
                    check(Tracks.MUSIC);
                    if(draft.music==null)throw new IllegalArgumentException("No music track");
                    draft.duck=number(a,"duck",0,100);draft.musicGain=gain;draft.musicFade=fade;
                }else{
                    check(Tracks.AUDIO);Clip bed=draft.audio.get(id-1).clip;bed.gain=gain;bed.soundFade=fade;
                }
                summary=(id==0?"Music · duck "+draft.duck+"%":"Audio bed "+id)+" · volume "+gain+"% · fade "+fade+" ms";break;
            }
            case "keyframe":{
                check(Tracks.MAIN);
                int id=number(a,"clip",1,draft.cuts.size());Clip c=draft.cuts.get(id-1);
                if(c.motion||c.endRate!=0)throw new IllegalArgumentException("Existing motion or speed ramp");
                int t=number(a,"offset",0,c.duration()-1),z=number(a,"zoom",10,400),x=number(a,"x",-100,100),y=number(a,"y",-100,100),angle=number(a,"degrees",-180,180);
                int[] key=c.keys.insert(c.sourceAt(t));key[0]=z;key[1]=x;key[2]=y;key[3]=angle;
                summary="Clip "+id+" · key at +"+t+" ms · "+z+"% · position "+x+", "+y+" · "+angle+"°";break;
            }
            case "copy_grade":{
                check(Tracks.MAIN);
                int src=number(a,"source",1,draft.cuts.size()),from=number(a,"first",1,draft.cuts.size()),to=number(a,"last",from,draft.cuts.size());
                Clip grade=draft.cuts.get(src-1);
                for(int i=from;i<=to;i++)if(i!=src)draft.cuts.get(i-1).copyTree(grade);
                summary="Replace grades on clips "+from+"–"+to+" with clip "+src+" grade";break;
            }
            case "output":{
                check(Tracks.MAIN);
                int res=number(a,"resolution",720,2160),fps=number(a,"fps",0,60);
                if(!Arrays.asList(720,1080,2160).contains(res)||!Arrays.asList(0,24,25,30,50,60).contains(fps))throw new IllegalArgumentException("Unsupported format");
                draft.resolution=res;draft.fps=fps;
                summary="Output "+res+"p · "+(fps==0?"auto":fps+" fps");break;
            }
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
            case "framing":{
                check(Tracks.MAIN);
                int first=number(a,"first",1,draft.cuts.size()),last=number(a,"last",first,draft.cuts.size());
                int rotation=number(a,"quarterTurns",0,3);
                boolean fill=number(a,"fill",0,1)==1,x=number(a,"mirrorX",0,1)==1,y=number(a,"mirrorY",0,1)==1;
                for(int n=first;n<=last;n++){
                    Clip c=draft.cuts.get(n-1);c.turn=rotation*90;c.flipX=x;c.flipY=y;c.fill=fill;
                }
                summary="Clips "+first+"–"+last+" · "+(fill?"fill":"fit")+" · "+rotation*90+"°"+(x?" mirror X":"")+(y?" mirror Y":"");break;
            }
            case "text_motion":{
                check(Tracks.TEXT);
                int id=number(a,"id",0,draft.titles.size()),in=number(a,"in",0,Title.moves.length-1),out=number(a,"out",0,Title.moves.length-1);
                int ms=number(a,"inMs",50,2500),exit=number(a,"outMs",50,2500);
                Title t=id==0?draft.caption:draft.titles.get(id-1);
                t.enter=in;t.exit=out;t.ms=ms;t.outMs=exit;
                summary=(id==0?"Captions":"Title "+id)+" · "+Title.moves[in]+" "+ms+" ms / "+Title.moves[out]+" "+exit+" ms";break;
            }
            case "caption_style":{
                check(Tracks.TEXT);
                int style=number(a,"style",0,Title.styles.length-1),words=number(a,"words",0,10);
                boolean burn=number(a,"burn",0,1)==1;
                draft.caption.preset(style);draft.burn=burn;draft.wordMode=words==1;
                if(words>1)for(Clip c:draft.cuts){
                    List<Cue> lines=Cue.regroup(c.cues,words);c.cues.clear();c.cues.addAll(lines);
                }
                summary="Captions · "+Title.styles[style]+" · "+(burn?"visible":"hidden")+" · "+(words==0?"lines":words+" words");break;
            }
            case "adjust_range":
            case "adjust":{
                check(Tracks.MAIN);int n=number(a,"clip",1,draft.cuts.size());
                int last=tool.equals("adjust_range")?number(a,"last",n,draft.cuts.size()):n;
                int i=Arrays.asList(params).indexOf(a.getString("parameter"));
                if(i<0)throw new IllegalArgumentException("Unknown parameter");
                int v=number(a,"value",low(i),high[i]);
                for(Clip c:draft.cuts.subList(n-1,last)){
                if(c.still()&&(i==6||i==15))throw new IllegalArgumentException("No photo audio");
                if(i==5&&!c.keys.points.isEmpty())throw new IllegalArgumentException("Zoom is keyframed");
                }
                for(Clip c:draft.cuts.subList(n-1,last))switch(i){
                    case 5->c.zoom=v;case 6->c.gain=v;case 7->c.style=v;case 8->c.intensity=v;
                    case 9->c.transition=v;case 10->c.fade=v;case 11->c.sharpen=v;case 12->c.glow=v;
                    case 13->c.grain=v;case 14->c.noise=v;case 15->c.soundFade=v;default->c.grade[i]=v;
                }
                summary="Clip "+n+(last==n?"":"–"+last)+" · "+params[i]+" → "+(i==7?Clip.styles[v]:i==9?Clip.transitions[v]:v);break;
            }
            default:throw new IllegalArgumentException("Unknown tool");
        }
        edits.add(summary);
        return new JSONObject().put("draft",summary);
    }
}
