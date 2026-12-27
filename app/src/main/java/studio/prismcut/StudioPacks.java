package studio.prismcut;
import java.util.*;
import studio.prismcut.Icon.Mark;
import studio.prismcut.Project.Clip;

/** Local recipes produce ordinary editable layers, grades and source-time keys. */
final class StudioPacks {
    final Editor e;
    StudioPacks(Editor editor){e=editor;}
    static final String[] looks={"Dune silk","Blue hour","Citrus flash","Muted clay","Glacier","Paper white","Soft rose","Midnight ink",
        "Harbour fog","Copper film","High noon","Lavender haze","Carbon print","Pearl grey","Deep pine","Sunlit skin"};
    static final int[][] recipes={
        {5,9,-14,18,3,7,4,-8,17},{-6,19,-9,-24,8,-4,2,-9,24},{5,20,27,13,-8,-7,4,8,7},{2,4,-31,17,8,13,0,-13,15},
        {6,13,-13,-22,-5,2,6,6,11},{9,-7,-24,2,1,7,7,-4,0},{4,-12,-8,6,15,12,4,-7,8},{-12,32,-32,-12,6,-13,-3,5,39},
        {3,-19,-33,-8,-3,17,2,-16,13},{-2,25,11,24,7,-6,3,-13,28},{8,14,9,7,-4,-5,0,9,0},{3,-11,-11,-11,19,14,7,-12,18},
        {-2,36,-100,0,0,-11,3,9,29},{6,-10,-100,0,0,12,6,-10,6},{-6,21,-8,-7,-16,-7,1,-12,31},{4,5,3,10,3,3,4,-7,8}};
    static final String[] labels={"Swipe up ↑","Save this","Follow for more","Watch next →","Link in bio","Tap to pause",
        "Before","After","Step 01","Step 02","Step 03","Final result","Pro tip","Quick fix","Myth","Fact","In stock","New drop",
        "Limited edition","Shop now →","Behind the scenes","Day one","Live demo","Sound on"};
    static final int[] palette={0xffffca65,0xff89f1d3,0xffff907e,0xffb6baff,0xffc7fa7a,0xff92d9ff};
    static Title badge(int i,long at,long end){
        Title t=new Title(labels[i],at,end);
        t.size=5;t.y=70;t.font=1;t.ink=0xff12141b;t.box=palette[i%6];t.shade=98;
        t.round=i%2==0?90:15;t.shadow=0;t.enter=new int[]{2,4,6,8,9,10}[i%6];t.exit=1;t.ms=260;t.outMs=180;
        return t;
    }
    static final String[] motions={"Double push","Glide left","Glide right","Lift reveal","Drop reveal","Breathing lens","Dutch sway","Snap and hold"};
    // Relative time in thousandths, zoom, horizontal and vertical pan, rotation.
    static final int[][][] paths={
        {{0,100,0,0,0},{250,115,0,0,0},{500,115,0,0,0},{750,132,0,0,0},{1000,132,0,0,0}},
        {{0,125,18,0,0},{500,135,0,0,0},{1000,125,-18,0,0}},
        {{0,125,-18,0,0},{500,135,0,0,0},{1000,125,18,0,0}},
        {{0,130,0,22,0},{700,120,0,-10,0},{1000,100,0,0,0}},
        {{0,130,0,-22,0},{700,120,0,10,0},{1000,100,0,0,0}},
        {{0,100,0,0,0},{500,112,0,0,0},{1000,100,0,0,0}},
        {{0,122,0,0,-4},{500,114,0,0,0},{1000,122,0,0,4}},
        {{0,100,0,0,0},{110,138,0,0,0},{200,126,0,0,0},{1000,126,0,0,0}}};
    static TreeMap<Long,int[]> punches(Clip c,SortedSet<Long> points){
        TreeMap<Long,int[]> keys=new TreeMap<>();
        long next=c.in;
        for(long point:points){
            if(point<next||point+400>=c.out)continue;
            long end=Math.min(point+1400,c.out-1);
            for(long t:new long[]{point,point+150,end-180,end})
                keys.put(t,new int[]{t==point||t==end?100:119,0,0,0,100,0});
            next=end+450;
        }
        return keys;
    }
    void camera(CreativeHub h,int i){
        Project p=e.p;Clip c=p.current();
        if(c.motion||!c.keys.points.isEmpty()){e.toast("Clear existing motion in Motion first");return;}
        TreeMap<Long,int[]> keys=new TreeMap<>();
        if(i>=0){
            for(int[] step:paths[i])keys.put(c.in+(c.out-c.in-1)*step[0]/1000,new int[]{step[1],step[2],step[3],step[4],100,0});
        }else{
            TreeSet<Long> points=new TreeSet<>();
            if(i==-1){
                for(Cue q:c.cues)points.add(q.from);
            }else{
                long start=p.start(p.selected);
                for(long m:p.markers)if(m>=start&&m<start+c.duration())points.add(c.sourceAt(m-start));
            }
            keys.putAll(punches(c,points));
        }
        if(keys.isEmpty()){e.toast(i==-1?"Add captions on this clip with room for a zoom":"Add markers inside this clip with room for a zoom");return;}
        h.shot(()->{c.keys.easing=0;c.keys.points.putAll(keys);});
    }
    static void copyStyle(Title source,Title target){
        Title copy=source.copy();
        copy.x=target.x;copy.y=target.y;copy.hidden=target.hidden;
        copy.endX=target.endX;copy.endY=target.endY;copy.animate=target.animate;copy.endSize=target.endSize;
        target.apply(copy.json());
    }
    void brand(int action){
        Title t=e.type.current();
        if(t==null){e.toast("Select a title or captions in Text first");return;}
        if(action==0){
            Title style=t.copy();style.text="";style.start=style.end=0;
            e.prefs.edit().putString("brandStyle",style.json().toString()).apply();e.toast("Style saved for all projects");return;
        }
        if(!LocalTools.editable(e,Tracks.TEXT))return;
        try{
            Title style=new Title(new org.json.JSONObject(e.prefs.getString("brandStyle","{}")));
            if(action==1)e.change(()->copyStyle(style,t));
            else if(e.p.titles.isEmpty())e.toast("Add a title first");
            else e.change(()->{for(Title item:e.p.titles)copyStyle(style,item);});
        }catch(org.json.JSONException missing){e.toast("Use Save brand style first");}
    }
    void catalog(CreativeHub h){
        for(int i=0;i<looks.length;i++){
            int n=i;h.add("Color",looks[n],"cinema filter grade",Mark.COLOR,()->h.shot(()->e.p.current().replaceGrade(Arrays.copyOf(recipes[n],Project.COUNT))));
        }
        for(int i=0;i<labels.length;i++){
            int n=i;h.add("Stickers",labels[n],"animated editable callout badge CTA",Mark.TEXT,()->{
                if(!LocalTools.editable(e,Tracks.TEXT))return;
                long at=e.type.startTime();e.type.place(badge(n,at,e.type.endTime(at)));
            }).callout=n;
        }
        for(int i=0;i<motions.length;i++){
            int n=i;h.add("Animations",motions[n],"camera move keyframes zoom",Mark.KEY,()->camera(h,n));
        }
        h.add("Animations","Caption punch-ins","automatic zoom speech emphasis",Mark.KEY,()->camera(h,-1));
        h.add("Animations","Marker punch-ins","automatic zoom beats",Mark.KEY,()->camera(h,-2));
        String[] actions={"Save brand style","Apply brand style","Brand all titles"};
        for(int i=0;i<actions.length;i++){
            int n=i;h.add("Tools",actions[n],"text batch font captions",Mark.TEXT,()->brand(n));
        }
    }
}
