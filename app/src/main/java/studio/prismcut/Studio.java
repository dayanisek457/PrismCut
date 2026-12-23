package studio.prismcut;
import java.util.*;
import org.json.*;
import studio.prismcut.Project.Clip;

final class Studio {
    static final String[] groups={"Direct","Dialogue","Music","Effects"};
    final int[] levels={100,100,100,100};
    final int[][] fx=new int[5][5];
    final int[][] sends=new int[4][4];
    boolean liveMix;
    int output=4;
    int mute,solo,master=100;
    final TreeMap<String,Long> sync=new TreeMap<>();
    JSONObject json()throws JSONException{
        JSONArray a=new JSONArray();for(int x:levels)a.put(x);
        JSONObject offsets=new JSONObject();for(String id:sync.keySet())offsets.put(id,sync.get(id));
        return new JSONObject().put("sends",new JSONArray(sends)).put("liveMix",liveMix).put("busFx",new JSONArray(fx)).put("levels",a).put("mute",mute).put("solo",solo).put("master",master).put("sync",offsets);
    }
    void read(JSONObject j)throws JSONException{
        if(j==null)return;
        for(int i=0;i<4;i++)levels[i]=j.getJSONArray("levels").getInt(i);
        JSONArray matrix=j.optJSONArray("sends");
        if(matrix!=null)for(int i=0;i<4;i++)for(int k=0;k<4;k++)
            sends[i][k]=k==i?0:Math.min(100,Math.max(0,matrix.getJSONArray(i).optInt(k)));
        liveMix=j.optBoolean("liveMix");
        JSONArray rows=j.optJSONArray("busFx");
        if(rows!=null)for(int i=0;i<5;i++)for(int k=0;k<5;k++)fx[i][k]=rows.getJSONArray(i).getInt(k);
        mute=j.getInt("mute");solo=j.getInt("solo");master=j.getInt("master");
        JSONObject a=j.getJSONObject("sync");for(Iterator<String> it=a.keys();it.hasNext();){String k=it.next();sync.put(k,a.getLong(k));}
    }
    int gain(Clip c,int input){
        int bit=1<<c.bus;
        if((mute&bit)!=0||solo!=0&&(solo&bit)==0)return 0;
        return Math.round(input*levels[c.bus]*master/10000f);
    }
    static boolean switchTo(Project p,Clip angle){
        Clip c=p.current();if(c==null||angle.still()||!EditOps.normal(c))return false;
        long local=p.cursor-p.start(p.selected),len=c.duration()-local;
        long in=p.cursor+p.studio.sync.getOrDefault(angle.uri,angle.in);
        if(in<0||len<80||in+len>angle.length||local>0&&local<80)return false;
        Clip next=angle.copy();next.speed=100;next.endRate=0;next.in=in;next.out=in+len;next.gain=c.gain;next.bus=c.bus;next.mapping=c.mapping;next.pan=c.pan;
        if(local>0&&!p.cut(0))return false;
        p.cuts.set(p.selected,next);return true;
    }
    static float bezier(float x,int[] handles){
        double lo=0,hi=1;
        for(int i=0;i<18;i++){
            double t=(lo+hi)*.5;
            if(cubic(t,handles[0],handles[2])<x)lo=t;else hi=t;
        }
        return x<=0?0:x>=1?1:(float)cubic((lo+hi)*.5,handles[1],handles[3]);
    }
    static double cubic(double t,int a,int b){
        double u=1-t;return 3*u*u*t*a*.01+3*u*t*t*b*.01+t*t*t;
    }
    static int[] balance(double r,double g,double b){
        double min=Math.min(r,Math.min(g,b));int[] result=new int[3];int n=0;
        for(double v:new double[]{r,g,b}){
            if(!(min>0)||!Double.isFinite(v)||min/v<.75)throw new IllegalArgumentException("Use positive linear measurements within 25% of each other");
            result[n++]=(int)Math.round(1000*min/v);
        }
        return result;
    }
}
