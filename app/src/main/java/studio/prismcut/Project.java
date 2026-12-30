package studio.prismcut;

import java.util.*;
import org.json.*;

/** All stored times are milliseconds. A clip's in/out are source times, the cursor is timeline time. */
final class Project {
    static final int EXP=0, CONTRAST=1, SAT=2, TEMP=3, TINT=4, BLACK=5, MID=6, WHITE=7,
        VIGNETTE=8, SHADOW_X=9, MID_X=11, LIGHT_X=13, OFFSET_X=15, OFFSET=17, CURVE=18, HUE=21, WIDTH=22, WINDOW=23, CX=24, CY=25, RADIUS=26, MIX=27, SAT_MIN=28, SAT_CUT=29, LUM_MIN=30, LUM_CUT=31, SOFT=32, INVERT=33, RED=34, GREEN=37, BLUE=40, COUNT=43;
    static final class Clip {
        Clip aligned; // Playback snapshot only. Never persisted or put into the bin.
        int bus,pan,mapping;String child="";
        String uri="", name="", mime="", title="";
        final ArrayList<Cue> cues=new ArrayList<>();int voice;
    int stem=0,rx=0,ry=0,rw=12,rh=12,ex=0,ey=0;
        String lut="";int amount=100,endRate;long rampIn,rampOut;
        long length, in, out;
        final int[] strip=new int[5];final Lens lens=new Lens();
        static final String[] styles={"None","Indigo & peach","Poster print","Negative","CRT lines","Sepia","Mirror","Water ripple","Neon edges","Bleach bypass","Thermal"};
        final SubjectMask mask=new SubjectMask();
        int style,intensity=100,subject,backdrop,threshold=50;
        int skin,noise,motionMode,soundFade,blur,grain,sharpen,glow,pixel,fringe;
        int speed=100, gain=100, turn, zoom=100, fade, textY=78, textSize=6, panX, panY;
        static final String[] transitions={"Dip to black","Dip to white","Slide left","Slide up","Zoom fade","Slide right","Slide down","Whirl","Pull back","Squeeze","Tilt","Diagonal drift","Bounce zoom",
        "Diagonal rise","Reverse drift","Spin out","Elastic slide","Zoom twist","Side fold"};
        boolean flipX,flipY,motion;
        int endZoom=120,endPanX,endPanY,transition;
        final Keys keys=new Keys();
        boolean animated(){return motion||!keys.points.isEmpty();}
        float[] pose(long us){
            if(!keys.points.isEmpty())return keys.at(sourceAt(us/1000));
            float[] a=camera(us);return new float[]{100*a[0],100*a[1],-100*a[2],0,100,0};
        }
        float[] camera(long localUs){
            if(!motion)return new float[]{1,0,0};
            float t=Math.max(0,Math.min(1,localUs/(1000f*Math.max(1,duration()))));
            float k=t*t*(3-2*t);
            return new float[]{(zoom+(endZoom-zoom)*k)*.01f,(panX+(endPanX-panX)*k)*.01f,-(panY+(endPanY-panY)*k)*.01f};
        }
        boolean fill,flow;boolean ai;boolean repair,gan;int stability;
        int[] grade=new int[COUNT];
        final ArrayList<int[]> nodes=new ArrayList<>(Collections.singletonList(grade));
        int activeNode=0, disabled=0;
        void selectNode(int n){activeNode=n;grade=nodes.get(n);}
        void addNode(){if(nodes.size()<6){nodes.add(new int[COUNT]);selectNode(nodes.size()-1);}}
        void removeNode(){
            if(nodes.size()<=1)return;
            nodes.remove(activeNode);
            int lower=(1<<activeNode)-1;
            disabled=(disabled&lower)|((disabled>>1)&~lower);
            selectNode(Math.min(activeNode,nodes.size()-1));
        }
        void replaceGrade(int[] src){disabled&=~(1<<activeNode);System.arraycopy(src,0,grade,0,COUNT);}
        void copyTree(Clip from){
            if(from==this)return;
            nodes.clear();for(int[] a:from.nodes)nodes.add(a.clone());
            disabled=from.disabled;selectNode(from.activeNode);
        }
        boolean still(){ return mime.startsWith("image/"); }
        long duration(){return Math.max(1,timelineOffset(out));}
        long timelineOffset(long source){
            return endRate==0?Math.round((source-in)*100.0/speed):new Ramp(this).duration(in,source);
        }
        long sourceAt(long offset){return endRate==0?in+Math.round(offset*speed/100.0):new Ramp(this).source(in,out,offset);}
        Clip(){}
        Clip(JSONObject j) throws JSONException {
            JSONArray settings=j.optJSONArray("strip");
            if(settings!=null)for(int i=0;i<strip.length;i++)strip[i]=settings.optInt(i);
            mask.read(j.optJSONObject("subjectMask"));
            subject=j.optInt("subject");backdrop=j.optInt("backdrop");threshold=j.optInt("threshold",50);
            if(subject<0||subject>=Cutout.names.length||backdrop<0||backdrop>=SubjectMask.looks.length||threshold<0||threshold>100)
                throw new JSONException("Invalid subject mask");
            style=Math.max(0,Math.min(styles.length-1,j.optInt("style")));
            intensity=Math.max(0,Math.min(100,j.optInt("intensity",100)));
            lens.read(j.optJSONArray("lens"));skin=j.optInt("skin");noise=j.optInt("noise");motionMode=j.optInt("motionMode");soundFade=j.optInt("soundFade");blur=j.optInt("blur");grain=j.optInt("grain");
            sharpen=j.optInt("sharpen");glow=j.optInt("glow");pixel=j.optInt("pixel");fringe=j.optInt("fringe");
            bus=j.optInt("bus");pan=j.optInt("pan");mapping=j.optInt("mapping");child=j.optString("child");
            if(bus<0||bus>3||Math.abs((long)pan)>100||mapping<0||mapping>5)throw new JSONException("Invalid audio route");
            uri=j.getString("uri"); name=j.getString("name"); mime=j.getString("mime");
            length=j.getLong("length"); in=j.getLong("in"); out=j.getLong("out");
            voice=j.optInt("voice");
        stem=j.optInt("stem",0);rx=j.optInt("rx",0);ry=j.optInt("ry",0);rw=j.optInt("rw",12);rh=j.optInt("rh",12);ex=j.optInt("ex",0);ey=j.optInt("ey",0);
            JSONArray subtitles=j.optJSONArray("cues");
            if(subtitles!=null)for(int i=0;i<subtitles.length();i++)cues.add(new Cue(subtitles.getJSONArray(i)));
            lut=j.optString("lut","");amount=j.optInt("amount",100);
            endRate=j.optInt("endRate");rampIn=j.optLong("rampIn");rampOut=j.optLong("rampOut");
            speed=j.getInt("speed"); gain=j.getInt("gain"); turn=j.getInt("turn");
            keys.read(j);flipX=j.optBoolean("flipX");flipY=j.optBoolean("flipY");motion=j.optBoolean("motion");
            endZoom=j.optInt("endZoom",120);endPanX=j.optInt("endPanX");endPanY=j.optInt("endPanY");transition=j.optInt("transition");
            zoom=j.getInt("zoom"); flow=j.optBoolean("flow");ai=j.optBoolean("ai");repair=j.optBoolean("repair");gan=j.optBoolean("gan");stability=j.optInt("stability");fill=j.getBoolean("fill"); fade=j.getInt("fade");
            title=j.getString("title"); textY=j.getInt("textY"); textSize=j.getInt("textSize");
            panX=j.optInt("panX"); panY=j.optInt("panY");
            JSONArray chain=j.optJSONArray("nodes");
            if(chain==null)chain=new JSONArray().put(j.getJSONArray("grade"));
            nodes.clear();
            for(int n=0;n<chain.length();n++){
                JSONArray a=chain.getJSONArray(n);int[] values=new int[COUNT];
                for(int i=0;i<COUNT;i++)values[i]=a.optInt(i);
                nodes.add(values);
            }
            if(nodes.isEmpty())nodes.add(new int[COUNT]);
            disabled=j.optInt("disabled");selectNode(Math.max(0,Math.min(nodes.size()-1,j.optInt("activeNode"))));
            if(transition<0||transition>=transitions.length)transition=0;
            if(endRate!=0&&(endRate<25||endRate>400))throw new JSONException("Invalid ramp speed");
            if(in<0||out>length||out<=in||speed<25||speed>400) throw new JSONException("Invalid clip range");
        }
        JSONObject json() throws JSONException {
            JSONArray chain=new JSONArray();
            for(int[] values:nodes){JSONArray a=new JSONArray();for(int v:values)a.put(v);chain.put(a);}
            JSONArray settings=new JSONArray();for(int n:strip)settings.put(n);
            JSONArray subtitles=new JSONArray();for(Cue cue:cues)subtitles.put(cue.json());
            return new JSONObject().put("lens",lens.save()).put("bus",bus).put("mapping",mapping).put("pan",pan).put("child",child).put("cues",subtitles).put("voice",voice)
            .put("stem",stem).put("rx",rx).put("ry",ry).put("rw",rw).put("rh",rh).put("ex",ex).put("ey",ey).put("strip",settings).put("subjectMask",mask.json()).put("subject",subject).put("backdrop",backdrop).put("threshold",threshold).put("style",style).put("intensity",intensity).put("skin",skin).put("noise",noise).put("motionMode",motionMode).put("soundFade",soundFade).put("blur",blur).put("grain",grain)
                .put("sharpen",sharpen).put("glow",glow).put("pixel",pixel).put("fringe",fringe).put("uri",uri).put("name",name).put("mime",mime)
                .put("length",length).put("in",in).put("out",out).put("speed",speed).put("endRate",endRate).put("rampIn",rampIn).put("rampOut",rampOut).put("lut",lut).put("amount",amount)
                .put("gain",gain).put("turn",turn).put("zoom",zoom).put("flow",flow).put("ai",ai).put("repair",repair).put("gan",gan).put("stability",stability).put("fill",fill)
                .put("keys",keys.json()).put("handles",new JSONArray(keys.handles)).put("ease",keys.easing).put("flipX",flipX).put("flipY",flipY).put("motion",motion).put("endZoom",endZoom).put("endPanX",endPanX).put("endPanY",endPanY).put("transition",transition)
                .put("fade",fade).put("title",title).put("textY",textY).put("textSize",textSize)
                .put("panX",panX).put("panY",panY).put("nodes",chain).put("disabled",disabled).put("activeNode",activeNode);
        }
        Clip copy(){try{return new Clip(json());}catch(JSONException ex){throw new IllegalStateException(ex);}}
    }

    final Studio studio=new Studio();
    final Tracks tracks=new Tracks();
    String name="Untitled film";
    int mbps=0, codec=0, fps=0;
    int duck=0,shape=0, resolution=720, selected=0, musicGain=25, musicFade=1000;
    long cursor, musicStart;
    Clip music;
    final ArrayList<Clip> bin=new ArrayList<>(), cuts=new ArrayList<>();
    final ArrayList<Title> titles=new ArrayList<>();
    Title caption=new Title().preset(5);
    boolean hasTitles(){for(Title t:titles)if(!t.hidden&&t.start<total())return true;return false;}
    final TreeSet<Long> markers=new TreeSet<>();
    Clip current(){return cuts.isEmpty()?null:cuts.get(selected);}
    int width(){return shape==0?resolution*16/9:shape==4?resolution*4/3:shape==5?resolution*3/2:resolution;}
    int height(){return shape==1?resolution*16/9:shape==3?resolution*5/4:resolution;}
    long start(int n){long t=0; for(int i=0;i<n;i++)t+=cuts.get(i).duration();return t;}
    long total(){return start(cuts.size());}
    void seek(long ms){
        cursor=Math.max(0,Math.min(ms,total()));
        selected=0; long t=0;
        while(selected+1<cuts.size() && (t+=cuts.get(selected).duration())<=cursor)selected++;
    }
    void select(int i){selected=Math.max(0,Math.min(cuts.size()-1,i)); cursor=start(selected);}
    void append(Clip c){cuts.add(c.copy());select(cuts.size()-1);}
    void insert(Clip incoming,boolean replace){
        Clip next=incoming.copy();
        if(cuts.isEmpty()){append(next);return;}
        if(replace){cuts.set(selected,next);select(selected);return;}
        if(cursor==total()){append(next);return;}
        int point=selected;
        if(cursor!=start(point)){
            if(cut(0))point=selected;
            else if(cursor-start(point)>current().duration()/2)point++;
        }
        cuts.add(point,next);select(point);
    }
    boolean cut(int direction){
        Clip c=current(); if(c==null)return false;
        long pos=c.sourceAt(cursor-start(selected));
        if(pos-c.in<80||c.out-pos<80)return false;
        if(direction<0){c.in=pos;select(selected);}
        else if(direction>0){c.out=pos;seek(start(selected)+c.duration()-1);}
        else {
            Clip tail=c.copy(); c.out=pos; tail.in=pos;
            cuts.add(selected+1,tail); select(selected+1);
        }
        return true;
    }
    void move(int delta){
        int next=selected+delta;
        if(next>=0&&next<cuts.size()){Collections.swap(cuts,selected,next);select(next);}
    }
    void remove(){if(current()!=null){cuts.remove(selected);select(selected);}}
    final ArrayList<Layer> layers=new ArrayList<>();
    final ArrayList<Bed> audio=new ArrayList<>();
    int highest(){int n=0;for(Layer l:layers)n=Math.max(n,l.track);return n;}
    boolean wordMode;
    boolean hideLayers,hdr,burn=true;boolean master;
    boolean monitor,patches;
    float[] response;
    int red=1000,green=1000,blue=1000;
    boolean metadata,p3=true;
    int nits=1000,black=50,cll=1000,fall=400;
    int ev=0,knee=75,peak=1000,chroma=100;
    boolean layered(){return !hideLayers&&!layers.isEmpty()&&layers.get(0).at<total();}
    Layer layerAt(long ms){return layerAt(ms,0);}
    Layer layerAt(long ms,int track){for(Layer l:layers)if(l.track==track&&ms>=l.at&&ms<l.end())return l;return null;}
    boolean place(Layer l,long start){
        long limit=total();
        for(Layer other:layers)if(other!=l&&other.track==l.track){
            if(other.at<=start&&other.end()>start)return false;
            if(other.at>start)limit=Math.min(limit,other.at);
        }
        if(start<0||limit-start<80)return false;
        l.at=start;l.clip.out=Math.min(l.clip.out,l.clip.in+limit-start);
        if(!layers.contains(l))layers.add(l);
        layers.sort(Comparator.comparingLong(a->a.at));return true;
    }
    String save(){
        try{
            JSONArray b=new JSONArray(),t=new JSONArray(),m=new JSONArray();
            for(Clip c:bin)b.put(c.json()); for(Clip c:cuts)t.put(c.json());
            for(long x:markers)m.put(x);
            JSONObject j=new JSONObject().put("ripple",tracks.ripple).put("locks",new JSONArray(tracks.locks)).put("studio",studio.json()).put("name",name).put("bin",b).put("cuts",t)
                .put("mbps",mbps).put("codec",codec).put("fps",fps).put("shape",shape).put("resolution",resolution).put("cursor",cursor)
                .put("duck",duck).put("marks",m).put("gain",musicGain).put("fade",musicFade).put("at",musicStart);
            JSONArray titlesJson=new JSONArray();for(Title title:titles)titlesJson.put(title.json());
            j.put("titles",titlesJson).put("caption",caption.json());
            JSONArray beds=new JSONArray();for(Bed bed:audio)beds.put(bed.json());j.put("audio",beds);
            JSONArray v2=new JSONArray();for(Layer l:layers)v2.put(l.json());
            j.put("hdr",hdr).put("master",master)
                .put("metadata",metadata).put("p3",p3).put("nits",nits).put("black",black).put("cll",cll).put("fall",fall)
            .put("ev",ev).put("knee",knee).put("peak",peak).put("chroma",chroma).put("wordMode",wordMode).put("burn",burn).put("layers",v2).put("hideLayers",hideLayers);
            if(music!=null)j.put("music",music.json());
            return j.toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    static Project load(String s) throws JSONException {
        JSONObject j=new JSONObject(s); Project p=new Project();
        p.tracks.read(j);p.studio.read(j.optJSONObject("studio"));p.name=j.getString("name");p.mbps=j.optInt("mbps");p.codec=j.optInt("codec");p.fps=j.optInt("fps"); p.shape=j.getInt("shape");p.resolution=j.getInt("resolution");
        if(p.shape<0||p.shape>5||p.resolution<=0||p.resolution>8192)throw new JSONException("Invalid canvas size");
        JSONArray b=j.getJSONArray("bin"),t=j.getJSONArray("cuts"),m=j.getJSONArray("marks");
        for(int i=0;i<b.length();i++)p.bin.add(new Clip(b.getJSONObject(i)));
        for(int i=0;i<t.length();i++)p.cuts.add(new Clip(t.getJSONObject(i)));
        for(int i=0;i<m.length();i++)p.markers.add(m.getLong(i));
        p.duck=j.optInt("duck");p.musicGain=j.getInt("gain");p.musicFade=j.getInt("fade");p.musicStart=j.getLong("at");
        JSONArray beds=j.optJSONArray("audio");if(beds!=null)for(int i=0;i<beds.length();i++)p.audio.add(new Bed(beds.getJSONObject(i)));
        JSONArray layers=j.optJSONArray("layers");if(layers!=null)for(int i=0;i<layers.length();i++)p.layers.add(new Layer(layers.getJSONObject(i)));
        JSONArray titlesJson=j.optJSONArray("titles");
        if(titlesJson!=null)for(int i=0;i<titlesJson.length();i++)p.titles.add(new Title(titlesJson.getJSONObject(i)));
        if(j.has("caption"))p.caption=new Title(j.getJSONObject("caption"));
        p.hdr=j.optBoolean("hdr");p.master=j.optBoolean("master");
        p.metadata=j.optBoolean("metadata");p.p3=j.optBoolean("p3",true);
        p.nits=j.optInt("nits",1000);p.black=j.optInt("black",50);p.cll=j.optInt("cll",1000);p.fall=j.optInt("fall",400);
        p.ev=j.optInt("ev",0);p.knee=j.optInt("knee",75);p.peak=j.optInt("peak",1000);p.chroma=j.optInt("chroma",100);p.wordMode=j.optBoolean("wordMode");p.burn=j.optBoolean("burn",true);
        p.hideLayers=j.optBoolean("hideLayers");
        if(j.has("music"))p.music=new Clip(j.getJSONObject("music"));
        p.seek(j.getLong("cursor")); return p;
    }
}
