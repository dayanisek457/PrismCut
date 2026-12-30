package studio.prismcut;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Recipes use the same project fields, render graph and undo history as manual edits. */
final class LocalTools {
    static boolean editable(Editor e,String lane){
        if(!e.p.tracks.locks.contains(lane))return true;
        e.toast("Unlock "+lane+" first");return false;
    }
    static void enhance(Editor e){
        Clip c=e.p.current();
        if(!editable(e,Tracks.MAIN))return;
        if(e.p.hdr||c.nodes.size()>=6){e.toast("Use SDR and leave one color node free");return;}
        e.pro.run("Checking shadows and highlights",(stop,progress)->{
            int[] grade=AutoLook.analyze(e,c,stop).grade(null);
            return ()->{
                if(c!=e.p.current())return;
                if(Arrays.equals(grade,new int[Project.COUNT])||AutoLook.alreadyApplied(c,grade)){e.toast("Already balanced · No changes");return;}
                e.release();
                e.change(()->{c.addNode();c.replaceGrade(grade);});
                e.toast("Balanced · Adjust node strength in Color or undo");
            };
        });
    }
    static void background(Editor e){
        if(e.p.hdr){e.toast("Switch to SDR for background removal");return;}
        Layer selected=e.page==5&&e.p.layers.contains(e.editing)?e.editing:null;
        if(e.p.layers.isEmpty()){mask(e,null);return;}
        ArrayList<Layer> targets=new ArrayList<>(e.p.layers);
        if(selected!=null){targets.remove(selected);targets.add(0,selected);}
        String[] names=new String[1+targets.size()];
        names[0]="Main · "+e.p.current().name;
        for(int i=0;i<targets.size();i++){
            Layer l=targets.get(i);names[i+1]=Tracks.video(l.track)+" · "+l.clip.name+" · "+Timeline.time(l.at);
        }
        e.type.pick("Remove background from",names,i->mask(e,i==0?null:targets.get(i-1)));
    }
    static void mask(Editor e,Layer layer){
        if(!editable(e,layer==null?Tracks.MAIN:Tracks.video(layer.track)))return;
        Clip c=e.p.current();
        String[] subjects=Cutout.names.clone();
        subjects[0]="Restore original background";
        e.type.pick("Keep subject or key out color",subjects,mode->{
            if(layer!=null){
                e.change(()->{layer.keyMode=mode;e.editing=layer;e.lane=layer.track;e.p.hideLayers=false;
                    e.p.seek(layer.at);e.page=5;e.panels[5]=2;e.expanded=false;});
            }else if(mode==0)e.change(()->{c.subject=0;c.mask.reset();});
            else e.type.pick("Replace background on main clip",SubjectMask.looks,bg->
                e.change(()->{c.mask.reset();c.subject=mode;c.backdrop=bg;e.page=6;e.panels[6]=0;e.expanded=false;}));
        });
    }
    static final String[] voiceNames={"Enhance voice","Remove noise","Studio dialogue","Reset voice processing"};
    static void voice(Clip c,int preset){
        if(preset==3){c.voice=c.stem=0;Arrays.fill(c.strip,0);return;}
        if(preset!=0)c.stem=1;
        if(preset!=1){
            if(c.stem==2)c.stem=0;
            c.voice=preset==2?38:64;
            System.arraycopy(new int[]{-4,3,2,18,2},0,c.strip,0,5);
        }
    }
    static void applyVoice(Editor e,Clip c,int preset){
        String lane=c==e.p.music?Tracks.MUSIC:e.p.cuts.contains(c)?Tracks.MAIN:Tracks.AUDIO;
        if(!editable(e,lane))return;
        e.change(()->voice(c,preset));
        e.toast(voiceNames[preset]+" · "+c.name+(c.gain==0?" · Muted":c.stem==1?" · Mono speech, 16 kHz":""));
    }
    static void chooseVoice(Editor e,int preset){
        List<Clip> targets=new ArrayList<>();List<String> names=new ArrayList<>();
        Clip c=e.p.current();
        if(!c.still()){targets.add(c);names.add("A1 · "+c.name);}
        if(e.p.music!=null){targets.add(e.p.music);names.add("A2 · "+e.p.music.name);}
        for(int i=0;i<e.p.audio.size();i++){
            Clip track=e.p.audio.get(i).clip;targets.add(track);names.add("A"+(i+3)+" · "+track.name);
        }
        if(targets.isEmpty()){e.toast("Add a video or an audio track first");return;}
        if(targets.size()==1)applyVoice(e,targets.get(0),preset);
        else e.type.pick(voiceNames[preset],names.toArray(new String[0]),k->applyVoice(e,targets.get(k),preset));
    }
}
