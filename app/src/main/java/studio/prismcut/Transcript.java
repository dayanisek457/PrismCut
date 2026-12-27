package studio.prismcut;
import android.app.AlertDialog;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Source-aligned dialogue edits. The original project stays untouched when cutting words. */
final class Transcript {
    static boolean filler(String text){
        String s=AccurateSpeech.normalize(text);
        return s.matches("u+h+|u+m+|e+u+h+|h+u+m+|h+m+|e+r+m+|e+h+|m{3,}");
    }
    static void review(Editor e,Clip c){
        if(c.endRate!=0||e.p.hdr){e.toast("Select a constant speed SDR shot");return;}
        List<Cue> words=WordEdit.visible(c);
        ArrayList<Integer> found=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
        for(int i=0;i<words.size();i++){
            Cue w=words.get(i);if(!filler(w.text))continue;
            found.add(i);labels.add(Timeline.time(new Ramp(c).duration(c.in,Math.max(c.in,w.from)))+"   "+w.text+
                (i+1<words.size()?"  →  "+words.get(i+1).text:""));
        }
        if(found.isEmpty()){e.toast("No filler words found in the transcript");return;}
        boolean[] remove=new boolean[found.size()];Arrays.fill(remove,true);
        new AlertDialog.Builder(e).setTitle("Cut checked words · new shot-only project")
            .setMultiChoiceItems(labels.toArray(new String[0]),remove,(d,i,on)->remove[i]=on)
            .setNegativeButton("Cancel",null).setPositiveButton("Create copy",(d,x)->{
                boolean[] keep=new boolean[words.size()];Arrays.fill(keep,true);
                for(int i=0;i<remove.length;i++)if(remove[i])keep[found.get(i)]=false;
                try{e.pro.save(WordEdit.assemble(e.p,c,keep,Long.MAX_VALUE));}
                catch(IllegalArgumentException ex){e.toast(ex.getMessage());}
            }).show();
    }
    static void search(Editor e){
        e.input("Find in all captions","",query->{
            ArrayList<Cue> matches=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
            for(Cue q:Cue.timeline(e.p))if(q.text.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))){
                matches.add(q);labels.add(Timeline.time(q.from)+"   "+q.text);
            }
            if(matches.isEmpty()){e.toast("No matching captions");return;}
            e.type.pick("Jump to caption",labels.toArray(new String[0]),i->{e.seek(matches.get(i).from);e.inspector(true);});
        });
    }
    static void chooseAudio(Editor e){
        ArrayList<Bed> tracks=new ArrayList<>(e.p.audio);
        if(e.p.music!=null)tracks.add(new Bed(e.p.music,e.p.musicStart));
        String[] names=new String[tracks.size()];
        for(int i=0;i<names.length;i++)names[i]=Timeline.time(tracks.get(i).at)+"  ·  "+tracks.get(i).clip.name;
        e.type.pick("Caption voiceover or audio",names,i->e.type.pick("Replace overlapping captions",
            new String[]{"English (US)","Français"},lang->{
                Bed b=tracks.get(i);
                e.type.pick("Offline recognition",new String[]{"Whisper Small","Quick · Vosk"},mode->{
                    if(mode==0)SpeechPacks.ensure(e,4,()->audio(e,b,lang==1,true));
                    else audio(e,b,lang==1,false);
                });
            }));
    }
    static void audio(Editor e,Bed bed,boolean french,boolean enhanced){
        if(e.p.tracks.locks.contains(Tracks.TEXT)){e.toast("Unlock Titles before captioning");return;}
        if(bed.at>=e.p.total()){e.toast("Move the audio inside the timeline");return;}
        Clip copy=bed.clip.copy();Project project=e.p;
        e.pro.run("Captioning audio",(stop,progress)->{
            List<Cue> quick=Speech.run(e,copy,french,stop);
            if(stop.get())return null;
            List<Cue> lines;
            if(enhanced)try(AccurateSpeech whisper=new AccurateSpeech(e,french)){lines=whisper.run(e,copy,quick,stop);}
            else lines=quick;
            Map<Clip,List<Cue>> mapped=map(project,new Bed(copy,bed.at),lines);
            return ()->{
                if(project!=e.p)return;
                if(mapped.isEmpty()){e.toast("No speech detected in the edit");return;}
                e.change(()->{
                    for(Map.Entry<Clip,List<Cue>> item:mapped.entrySet()){
                        Clip c=item.getKey();List<Cue> incoming=item.getValue();
                        c.cues.removeIf(old->{for(Cue q:incoming)if(old.from<q.to&&old.to>q.from)return true;return false;});
                        c.cues.addAll(incoming);c.cues.sort(Comparator.comparingLong(q->q.from));
                    }
                    project.burn=true;e.page=7;e.type.captions=true;e.type.tab=0;project.seek(bed.at);
                });
            };
        });
    }
    static Map<Clip,List<Cue>> map(Project p,Bed bed,List<Cue> lines){
        Map<Clip,List<Cue>> mapped=new LinkedHashMap<>();
        Clip source=bed.clip;Ramp ramp=new Ramp(source);
        long at=0;int first=0;
        for(Clip c:p.cuts){
            long end=at+c.duration();List<Cue> words=new ArrayList<>();
            for(int i=first;i<lines.size();i++){
                Cue line=lines.get(i);
                if(bed.at+ramp.duration(source.in,line.to)<=at){first=i+1;continue;}
                if(bed.at+ramp.duration(source.in,line.from)>=end)break;
                for(Cue w:line.words.isEmpty()?Collections.singletonList(line):line.words){
                    long a=bed.at+ramp.duration(source.in,Math.max(source.in,w.from));
                    long b=bed.at+ramp.duration(source.in,Math.min(source.out,w.to));
                    if(a>=end||b<=at||b<=a)continue;
                    long from=c.sourceAt(Math.max(a,at)-at),to=Math.min(c.out,c.sourceAt(Math.min(b,end)-at));
                    if(to>from)words.add(new Cue(from,to,w.text));
                }
            }
            if(!words.isEmpty()){
                Cue group=new Cue(0,0,"");group.words.addAll(words);
                mapped.put(c,Cue.regroup(Collections.singletonList(group),7));
            }
            at=end;
        }
        return mapped;
    }
}
