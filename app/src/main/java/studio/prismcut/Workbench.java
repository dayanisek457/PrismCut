package studio.prismcut;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

final class Workbench {
    final Editor e;
    int mode;
    long key=-1;
    boolean snap;
    Workbench(Editor e){this.e=e;}
    void open(int m){
        mode=m;key=-1;e.gotoPage(8);
    }
    void panel(Clip c){
        LinearLayout l=e.side;
        if(mode==3){
            e.header(l,"PROXY MANAGER");
            if(c.still()||e.p.hdr)e.hint(l,"Select an SDR video to make a preview proxy.");
            else e.deliver.panel(c);
            e.full(l,"Back to settings",()->{PreferencesPanel menu=new PreferencesPanel(e);menu.show();menu.display(2);},BUTTON);
            return;
        }
        String[] pages={"Trim","Keys","Tools"};
        LinearLayout row=e.row(l);
        for(int i=0;i<3;i++){int j=i;e.button(row,pages[i],()->open(j),mode==j?ACTIVE:BUTTON,1);}
        if(mode==0)trim(c);else if(mode==1)keys(c);else tools(c);
    }
    void trim(Clip c){
        Project p=e.p;LinearLayout l=e.side;
        e.hint(l,Timeline.time(c.in)+" – "+Timeline.time(c.out));
        e.full(l,snap?"Snap to cuts and markers  ·  On":"Snap to cuts and markers  ·  Off",()->{snap=!snap;e.prefs.edit().putBoolean("snap",snap).apply();e.inspector(false);},snap?ACTIVE:BUTTON);
        int fps=p.fps==0?30:p.fps;
        for(int i=0;i<3;i++){
            int m=i;e.header(l,new String[]{"SLIP   /   SOURCE","ROLL   /   NEXT CUT","SLIDE   /   SHOT"}[i]);
            LinearLayout r=e.row(l);
            for(int frames:new int[]{-5,-1,1,5})e.button(r,(frames>0?"+":"")+frames,()->{
                e.pause();String before=p.save();
                if(!EditOps.trim(p,m,Math.round(frames*1000d/fps))){e.toast("Check adjacent shots, normal speed and unused source frames");return;}
                e.undo.push(before);if(e.undo.size()>50)e.undo.removeLast();e.redo.clear();int y=e.sideScroll.getScrollY();e.applyEdit();e.sideScroll.post(()->e.sideScroll.scrollTo(0,y));
            },BUTTON,1);
        }
        e.hint(l,"Frame steps use "+fps+" fps. Slip changes source frames. Roll moves the next cut. Slide adjusts both neighbors.");
        e.full(l,"Join next  ·  Keep first shot settings",()->e.change(()->{
            if(!EditOps.join(p))e.toast("Choose adjacent parts of one normal-speed source");
        }),BUTTON);
        e.full(l,"Cross dissolve into next",()->e.type.pick("Use extra outgoing frames",new String[]{"250 ms","500 ms","1 second"},i->e.change(()->{
            if(!EditOps.dissolve(p,new int[]{250,500,1000}[i]))e.toast("Trim the outgoing end first. Use normal speed, no fades, visible layers and SDR.");
            else e.lane=p.highest();
        })),ACTIVE);
        e.hint(l,"Dissolves add an editable video overlay at the cut. Audio cuts directly.");
    }
    void keys(Clip c){
        Project p=e.p;LinearLayout l=e.side;
        e.header(l,"COMPOSITE   /   VIDEO");
        e.full(l,"◆   Add key at playhead",()->{
            long t=Math.min(c.out-1,c.sourceAt(p.cursor-p.start(p.selected)));
            e.change(()->{
                if(c.keys.points.isEmpty()){
                    c.keys.points.put(c.in,new int[]{c.zoom,c.panX,c.panY,0,100,0});
                    if(c.motion)c.keys.points.put(c.out-1,new int[]{c.endZoom,c.endPanX,c.endPanY,0,100,0});
                }
                key=t;if(!c.keys.points.containsKey(t))c.keys.insert(t);
            });
        },ACCENT);
        if(c.keys.points.isEmpty()){e.hint(l,"Place two or more keys to animate framing, rotation, fade to black or exposure. Keys override the simple motion controls.");return;}
        e.full(l,"Interpolation  ·  "+Keys.modes[c.keys.easing],()->e.type.pick("Interpolation",Keys.modes,i->e.change(()->c.keys.easing=i)),BUTTON);
        if(c.keys.easing==3)e.full(l,"Edit Bézier curve",()->e.suite.curve(c.keys),ACTIVE);
        ArrayList<Long> all=new ArrayList<>(c.keys.points.subMap(c.in,true,c.out,false).keySet());
        e.full(l,"Select key  ·  "+all.size(),()->e.type.pick("Source time",all.stream().map(Timeline::time).toArray(String[]::new),i->{
            key=all.get(i);e.seek(p.start(p.selected)+Math.min(c.duration()-1,new Ramp(c).duration(c.in,key)));e.inspector(true);
        }),BUTTON);
        int[] v=c.keys.points.get(key);
        if(v!=null&&key>=c.in&&key<c.out){
            e.header(l,"◆   "+Timeline.time(key));
            String[] names={"Scale (%)","X","Y","Rotation (°)","Brightness (%)","Exposure (EV × 100)"};
            int[] lo={10,-300,-300,-180,0,-300},hi={400,300,300,180,100,300};
            for(int i=0;i<v.length;i++){int n=i;e.slider(names[i],lo[i],hi[i],v[i],a->v[n]=a);}
            e.full(l,"Delete selected key",()->e.change(()->c.keys.points.remove(key)),BUTTON);
        }
        e.full(l,"Clear all keys",()->e.change(()->c.keys.points.clear()),BUTTON);
    }
    void tools(Clip c){
        LinearLayout l=e.side;
        if(!c.still()){
            e.full(l,"Auto reframe · subject",()->Reframe.choose(e,c),ACTIVE);
            e.hint(l,"Set output ratio first. Samples 4 frames/s and replaces framing keys. Review same-class subjects and occlusion.");
            e.full(l,"Proxy manager",()->open(3),BUTTON);
            e.full(l,"Reverse video",()->new AlertDialog.Builder(e).setTitle("Reverse this shot?")
                .setMessage("Creates a silent 30 fps SDR copy at up to 1280 × 720 or equivalent. Keys and subtitles stay with the original. Split to 30 seconds or less first.")
                .setNegativeButton("Cancel",null).setPositiveButton("Reverse",(d,i)->reverse(c)).show(),ACTIVE);
            e.full(l,"Track point  ·  Reframe",()->e.type.pick("Follow sample position",new String[]{"Center","Left third","Right third","Top third","Bottom third"},i->track(c,i)),BUTTON);
            e.hint(l,"Tracks a small patch and creates camera keys. Replaces current keys. Use a short high-contrast shot.");
        }
        e.full(l,"Transcript selects",this::transcript,ACTIVE);
        e.full(l,"Find beats",this::beats,BUTTON);
        if(!e.section("Project utilities"))return;
        e.full(l,"Duplicate project",()->{
            try{Project q=Project.load(e.p.save());q.name+=" · Copy";save(q);}catch(Exception ex){e.error("Copy failed",ex);}
        },BUTTON);
        e.full(l,"Export video EDL",this::export,BUTTON);
    }
    void save(Project q){e.persist();e.open("film"+System.currentTimeMillis(),q);}
    void transcript(){
        Project p=e.p;List<String> names=new ArrayList<>();ArrayList<Integer> ids=new ArrayList<>();int n=0;
        for(Clip c:p.cuts)for(Cue line:c.cues){
            if(Math.min(c.out,line.to)-Math.max(c.in,line.from)>=80){names.add(c.name+"   ·   "+line.text);ids.add(n);}
            n++;
        }
        if(names.isEmpty()){e.toast("Generate or import captions first");return;}
        boolean[] chosen=new boolean[n];
        new AlertDialog.Builder(e).setTitle("Keep spoken lines in a new project")
            .setMultiChoiceItems(names.toArray(new String[0]),null,(d,i,on)->chosen[ids.get(i)]=on)
            .setPositiveButton("Create",(d,i)->{Project q=EditOps.selects(p,chosen);if(q.cuts.isEmpty())e.toast("Select at least one line");else save(q);})
            .setNegativeButton("Cancel",null).show();
    }
    interface Job{Runnable run(AtomicBoolean stop,IntConsumer progress)throws Exception;}
    void run(String name,Job job){run(name,n->n+"%",job);}
    void run(String name,java.util.function.IntFunction<String> stage,Job job){
        AtomicBoolean stop=new AtomicBoolean();e.pause();e.release();e.showBusy(name);
        e.progress.setCancelable(true);e.progress.setCanceledOnTouchOutside(false);e.progress.setOnCancelListener(d->stop.set(true));
        e.io.execute(()->{
            try{
                Runnable done=job.run(stop,n->e.ui.post(()->{if(!stop.get()&&e.progress!=null)e.progress.setMessage(name+"   "+stage.apply(n));}));
                e.ui.post(()->{
                    if(e.isDestroyed())return;
                    e.hideBusy();
                    long before=e.generation;
                    if(!stop.get()&&done!=null)done.run();
                    // An edit already prepares its new graph. Avoid decoding the previous graph first.
                    if(e.generation==before&&!e.busy)e.preview();
                });
            }catch(Exception|LinkageError|OutOfMemoryError ex){e.ui.post(()->{if(!e.isDestroyed()){e.hideBusy();e.preview();if(!stop.get())e.error(name,ex);}});}
        });
    }
    void reverse(Clip c){
        if(c.out-c.in>30000||c.out-c.in<100||e.p.hdr){e.toast("Select 0.1–30 seconds in SDR");return;}
        run("Reversing video",(stop,progress)->{
            Clip out=new Reverse().bake(e,c,stop,progress);
            return ()->{if(e.p.current()==c&&out!=null)e.change(()->{e.p.bin.add(out);e.p.insert(out,true);});};
        });
    }
    void track(Clip c,int region){
        if(c.out-c.in>60000){e.toast("Split to one minute or less");return;}
        run("Tracking",(stop,progress)->{
            MediaMetadataRetriever m=new MediaMetadataRetriever();TreeMap<Long,int[]> keys=new TreeMap<>();
            int x=new int[]{64,43,85,64,64,43,85,43,85}[region],y=new int[]{64,64,64,43,85,43,43,85,85}[region],a=x,b=y;
            int[] old=null;Motion motion=new Motion();
            try{
                m.setDataSource(e,Uri.parse(c.uri));
                for(long t=c.in;t<c.out&&!stop.get();t+=100){
                    Bitmap frame=m.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,256,256);
                    if(frame==null)break;
                    Bitmap small=Bitmap.createScaledBitmap(frame,128,128,true);int[] px=new int[16384];
                    small.getPixels(px,0,128,0,0,128,128);if(small!=frame)small.recycle();frame.recycle();
                    for(int i=0;i<px.length;i++)px[i]=px[i]>>8&255;
                    if(old!=null){
                        int[] d=motion.match(old,px,a,b);if(d==null)break;
                        a+=d[0];b+=d[1];if(a<14||a>113||b<14||b>113)break;
                    }
                    keys.put(t,new int[]{125,Math.round((x-a)*1.95f),Math.round((y-b)*1.95f),0,100,0});
                    old=px;if(keys.size()%5==0)progress.accept((int)((t-c.in)*100/(c.out-c.in)));
                }
            }finally{m.release();}
            return ()->{if(keys.size()<2){e.toast("Point lost. Choose more detail");return;}
                e.change(()->{c.keys.points.clear();c.keys.points.putAll(keys);key=c.in;mode=1;});e.toast(keys.size()+" keys through "+Timeline.time(keys.lastKey()));};
        });
    }
    void beats(){
        Project p=e.p;Clip song=p.music!=null?p.music:p.current();
        if(song==null||song.still()||!EditOps.normal(song)){e.toast("Add music or select a normal-speed video");return;}
        long at=p.music!=null?p.musicStart:p.start(p.selected);
        run("Finding beat markers",(stop,progress)->{
            EditOps.Beats scan=new EditOps.Beats();Speech.decode(e,song,stop,scan::feed);
            TreeSet<Long> points=new TreeSet<>();
            for(long t:scan.points){long pos=at+t-song.in;if(pos>=0&&pos<p.total())points.add(pos);}
            return ()->{
                if(points.isEmpty()){e.toast("No strong beats detected");return;}
                AlertDialog.Builder d=new AlertDialog.Builder(e).setTitle(points.size()+" strong beats").setPositiveButton("Add markers",(a,i)->e.change(()->p.markers.addAll(points))).setNegativeButton("Cancel",null);
                if(p.music!=null)d.setNeutralButton("New beat edit",(a,i)->{
                    Project q=EditOps.montage(p,points);if(!q.cuts.isEmpty())save(q);else e.toast("Too few beats");});
                d.show();
            };
        });
    }
    void export(){
        if(e.p.current()==null)return;
        try{EditOps.edl(e.p);}catch(Exception ex){e.toast(ex.getMessage());return;}
        e.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE,e.p.name+".edl"),21);
    }
    void write(Uri uri){
        try(OutputStream s=e.getContentResolver().openOutputStream(uri,"wt")){s.write(EditOps.edl(e.p).getBytes(java.nio.charset.StandardCharsets.UTF_8));e.toast("EDL saved");}
        catch(Exception ex){e.error("EDL failed",ex);}
    }
}
