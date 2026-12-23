package studio.prismcut;
import java.util.*;
import org.json.*;
import android.app.AlertDialog;
import studio.prismcut.Project.Clip;

/** Project-time ripple. A locked lane stays at its absolute time. */
final class Tracks {
    static final String MAIN="V1",TEXT="Titles",MUSIC="Music",AUDIO="Audio beds",MARK="Markers";
    final TreeSet<String> locks=new TreeSet<>();
    boolean ripple;
    static String video(int track){return "V"+(track+2);}
    void read(JSONObject j){
        ripple=j.optBoolean("ripple");JSONArray a=j.optJSONArray("locks");
        if(a!=null)for(int i=0;i<a.length();i++)locks.add(a.optString(i));
    }
    void panel(Editor e){
        e.pause();
        ArrayList<String> lanes=new ArrayList<>(Arrays.asList(MAIN,TEXT,MUSIC,AUDIO,MARK));
        for(int i=0;i<=3;i++)lanes.add(video(i));
        for(Layer l:e.p.layers)if(!lanes.contains(video(l.track)))lanes.add(video(l.track));
        for(String name:locks)if(!lanes.contains(name))lanes.add(name);
        boolean[] state=new boolean[lanes.size()+1];state[0]=ripple;
        ArrayList<String> names=new ArrayList<>();names.add("Ripple V1 edits across unlocked lanes");
        for(String s:lanes){state[names.size()]=locks.contains(s);names.add("Lock "+s);}
        new AlertDialog.Builder(e).setTitle("Track controls").setMultiChoiceItems(names.toArray(new String[0]),state,(d,i,on)->state[i]=on)
            .setPositiveButton("Apply",(d,k)->{e.snapshot();ripple=state[0];locks.clear();
                for(int i=0;i<lanes.size();i++)if(state[i+1])locks.add(lanes.get(i));
                e.applyEdit();}).setNegativeButton("Cancel",null).show();
    }
    static String content(Project p,String name)throws JSONException{
        JSONArray a=new JSONArray();
        switch(name){
            case MAIN:for(Clip c:p.cuts)a.put(c.json());break;
            case TEXT:for(Title t:p.titles)a.put(t.json());break;
            case MARK:return p.markers.toString();
            case AUDIO:for(Bed b:p.audio)a.put(b.json());break;
            case MUSIC:a.put(p.musicStart).put(p.musicGain).put(p.musicFade);if(p.music!=null)a.put(p.music.json());break;
            default:for(Layer l:p.layers)if(video(l.track).equals(name))a.put(l.json());
        }
        return a.toString();
    }
    void validate(Project prior,Project now)throws JSONException{
        for(String lane:locks)if(prior.tracks.locks.contains(lane)&&!content(prior,lane).equals(content(now,lane)))
            throw new IllegalArgumentException(lane+" is locked. Use Track controls to unlock it.");
    }
    static long mapped(long t,long a,long b,long insert){
        return t<a?t:t<b?a:t+insert-(b-a);
    }
    static void conflict(){throw new IllegalArgumentException("A linked clip crosses the edit. Split it first or lock its track.");}
    void shift(Project p,long a,long b,long insert){
        if(!ripple||b-a==insert)return;
        if(!locks.contains(MARK)){
            TreeSet<Long> moved=new TreeSet<>();
            for(long t:p.markers)if(t<a||t>=b)moved.add(mapped(t,a,b,insert));
            p.markers.clear();p.markers.addAll(moved);
        }
        if(!locks.contains(TEXT))p.titles.removeIf(t->{
            if(t.start>=a&&t.end<=b)return true;
            t.start=mapped(t.start,a,b,insert);
            if(t.end>a)t.end=mapped(t.end,a,b,insert);
            return t.end<=t.start;
        });
        p.layers.removeIf(l->{
            if(locks.contains(video(l.track))||l.end()<=a)return false;
            if(l.at>=a&&l.end()<=b)return true;
            if(l.at<b||l.at<a)conflict();
            l.at=mapped(l.at,a,b,insert);return false;
        });
        if(!locks.contains(AUDIO)){
            ArrayList<Bed> out=new ArrayList<>();
            for(Bed bed:p.audio)splice(out,bed,a,b,insert);
            p.audio.clear();p.audio.addAll(out);
        }
        if(!locks.contains(MUSIC)&&p.music!=null){
            long end=p.musicStart+p.music.duration();
            if(p.musicStart>=a&&end<=b)p.music=null;
            else if(p.musicStart>=b)p.musicStart=mapped(p.musicStart,a,b,insert);
            else if(end>a)throw new IllegalArgumentException("Lock Music to keep a continuous soundtrack across this edit.");
        }
    }
    static void splice(List<Bed> out,Bed bed,long a,long b,long insert){
        long at=bed.at,end=at+bed.clip.duration();
        if(end<=a){out.add(bed);return;}
        if(at>=b){bed.at=mapped(at,a,b,insert);out.add(bed);return;}
        if(at>=a&&end<=b)return;
        if(bed.clip.speed!=100||bed.clip.endRate!=0)conflict();
        if(at<a){Clip left=bed.clip.copy();left.out=left.in+a-at;out.add(new Bed(left,at));}
        if(end>b){Clip right=bed.clip.copy();right.in+=b-at;out.add(new Bed(right,a+insert));}
    }
    static boolean same(Clip a,Clip b){
        return a.uri.equals(b.uri)&&a.in==b.in&&a.out==b.out&&a.duration()==b.duration();
    }
    void reconcile(Project old,Project p)throws JSONException{
        validate(old,p);
        if(!ripple||old.cuts.isEmpty()||old.total()==p.total())return;
        int i=0,j=old.cuts.size(),k=p.cuts.size();
        int limit=j>k?old.selected:p.selected;
        while(i<limit&&i<j&&i<k&&same(old.cuts.get(i),p.cuts.get(i)))i++;
        while(j>i&&k>i&&same(old.cuts.get(j-1),p.cuts.get(k-1))){j--;k--;}
        long a=old.start(i),b=old.start(j),len=p.start(k)-a;
        while(i<j&&i<k&&same(old.cuts.get(i),p.cuts.get(i)))i++;
        if(j-i==1&&k-i==1){
            Clip x=old.cuts.get(i),y=p.cuts.get(i);
            if(x.uri.equals(y.uri)&&x.out==y.out&&x.in!=y.in){
                long d=p.total()-old.total();shift(p,a,a+Math.max(0,-d),Math.max(0,d));return;
            }
        }
        if(j-i==1&&k-i==3){
            Clip x=old.cuts.get(i),first=p.cuts.get(i),last=p.cuts.get(i+2);
            if(first.uri.equals(x.uri)&&last.uri.equals(x.uri)&&first.out==last.in){
                long point=a+first.duration();shift(p,point,point,p.total()-old.total());return;
            }
        }
        if(j-i>1&&k>i)throw new IllegalArgumentException("Ripple supports one continuous edit. Edit separate ranges individually.");
        long common=Math.min(b-a,len);
        shift(p,a+common,b,len-common);
    }
}
