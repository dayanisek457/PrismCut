package studio.prismcut;
import org.json.*;
import java.util.*;

/** Titles live in project time, so that one line may span several shots. */
final class Title {
    static final String[] styles={"Studio","Headline","Lower third","Editorial","Neon","Subtitles","Sticker","Kinetic yellow","Film credits","Signal","Type label","Mint pop","Magazine"};
    static final String[] fonts={"Sans","Condensed","Serif","Mono","Rounded","Script"};
    static final String[] faces={"sans-serif","sans-serif-condensed","serif","monospace","sans-serif-rounded","cursive"};
    static final String[] moves={"None","Fade","Rise","Slide","Pop","Typewriter","Bounce","Spin in","Whip","Drop","Elastic zoom","Drift"};
    int x=50,y=50,size=8,rotation=0,alpha=100,spacing=0,leading=10,width=90;
    int font=0,align=1,ink=-1,outline=0,edge=0xff000000,box=0xff11151b,shade=0,round=18,shadow=35;
    int highlight;
    int enter=0,exit=0,ms=350,outMs=0,endX=50,endY=50,endSize=8;
    boolean bold=true,italic,under,upper,animate,hidden;
    long start,end;
    String text="",file="";
    Title(){}
    Title(String s,long a,long b){text=s;start=a;end=b;}
    Title(JSONObject o)throws JSONException{
        text=o.getString("text");start=o.getLong("start");end=o.getLong("end");
        apply(o);
    }
    void apply(JSONObject o){
        highlight=o.optInt("highlight");outMs=o.optInt("outMs");file=o.optString("file");JSONArray a=o.optJSONArray("style");if(a==null||a.length()<29)return;
        int i=0;
        x=a.optInt(i++);y=a.optInt(i++);size=a.optInt(i++);rotation=a.optInt(i++);alpha=a.optInt(i++);
        spacing=a.optInt(i++);leading=a.optInt(i++);width=a.optInt(i++);font=a.optInt(i++);align=a.optInt(i++);
        ink=a.optInt(i++);outline=a.optInt(i++);edge=a.optInt(i++);box=a.optInt(i++);shade=a.optInt(i++);
        round=a.optInt(i++);shadow=a.optInt(i++);enter=a.optInt(i++);exit=a.optInt(i++);ms=a.optInt(i++);
        endX=a.optInt(i++);endY=a.optInt(i++);endSize=a.optInt(i++);
        bold=a.optBoolean(i++);italic=a.optBoolean(i++);under=a.optBoolean(i++);upper=a.optBoolean(i++);
        animate=a.optBoolean(i++);hidden=a.optBoolean(i);
        if(font<0||font>=faces.length)font=0;
        if(align<0||align>2)align=1;
        if(enter<0||enter>=moves.length)enter=0;
        if(exit<0||exit>=moves.length)exit=0;
    }
    JSONObject json(){
        try{
            JSONArray a=new JSONArray();
            for(int n:new int[]{x,y,size,rotation,alpha,spacing,leading,width,font,align,ink,outline,edge,box,shade,round,shadow,enter,exit,ms,endX,endY,endSize})a.put(n);
            return new JSONObject().put("text",text).put("start",start).put("end",end).put("file",file).put("outMs",outMs).put("highlight",highlight)
                .put("style",a.put(bold).put(italic).put(under).put(upper).put(animate).put(hidden));
        }catch(JSONException ex){throw new IllegalStateException(ex);}
    }
    Title copy(){try{return new Title(json());}catch(JSONException e){throw new IllegalStateException(e);}}
    Title preset(int k){
        Title t=new Title();t.x=x;t.y=y;t.hidden=hidden;
        switch(k){
            case 1:t.font=1;t.size=12;t.upper=true;t.ink=0xffffd850;t.outline=7;t.enter=4;break;
            case 2:t.y=78;t.align=0;t.size=6;t.shade=92;t.box=0xff113957;t.round=4;t.enter=3;break;
            case 3:t.font=2;t.bold=false;t.italic=true;t.size=9;t.spacing=4;t.enter=1;t.exit=1;break;
            case 4:t.ink=0xff84fff2;t.edge=0xff123555;t.outline=6;t.shadow=90;t.enter=2;t.exit=1;break;
            case 5:t.y=85;t.size=5;t.shade=73;t.outline=3;t.shadow=0;break;
            case 7:t.font=1;t.size=13;t.ink=0xff171619;t.upper=true;t.box=0xffffd747;t.shade=100;t.round=3;t.enter=8;t.exit=9;t.ms=220;break;
            case 8:t.font=2;t.size=5;t.y=74;t.spacing=16;t.upper=true;t.enter=11;t.exit=1;t.ms=750;break;
            case 9:t.font=3;t.size=7;t.ink=0xffff6451;t.shade=90;t.box=0xff121215;t.enter=5;t.exit=8;t.ms=480;break;
            case 10:t.font=3;t.bold=false;t.y=80;t.ink=0xff141820;t.shade=100;t.box=-1;t.size=5;t.enter=3;t.exit=3;break;
            case 11:t.ink=0xffa4ffdf;t.outline=8;t.edge=0xff123529;t.enter=10;t.exit=4;t.ms=480;t.size=11;break;
            case 12:t.font=2;t.italic=true;t.size=12;t.ink=0xffffefd7;t.enter=2;t.exit=1;t.animate=true;t.endSize=14;t.endX=t.x;t.endY=t.y;break;
            case 6:t.size=16;t.shadow=20;t.enter=4;break;
        }
        apply(t.json());return this;
    }
    boolean visible(long time){return !hidden&&time>=start&&time<end;}
    long duration(){return end-start;}
    void move(long at,long total){
        long len=Math.min(total,duration());start=Math.max(0,Math.min(at,total-len));end=start+len;
    }
    float fraction(long time){float f=Math.max(0,Math.min(1,(time-start)/(float)Math.max(1,duration())));return f*f*(3-2*f);}
    float phase(long time,boolean out){
        long window=Math.max(1,Math.min(duration()/2,out&&outMs>0?outMs:ms));
        return Math.max(0,Math.min(1,(out?end-time:time-start)/(float)window));
    }
}
