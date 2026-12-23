package studio.prismcut;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.security.SecureRandom;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

final class Suite {
    final Editor e;
    int group=1;
    Live live;
    Suite(Editor editor){e=editor;}
    void camera(){
        e.pause();Project p=e.p;
        ArrayList<Clip> list=new ArrayList<>();for(Clip c:p.bin)if(!c.still())list.add(c);
        if(list.isEmpty()){e.toast("Import video angles first");return;}
        LinearLayout l=e.box(false,PANEL);ScrollView scroll=new ScrollView(e);scroll.addView(l);
        AlertDialog dialog=new AlertDialog.Builder(e).setTitle("Switch angle at "+Timeline.time(p.cursor)).setView(scroll).setNegativeButton("Close",null).create();
        e.hint(l,"Set each source time at this playhead in milliseconds. Tap a camera to replace the rest of the selected shot. Extract the master audio first for continuous sound.");
        if(list.size()>1){
            e.full(l,"Sync by audio",()->{dialog.dismiss();Sync.choose(e,list,true);},BUTTON);
            e.full(l,"Live grid   ·   2–4 angles",()->{dialog.dismiss();Sync.choose(e,list,false);},ACTIVE);
        }
        for(Clip c:list){
            long offset=p.studio.sync.getOrDefault(c.uri,c.in);
            LinearLayout r=e.row(l);ImageView img=new ImageView(e);img.setImageBitmap(e.thumbs.get(c.uri));e.add(r,img,88,56,0);
            Runnable swap=()->{
                dialog.dismiss();String before=p.save();
                if(!Studio.switchTo(p,c)){e.toast("Check source length, sync and normal speed");return;}
                e.undo.push(before);if(e.undo.size()>50)e.undo.removeLast();e.redo.clear();e.applyEdit();
            };
            img.setOnClickListener(v->swap.run());
            e.button(r,c.name,swap,c.uri.equals(p.current().uri)?ACTIVE:BUTTON,1);
            e.button(r,"Sync "+(offset+p.cursor),()->{
                dialog.dismiss();e.input("Source time at cursor (ms)",Long.toString(offset+p.cursor),s->{
                    try{long n=Long.parseLong(s);if(n<0||n>=c.length)throw new NumberFormatException();
                        e.change(()->p.studio.sync.put(c.uri,n-p.cursor));camera();
                    }catch(Exception ex){e.toast("Enter a time inside the source");}
                });
            },BUTTON,0);
            if(offset+p.cursor>=0&&offset+p.cursor<c.length)sample(c,offset+p.cursor,img);
        }
        dialog.show();
    }
    void sample(Clip c,long ms,ImageView img){
        e.io.execute(()->{
            MediaMetadataRetriever m=new MediaMetadataRetriever();
            try{
                m.setDataSource(e,Uri.parse(c.uri));Bitmap b=m.getScaledFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST,300,180);
                e.ui.post(()->{if(img.isAttachedToWindow()&&b!=null)img.setImageBitmap(b);});
            }catch(Exception ignored){}finally{try{m.release();}catch(Exception ignored){}}
        });
    }
    void nest(){
        e.pause();ArrayList<String> ids=new ArrayList<>(),labels=new ArrayList<>();
        for(String id:e.prefs.getAll().keySet())if(id.startsWith("film")&&!id.equals(e.key)){
            try{Project q=Project.load(e.prefs.getString(id,""));if(q.total()>0){ids.add(id);labels.add(q.name+"   "+Timeline.time(q.total()));}}catch(Exception ignored){}
        }
        if(ids.isEmpty()){e.toast("Create a second project with media first");return;}
        e.type.pick("Render and insert timeline",labels.toArray(new String[0]),i->bake(ids.get(i),null));
    }
    void bake(String id,Clip old){
        e.pause();
        try{
            Project child=Project.load(e.prefs.getString(id,""));
            if(child.total()==0||child.hdr||e.p.hdr)throw new IOException("Choose nonempty SDR timelines");
            if(id.equals(e.key)||depends(child,e.key,new HashSet<>()))throw new IOException("Circular timeline reference");
            File f=File.createTempFile("nested",".mp4",e.getFilesDir());Uri uri=Uri.fromFile(f);
            e.render(uri,child,()->{
                try{
                    Clip c=e.read(uri,false);c.child=id;c.name="▣ "+child.name;
                    e.change(()->{
                        if(old==null){e.p.bin.add(c);e.p.insert(c,false);}
                        else{
                            boolean full=old.out==old.length;
                            old.uri=c.uri;old.name=c.name;old.length=c.length;old.out=full?c.length:Math.min(old.out,c.length);
                            if(old.in>=old.out)old.in=0;e.p.select(e.p.selected);
                        }
                    });
                }catch(Exception ex){e.error("Nested timeline unavailable",ex);}
            });
        }catch(Exception ex){e.error("Cannot nest project",ex);}
    }
    boolean depends(Project child,String target,Set<String> seen)throws Exception{
        for(Clip c:child.cuts)if(!c.child.isEmpty()&&seen.add(c.child)){
            if(c.child.equals(target)||depends(Project.load(e.prefs.getString(c.child,"")),target,seen))return true;
        }
        return false;
    }
    void curve(Keys k){
        int[] draft=k.handles.clone();
        new AlertDialog.Builder(e).setTitle("Bézier  ·  time and progress").setView(new Handles(e,draft,null,true))
            .setPositiveButton("Apply",(d,i)->e.change(()->System.arraycopy(draft,0,k.handles,0,4))).setNegativeButton("Cancel",null).show();
    }
    void mask(Layer l){
        e.full(e.side,l.second?"Edit mask B · intersection":"Edit mask A",()->{l.second=!l.second;e.inspector(false);},BUTTON);
        e.hint(e.side,"Both active masks intersect. Invert B to cut a hole. Each mask has separate tracking and feather controls.");
        Roto r=l.activeMask();
        e.full(e.side,"Polygon mask   ·   "+r.keys.size()+" keys",()->{
            long t=e.p.cursor-l.at;if(t<0||t>=l.clip.duration()){e.toast("Seek inside this overlay");return;}
            int[] draft=r.at(t);
            e.pro.run("Reading mask frame",(stop,progress)->{
                MediaMetadataRetriever m=new MediaMetadataRetriever();Bitmap b;
                try{
                    if(l.clip.still())b=e.thumbs.get(l.clip.uri);
                    else{m.setDataSource(e,Uri.parse(l.clip.uri));b=m.getScaledFrameAtTime((l.clip.in+t)*1000,MediaMetadataRetriever.OPTION_CLOSEST,960,960);}
                }finally{m.release();}
                if(b==null)throw new IOException("Frame unavailable");
                return ()->new AlertDialog.Builder(e).setTitle("Drag vertices   ·   "+Timeline.time(t))
                    .setView(new Handles(e,draft,b,false)).setPositiveButton("Set key",(d,k)->e.change(()->{r.keys.put(t,draft);r.disabled=false;}))
                    .setNegativeButton("Cancel",null).show();
            });
        },ACTIVE);
        if(r.keys.isEmpty())return;
        if(!l.clip.still()){
            e.full(e.side,r.deform?"Tracking   ·   Deform vertices":"Tracking   ·   Translate",()->e.change(()->r.deform=!r.deform),r.deform?ACTIVE:BUTTON);
            LinearLayout scan=e.row(e.side);
            e.button(scan,"Track back",()->Follow.scan(e,l,-1),BUTTON,1);
            e.button(scan,"Track forward",()->Follow.scan(e,l,1),ACTIVE,1);
        }
        LinearLayout row=e.row(e.side);
        e.button(row,"Invert",()->e.change(()->r.inverse=!r.inverse),r.inverse?ACTIVE:BUTTON,1);
        e.button(row,r.disabled?"Enable":"Bypass",()->e.change(()->r.disabled=!r.disabled),BUTTON,1);
        e.slider("Grow or shrink (%)",-20,20,r.grow,v->r.grow=v);
        e.full(e.side,r.smooth?"Key interpolation · ease":"Key interpolation · linear",()->e.change(()->r.smooth=!r.smooth),BUTTON);
        e.slider("Feather (%)",0,20,r.feather,v->r.feather=v);
        e.full(e.side,"Manage mask keys",()->{
            Long[] times=r.keys.keySet().toArray(new Long[0]);
            e.type.pick("Mask time",r.keys.keySet().stream().map(Timeline::time).toArray(String[]::new),i->e.type.pick("Key",new String[]{"Seek","Delete"},k->{
                if(k==0)e.seek(l.at+times[i]);else e.change(()->r.keys.remove(times[i]));
            }));
        },BUTTON);
    }
    void route(Clip c){
        e.full(e.side,"Group   ·   "+Studio.groups[c.bus],()->e.type.pick("Assign audio group",Studio.groups,i->e.change(()->c.bus=i)),BUTTON);
        e.full(e.side,"Stereo   ·   "+MatrixAudio.names[c.mapping],()->e.type.pick("Stereo channels",MatrixAudio.names,i->e.change(()->c.mapping=i)),BUTTON);
        e.slider("Stereo balance",-100,100,c.pan,v->c.pan=v);
    }
    void mix(){
        Studio s=e.p.studio;int i=group,bit=1<<i;
        e.header(e.side,"MIX GROUPS");
        e.slider("Master (%)",0,100,s.master,v->s.master=v);
        e.full(e.side,"Group   ·   "+Studio.groups[i],()->e.type.pick("Group controls",Studio.groups,n->{group=n;e.inspector(false);}),ACTIVE);
        LinearLayout row=e.row(e.side);
        e.button(row,"Mute",()->e.change(()->s.mute^=bit),(s.mute&bit)!=0?ACTIVE:BUTTON,1);
        e.button(row,"Solo",()->e.change(()->s.solo^=bit),(s.solo&bit)!=0?ACTIVE:BUTTON,1);
        e.slider("Group volume (%)",0,150,s.levels[i],v->s.levels[i]=v);
        if(s.liveMix){
            e.header(e.side,"POST-FADER SENDS · BEFORE GROUP EQ");
            for(int n=0;n<4;n++)if(n!=i){
                int dest=n;e.slider("To "+Studio.groups[n]+" (%)",0,100,s.sends[i][n],v->s.sends[i][dest]=v);
            }
            e.hint(e.side,"One hop. Parallel paths add level. Check the master for clipping. Group stems exclude sends.");
        }
        e.hint(e.side,"Assign clips below. All sources start in Direct. Solo silences other groups.");
    }
    void balance(){
        e.input("Measured linear RGB · neutral patch","1 1 1",s->{
            try{
                String[] parts=s.trim().split("[, ]+");
                int[] gains=Studio.balance(Double.parseDouble(parts[0]),Double.parseDouble(parts[1]),Double.parseDouble(parts[2]));
                e.change(()->{e.p.red=gains[0];e.p.green=gains[1];e.p.blue=gains[2];});
            }catch(Exception ex){e.toast("Enter three positive linear values within 25% of each other");}
        });
    }
    byte[] secret()throws IOException{
        String raw=e.prefs.getString("snapshotKey",null);
        if(raw!=null)return android.util.Base64.decode(raw,2);
        byte[] key=new byte[32];new SecureRandom().nextBytes(key);
        if(!e.prefs.edit().putString("snapshotKey",android.util.Base64.encodeToString(key,2)).commit())throw new IOException("Cannot save snapshot key");
        return key;
    }
    void send(boolean xml){
        e.pause();
        e.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(xml?"application/xml":"application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE,e.p.name+(xml?".xml":".prism")),xml?22:23);
    }
    void document(int request,Uri uri){
        if(uri==null)return;
        Project p=e.p;
        e.pro.run("Project exchange",(stop,progress)->{
            if(request==24||request==25||request==26){
                ByteArrayOutputStream b=new ByteArrayOutputStream();
                try(InputStream s=e.getContentResolver().openInputStream(uri)){
                    byte[] buf=new byte[32768];int n;while((n=s.read(buf))!=-1){if(b.size()+n>16000032)throw new IOException("Snapshot too large");b.write(buf,0,n);}
                }
                if(request==26){Project q=new NativeEdit().load(b.toByteArray(),p);return ()->new AlertDialog.Builder(e).setTitle(q.name).setMessage(q.cuts.size()+" cuts · "+Timeline.time(q.total())+"\nCheck frame rate, source trims and timing. Camera sound only.").setPositiveButton("Create copy",(d,i)->e.pro.save(q)).setNegativeButton("Cancel",null).show();}
                if(request==25){Project edit=Conform.read(b.toString("UTF-8"),p);return ()->e.pro.save(edit);}
                Project q=Exchange.unpack(b.toByteArray(),secret());q.name+=" · Restored";return ()->e.pro.save(q);
            }
            byte[] data=(request==22||request==37)?(request==37?Sequence.xml(p):Exchange.xml(p)).getBytes(java.nio.charset.StandardCharsets.UTF_8):Exchange.pack(p,secret());
            try(OutputStream s=e.getContentResolver().openOutputStream(uri,"wt")){s.write(data);}
            return ()->e.toast("Saved");
        });
    }
}
