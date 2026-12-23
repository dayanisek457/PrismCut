package studio.prismcut;
import java.util.*;
import studio.prismcut.Project.Clip;
import android.app.AlertDialog;

/** Flatten the selected nested source range into a fresh edit, retaining the linked version. */
final class Sequence {
    static Project expand(Project parent,Project child)throws Exception{
        Project q=Project.load(parent.save());
        Clip nested=q.current();
        if(nested==null||nested.child.isEmpty()||!EditOps.normal(nested)||nested.out>child.total()+60)
            throw new IllegalArgumentException("Refresh the child and restore normal speed first.");
        if(!q.tracks.locks.isEmpty()&&q.tracks.locks.contains(Tracks.MAIN))throw new IllegalArgumentException("Unlock V1 first");
        ArrayList<Clip> edits=new ArrayList<>();
        long t=0;
        for(Clip c:child.cuts){
            long end=t+c.duration();
            long a=Math.max(t,nested.in),b=Math.min(end,nested.out);
            if(a<b){
                if(!EditOps.normal(c))throw new IllegalArgumentException("Child must have normal-speed cuts");
                Clip cut=c.copy();cut.in=c.in+a-t;cut.out=c.in+b-t;
                edits.add(cut);
                if(q.bin.stream().noneMatch(s->s.uri.equals(c.uri)))q.bin.add(c.copy());
            }
            t=end;
        }
        if(edits.isEmpty())throw new IllegalArgumentException("No matching child ranges");
        q.cuts.remove(q.selected);q.cuts.addAll(q.selected,edits);q.select(q.selected);
        q.name+=" · Expanded";return q;
    }
    static void offer(Editor e,Clip c){
        new AlertDialog.Builder(e).setTitle("Expand nested shots in a copy?")
            .setMessage("Uses child V1 cuts inside this trim. Child overlays, titles, audio beds and effects on the outer nest are excluded. The original remains linked.")
            .setNegativeButton("Cancel",null).setPositiveButton("Expand",(d,i)->{
                try{e.pro.save(expand(e.p,Project.load(e.prefs.getString(c.child,""))));}
                catch(Exception ex){e.error("Cannot expand",ex);}
            }).show();
    }

    /** XMEML offline placement list. Avoid exporting tablet-only content URIs. */
    static String item(Clip c,long at,long end,int fps,int id,boolean audio){
        if(!EditOps.normal(c)||c.still())throw new IllegalArgumentException("Use normal-speed video and audio for multitrack XML");
        long a=Exchange.frames(at,fps),b=Exchange.frames(end,fps),in=Exchange.frames(c.in,fps);
        if(b<=a)throw new IllegalArgumentException("One clip is shorter than a frame");
        String rate="<rate><timebase>"+fps+"</timebase><ntsc>FALSE</ntsc></rate>";
        String name=Exchange.escape(c.name),type=audio?"audio":"video";
        String len="<duration>"+Exchange.frames(c.length,fps)+"</duration>";
        return "<clipitem id=\"aux-"+id+"\"><name>"+name+"</name>"+len+rate+
            "<start>"+a+"</start><end>"+b+"</end><in>"+in+"</in><out>"+(in+b-a)+"</out>"+
            "<file id=\"source-"+id+"\"><name>"+name+"</name>"+rate+len+"<media><"+type+"/></media></file>"+
            "<sourcetrack><mediatype>"+type+"</mediatype><trackindex>1</trackindex></sourcetrack></clipitem>";
    }
    static String xml(Project p){
        String base=Exchange.xml(p);
        StringBuilder s=new StringBuilder(base.substring(0,base.lastIndexOf("</video>")));
        int fps=p.fps==0?30:p.fps,id=0;long total=p.total();
        TreeMap<Integer,List<Layer>> tracks=new TreeMap<>();
        for(Layer l:p.layers)if(l.at<total)tracks.computeIfAbsent(l.track,k->new ArrayList<>()).add(l);
        for(List<Layer> track:tracks.values()){
            s.append("<track><enabled>").append(p.hideLayers?"FALSE":"TRUE").append("</enabled>");
            for(Layer l:track)s.append(item(l.clip,l.at,Math.min(l.end(),total),fps,++id,false));
            s.append("</track>");
        }
        s.append("</video><audio>");
        List<Bed> audio=new ArrayList<>(p.audio);
        if(p.music!=null)audio.add(0,new Bed(p.music,p.musicStart));
        for(Bed b:audio)if(b.at<total)s.append("<track>").append(item(b.clip,b.at,Math.min(total,b.at+b.clip.duration()),fps,++id,true)).append("</track>");
        return s.append("</audio></media></sequence></xmeml>").toString();
    }
}
