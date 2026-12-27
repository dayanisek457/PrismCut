package studio.prismcut;

import android.app.AlertDialog;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Source-time edits. Never invent timings for imported lines. */
final class WordEdit {
    static List<Cue> visible(Clip c){
        List<Cue> words=new ArrayList<>();
        for(Cue line:c.cues)for(Cue w:line.words)
            if(w.to>c.in&&w.from<c.out)words.add(w);
        words.sort(Comparator.comparingLong(w->w.from));
        return words;
    }
    static void correct(Clip c,Cue word,String text){
        for(Cue line:c.cues)if(line.words.contains(word)){
            word.text=text;
            StringJoiner joined=new StringJoiner(" ");
            for(Cue w:line.words)joined.add(w.text);
            line.text=joined.toString();return;
        }
    }
    // Merge consecutive selections, leaving breathing room at both sides of each cut.
    static Project assemble(Project p,Clip c,boolean[] keep,long gap){
        List<Cue> words=visible(c);
        Project result=EditOps.assembly(p);result.wordMode=p.wordMode;
        result.name=p.name+" · Dialogue";
        for(int i=0;i<words.size();){
            if(!keep[i]){i++;continue;}
            int start=i++;
            while(i<words.size()&&keep[i]&&words.get(i).from-words.get(i-1).to<=gap)i++;
            long a=Math.max(c.in,words.get(start).from-75),b=Math.min(c.out,words.get(i-1).to+100);
            if(start>0)a=Math.max(a,words.get(start-1).to);
            if(i<words.size())b=Math.min(b,words.get(i).from);
            if(b-a<80)throw new IllegalArgumentException("Select a longer phrase. A cut needs at least 80 ms.");
            Clip part=c.copy();part.in=a;part.out=b;part.cues.clear();
            Cue line=null;
            for(int j=start;j<i;j++){
                Cue w=words.get(j);
                if(line==null||w.to-line.from>3200||line.text.length()+w.text.length()>39){
                    line=new Cue(Math.max(a,w.from),Math.min(b,w.to),w.text);part.cues.add(line);
                }else{line.text+=" "+w.text;line.to=Math.min(b,w.to);}
                line.words.add(new Cue(Math.max(a,w.from),Math.min(b,w.to),w.text));
            }
            result.cuts.add(part);
        }
        if(result.cuts.isEmpty())throw new IllegalArgumentException("Keep at least one word");
        return result;
    }
    static int replace(Project project,String find,String replacement){
        int count=0;
        for(Clip shot:project.cuts)for(Cue line:shot.cues){
            boolean changed=false;
            for(Cue word:line.words)if(word.to>shot.in&&word.from<shot.out&&word.text.equalsIgnoreCase(find)){
                count++;
                if(replacement!=null){word.text=replacement;changed=true;}
            }
            if(changed){
                StringJoiner joined=new StringJoiner(" ");
                for(Cue word:line.words)joined.add(word.text);
                line.text=joined.toString();
            }
        }
        return count;
    }
    static void show(Editor e,Clip c){
        e.pause();
        List<Cue> words=visible(c);
        String[] names=new String[words.size()];
        for(int i=0;i<names.length;i++){
            Cue w=words.get(i);names[i]=Timeline.time(w.from)+"   "+w.text;
        }
        new AlertDialog.Builder(e).setTitle("Timed words · selected shot")
            .setItems(new String[]{"Correct a word","Keep selected words in a new project","Remove pauses longer than 500 ms in a new project","Correct a word across all shots","Review filler words · new project"},(dialog,op)->{
                if(op==4){Transcript.review(e,c);return;}
                if(op==3){
                    e.input("Find a recognized word","",find->{
                        int count=replace(e.p,find,null);
                        if(count==0){e.toast("No matches");return;}
                        e.input("Replace "+count+" matches with",find,value->{
                            if(!value.isEmpty())e.change(()->replace(e.p,find,value));
                        });
                    });return;
                }
                if(op==0){
                    new AlertDialog.Builder(e).setTitle("Correct transcript").setItems(names,(d,i)->{
                        Cue w=words.get(i);
                        e.input("Word or phrase",w.text,t->{if(!t.isEmpty())e.change(()->correct(c,w,t));});
                    }).show();return;
                }
                if(c.endRate!=0||e.p.hdr){e.toast("Use constant speed SDR footage for dialogue cuts");return;}
                boolean[] keep=new boolean[names.length];Arrays.fill(keep,true);
                AlertDialog.Builder choice=new AlertDialog.Builder(e).setTitle("New project · selected shot only");
                if(op==1)choice.setMultiChoiceItems(names,keep,(d,i,on)->keep[i]=on);
                else choice.setMessage("Keep detected speech with short handles. Check the result for missed words. Other tracks stay in the original.");
                choice.setNegativeButton("Cancel",null).setPositiveButton("Create",(d,i)->{
                    try{e.pro.save(assemble(e.p,c,keep,op==1?Long.MAX_VALUE:500));}
                    catch(IllegalArgumentException ex){e.toast(ex.getMessage());}
                }).show();
            }).show();
    }
}
