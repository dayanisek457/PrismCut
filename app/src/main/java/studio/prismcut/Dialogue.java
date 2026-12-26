package studio.prismcut;
import android.app.AlertDialog;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Source-time analysis on the same mono 16 kHz stream used by the local recognizer. */
final class Dialogue {
    int peak,frames,active;
    long origin,samples,energy,sum;
    final List<long[]> ranges=new ArrayList<>();
    final int floor;
    Dialogue(int db){floor=(int)Math.round(32768*Math.pow(10,db/20.));}
    void feed(short[] data,int count,long start){
        origin=start;
        for(int i=0;i<count;i++){
            int v=data[i];peak=Math.max(peak,Math.abs(v));energy+=(long)v*v;samples++;
            if(++frames==320)window();
        }
    }
    void window(){
        if(frames>0&&energy>(long)floor*floor*frames){
            long a=origin+(samples-frames)/16,b=origin+samples/16;
            if(ranges.isEmpty()||a-ranges.get(ranges.size()-1)[1]>=550)ranges.add(new long[]{a,b});
            else ranges.get(ranges.size()-1)[1]=b;
            active+=frames;sum+=energy;
        }
        frames=0;energy=0;
    }
    int level(){
        if(active==0||peak==0)throw new IllegalArgumentException("No audible speech above the threshold");
        return Math.max(1,(int)Math.round(100*Math.min(1.5,Math.min(29204./peak,4125./Math.sqrt(sum/(double)active)))));
    }
    Project tighten(Project p){
        Clip source=p.current();Project q=EditOps.assembly(p);q.name=p.name+" · Tight cut";
        if(ranges.size()>500)throw new IllegalArgumentException("Choose a shorter clip");
        for(long[] range:ranges){
            long a=Math.max(source.in,range[0]-100),b=Math.min(source.out,range[1]+160);
            if(b-a<100)continue;
            Clip clip=source.copy();clip.in=a;clip.out=b;
            clip.cues.removeIf(c->c.to<=a||c.from>=b);
            clip.soundFade=12;clip.fade=0;q.cuts.add(clip);
        }
        return q;
    }
    static void offer(Editor e,Clip c){
        if(!EditOps.normal(c)||e.p.hdr){e.toast("Select a regular speed SDR video");return;}
        e.type.pick("Offline dialogue · selected shot",new String[]{"Balance volume","Cut quiet gaps · −42 dB","Cut quiet gaps · −32 dB"},i->
            e.pro.run("Analyzing audio",(cancel,progress)->{
                Dialogue meter=new Dialogue(i==2?-32:-42);
                Speech.decode(e,c,cancel,meter::feed);meter.window();
                if(cancel.get())return null;
                if(i==0){
                    int gain=meter.level();
                    return ()->new AlertDialog.Builder(e).setTitle("Balance dialogue").setMessage("Clip volume "+c.gain+"% → "+gain+"% based on active mono levels. Check the mix in playback.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,k)->e.change(()->c.gain=gain)).show();
                }
                Project result=meter.tighten(e.p);
                if(result.cuts.isEmpty()||result.total()>=c.duration())throw new IllegalArgumentException("No usable gaps at this threshold");
                return ()->new AlertDialog.Builder(e).setTitle("Tight cut · "+result.cuts.size()+" sections")
                    .setMessage("Remove "+Timeline.time(c.duration()-result.total())+" of quiet audio and video. Creates a new project with just this shot. Check quiet words at cuts.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Create copy",(d,k)->e.pro.save(result)).show();
            }));
    }
}
