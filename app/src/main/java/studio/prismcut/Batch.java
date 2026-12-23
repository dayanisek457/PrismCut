package studio.prismcut;
import android.app.AlertDialog;
import java.util.*;
import studio.prismcut.Project.Clip;

/** V1 clipboard is scoped to the editor session. Each paste owns its effects and timing. */
final class Batch {
    final ArrayList<Clip> clipboard=new ArrayList<>();
    void copy(Project p,boolean[] selected){
        clipboard.clear();
        for(int i=0;i<selected.length;i++)if(selected[i])clipboard.add(p.cuts.get(i).copy());
    }
    void paste(Project p,int at){
        Set<String> pool=new HashSet<>();
        for(Clip c:p.bin)pool.add(c.uri);
        int next=at;
        for(Clip c:clipboard){
            if(pool.add(c.uri))p.bin.add(c.copy());
            p.cuts.add(next++,c.copy());
        }
        p.select(at);
    }
    void choose(Editor e){
        e.pause();Project p=e.p;
        String[] names=new String[p.cuts.size()];boolean[] selected=new boolean[names.length];
        long time=0;
        for(int i=0;i<names.length;i++){
            Clip c=p.cuts.get(i);names[i]=Timeline.time(time)+"   "+c.name;time+=c.duration();
        }
        selected[p.selected]=true;
        new AlertDialog.Builder(e).setTitle("Select V1 shots · other tracks stay fixed")
            .setMultiChoiceItems(names,selected,(d,i,on)->selected[i]=on)
            .setNegativeButton("Cancel",null).setPositiveButton("Actions",(d,i)->{
                int count=0;for(boolean s:selected)if(s)count++;
                if(count==0){e.toast("Select shots first");return;}
                Clip source=p.current();
                new AlertDialog.Builder(e).setTitle(count+" selected · V1 only")
                    .setItems(new String[]{"Copy shots","Copy grade from "+source.name,"Mute","Restore sound to 100%","Duplicate after selection","Delete selected shots"},(dialog,op)->{
                        if(op==0){copy(p,selected);e.pool();e.toast("Paste from the media pool in any project");return;}
                        if(op==5){
                            new AlertDialog.Builder(e).setTitle("Delete selected V1 shots?")
                                .setMessage("Closes V1 gaps. Titles, markers, overlays and audio keep their absolute times.")
                                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->e.change(()->{
                                    for(int j=selected.length-1;j>=0;j--)if(selected[j])p.cuts.remove(j);
                                    p.select(p.selected);
                                })).show();return;
                        }
                        e.change(()->{
                            if(op==4){
                                Batch temp=new Batch();temp.copy(p,selected);
                                int j=selected.length-1;while(!selected[j])j--;
                                temp.paste(p,j+1);return;
                            }
                            for(int j=0;j<selected.length;j++)if(selected[j]){
                                Clip c=p.cuts.get(j);
                                if(op==1){c.copyTree(source);c.lut=source.lut;c.amount=source.amount;}
                                else c.gain=op==2?0:100;
                            }
                        });
                    }).show();
            }).show();
    }
    void destination(Editor e){
        e.pause();
        new AlertDialog.Builder(e).setTitle("Paste V1 · other tracks stay fixed")
            .setItems(new String[]{"Before current shot","After current shot","End of timeline"},(d,i)->{
                Project p=e.p;e.snapshot();paste(p,Math.min(p.cuts.size(),i==2?p.cuts.size():p.selected+i));
                e.applyEdit();
            }).show();
    }
    static void relink(Project p,String uri,Clip replacement){
        List<Clip> all=new ArrayList<>(p.bin);all.addAll(p.cuts);
        for(Layer l:p.layers)all.add(l.clip);
        if(p.music!=null)all.add(p.music);
        for(Bed b:p.audio)all.add(b.clip);
        List<Clip> matches=new ArrayList<>();
        for(Clip c:all)if(uri.equals(c.uri)){
            if(c.still()!=replacement.still()||(!c.still()&&replacement.length<c.length))
                throw new IllegalArgumentException("Select the same media type and at least the original duration");
            matches.add(c);
        }
        if(matches.isEmpty())throw new IllegalArgumentException("Source no longer in project");
        for(Clip c:matches){
            c.uri=replacement.uri;c.name=replacement.name;c.mime=replacement.mime;
            if(!c.still())c.length=replacement.length;
        }
        for(Layer l:p.layers)l.plates.replaceAll((node,id)->{
            if(uri.equals(id))return replacement.uri;
            if(Plate.video(id)){
                String[] fields=id.split("[|]",4);
                if(fields.length==4&&uri.equals(fields[3]))return "movie|"+fields[1]+"|"+fields[2]+"|"+replacement.uri;
            }
            return id;
        });
    }
}
