package studio.prismcut;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import studio.prismcut.Project.Clip;
import studio.prismcut.Icon.Mark;

final class Creator {
    final Editor e;
    Creator(Editor host){e=host;}
    static final String[] cuts={"Quick cuts","Classic cutaways","Slow details","Punch in","Pull away","Pan across","Corner demo","Upper inset","Lower inset","Soft dissolve","Caption cues","Marker cuts",
        "Flash inserts","Lingering shot","Lower left demo","Lower right demo","Slide in left","Slide in right","Scale reveal","Reverse pan"};
    static final int[] lengths={800,2000,4000,1600,2000,2400,3500,3500,3500,2200,2400,4000,
        450,6000,4200,4200,2400,2400,2900,3200};
    static final String[] formats={"Shorts · 9:16","Square post · 1:1","Feed · 4:5","Wide · 16:9",
        "Classic · 4:3","Photo · 3:2"};
    static final int[] shapes={1,2,3,0,
        4,5};
    static final String[] names={"Product launch","Interview teaser","App walkthrough","Before and after","Three quick tips","Travel diary","Unboxing","Customer story","Event recap","Mini tutorial","Flash sale","Podcast clip","Recipe steps","Day in my life","Feature demo","Course preview",
        "Myth vs fact","City guide","Gear review","Meet the team","Quick comparison","Behind the shoot","Weekly roundup","Case study"};
    static final String[] prompts={
        "Meet the product|What makes it different|See it in action","The big question|The answer|Watch the full interview",
        "Start here|Try this shortcut|See the result","Before|What changed|After","Tip 01|Tip 02|Tip 03",
        "The journey|My favorite stop|Until next time","First look|Inside the box|My verdict","The challenge|How we helped|The result",
        "The opening|The moment|See you next time","What you need|How it works|Try it yourself","Just dropped|Your offer|Shop now",
        "The hot take|Why it matters|Hear the episode","Ingredients|Method|Serve","Morning|Afternoon|Evening",
        "The problem|One simple feature|Get started","Today you will learn|Try this example|Next lesson",
        "The myth|What really happens|The takeaway","First stop|A hidden gem|Where to eat","What is inside|The field test|My verdict","Meet the team|What we do|Come say hello","Side by side|One key difference|Which one wins?","The setup|The process|The final shot","This week|Top story|Coming up","The challenge|Our approach|The result"};
    static final int[][] pace={{1500,3000,1800},{2500,6000,2500},{3000,5000,3500},{1800,1200,2400},
        {2200,2200,2200},{2000,3000,2500},{1200,2500,2200},{2500,3500,3500}};
    static final String[] styles={"Pop captions","Clean lower captions","Mint subtitles","Karaoke yellow","Type on captions","High contrast","Soft white","Single word","News captions","Kinetic coral","Film subtitle","Blue highlight",
        "Lemon stripe","Midnight pill","Coral type","Ice outline","Paper label","Violet bounce","Amber drop","Quiet serif"};
    static Title style(int k){
        Title t=new Title().preset(new int[]{1,5,11,5,9,7,0,1,2,7,3,5,7,5,1,0,7,11,1,3}[k]);
        t.x=50;t.y=76;t.width=84;t.align=1;t.size=k==7?10:5;t.ms=165;t.outMs=130;
        t.enter=new int[]{4,1,10,0,5,3,1,4,3,8,1,0,3,2,5,1,0,6,9,11}[k];t.exit=1;
        if(k==3||k==11)t.highlight=k==3?0xffffda36:0xff69ceff;
        if(k==9)t.box=0xffff866a;
        switch(k){
            case 12->{t.box=0xffffdf54;t.ink=0xff12141a;t.shade=100;t.round=3;}
            case 13->{t.box=0xff11132c;t.shade=92;t.round=80;}
            case 14->{t.ink=0xffff9380;t.ms=360;}
            case 15->{t.edge=0xff09224c;t.outline=7;t.ink=0xffbcf5ff;}
            case 16->{t.box=0xfffff9e8;t.shade=98;t.ink=0xff35220a;t.round=0;}
            case 17->{t.ink=0xffdec5ff;t.ms=270;t.outline=5;}
            case 18->{t.ink=0xffffbb45;t.ms=240;}
            case 19->{t.italic=true;t.ms=320;t.upper=false;}
        }
        return t;
    }
    static List<Layer> plan(Project p,List<Clip> sources,int k){
        ArrayList<Layer> result=new ArrayList<>();
        TreeSet<Long> points=new TreeSet<>();
        if(k==10)for(Cue q:Cue.timeline(p))if(q.from>=p.cursor)points.add(q.from);
        if(k==11)points.addAll(p.markers.tailSet(p.cursor));
        long at=p.cursor,limit=p.total();
        for(Clip c:sources){
            if(k==10||k==11){if(points.isEmpty())break;at=points.pollFirst();}
            if(limit-at<80)break;
            long len=Math.min(limit-at,lengths[k]);
            if((k==10||k==11)&&!points.isEmpty())len=Math.min(len,points.first()-at);
            if(!c.still())len=Math.min(len,c.out-c.in);
            if(len<80)continue;
            Layer l=new Layer(c,at);l.clip.endRate=0;l.clip.fill=true;l.clip.out=l.clip.in+len;
            if(l.clip.still())l.clip.length=Math.max(l.clip.length,l.clip.out);
            l.x=l.y=l.endX=l.endY=0;l.size=l.endSize=100;
            if(k>=3&&k<=5){
                l.motion=true;l.size=k==3?100:122;l.endSize=k==4?100:122;
                if(k==5){l.x=-18;l.endX=18;}
            }
            if(k>=6&&k<=8){l.size=l.endSize=k==6?36:48;l.x=l.endX=k==6?56:0;l.y=l.endY=k==8?-46:46;l.clip.fill=false;}
            if(k==9)l.fade=(int)Math.min(250,len/3);
            if(k==14||k==15){
                l.clip.fill=false;l.size=l.endSize=38;l.x=l.endX=k==14?-54:54;l.y=l.endY=-52;
                l.fade=(int)Math.min(140,len/3);
            }
            if(k==16||k==17){l.motion=true;l.x=k==16?-125:125;l.size=l.endSize=72;}
            if(k==18){l.motion=true;l.size=44;l.fade=(int)Math.min(280,len/3);}
            if(k==19){l.motion=true;l.size=l.endSize=132;l.x=26;l.endX=-26;}
            result.add(l);at+=len;
        }
        outer:for(int track=0;!result.isEmpty();track++){
            if(p.tracks.locks.contains(Tracks.video(track)))continue;
            for(Layer other:p.layers)if(other.track==track)
                for(Layer l:result)if(other.end()>l.at&&other.at<l.end())continue outer;
            for(Layer l:result)l.track=track;
            break;
        }
        return result;
    }
    void insert(int k,List<Clip> sources){
        List<Layer> layers=plan(e.p,sources,k);
        if(layers.isEmpty()){e.toast(k==10?"Generate captions after the playhead first":k==11?"Add markers after the playhead first":"Move before the end of the picture");return;}
        Layer first=layers.get(0);
        e.change(()->{
            e.p.layers.addAll(layers);e.p.layers.sort(Comparator.comparingLong(l->l.at));
            e.editing=first;e.lane=first.track;e.p.seek(first.at);e.p.hideLayers=false;
            e.selectedKey=-1;e.page=5;e.panels[5]=0;e.expanded=e.poolOpen=false;
        });
        e.toast(layers.size()+" of "+sources.size()+" cutaways on "+Tracks.video(first.track));
    }
    Layer active(){
        Layer l=e.p.layerAt(e.p.cursor,e.lane);
        if(l==null)e.toast("Move the playhead onto a visible overlay");
        else if(LocalTools.editable(e,Tracks.video(l.track)))return l;
        return null;
    }
    void swap(Clip c){
        Layer l=active();if(l==null)return;
        long len=l.clip.duration();
        if(!c.still()&&c.out-c.in<len){e.toast("Pick a source at least "+Timeline.time(len)+" long");return;}
        e.change(()->{
            Clip next=c.copy();next.fill=l.clip.fill;next.speed=100;next.endRate=0;
            next.out=next.in+len;next.length=Math.max(next.length,next.out);l.clip=next;
        });
    }
    void slip(){
        Layer l=active();if(l==null)return;
        Clip c=l.clip;long room=c.length-(c.out-c.in);
        if(c.still()||room<=0){e.toast("Choose a trimmed video overlay");return;}
        LinearLayout form=e.box(false,Editor.PANEL);TextView time=e.label(Timeline.time(c.in),15,Editor.TEXT);e.add(form,time,-1,42,0);
        SeekBar bar=new SeekBar(e);bar.setMax((int)Math.min(Integer.MAX_VALUE,room));bar.setProgress((int)c.in);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){time.setText(Timeline.time(v));}
        });e.add(form,bar,-1,54,0);
        new AlertDialog.Builder(e).setTitle("Source start · keep timeline position").setView(form).setNegativeButton("Cancel",null)
            .setPositiveButton("Apply",(d,i)->e.change(()->{long len=c.out-c.in;c.in=bar.getProgress();c.out=c.in+len;})).show();
    }
    static Project assemble(List<Clip> files,int k,int format,String[] lines){
        Project p=new Project();p.name=k<0?"Storyboard":names[k];p.shape=shapes[format];p.resolution=1080;p.fps=30;
        int style=Math.max(k,0);
        for(Clip f:files)p.bin.add(f.copy());
        for(int i=0;i<lines.length;i++){
            Clip c=files.get(i%files.size()).copy();long at=p.total();
            long duration=k<0?Math.max(1800,Math.min(8000,lines[i].length()*68L)):pace[k%pace.length][i];
            long available=c.out-c.in;
            if(c.still()){c.length=c.out=c.in+duration;LibraryPacks.camera(c,(style+i)%8);}
            else{
                long offset=Math.min(Math.max(0,available-duration),duration*(i/files.size()));
                c.in+=offset;c.out=Math.min(c.out,c.in+duration);
            }
            c.fill=true;c.transition=new int[]{4,0,2,8,3,1,12,5}[style%8];c.fade=(int)Math.min(c.duration()/5,150);
            p.cuts.add(c);p.markers.add(at);
            Title t=new Title(lines[i],at,p.total()).preset(new int[]{7,5,10,11,1,3,9,2}[style%8]);
            t.size=6;t.y=i==0?25:72;t.x=50;t.align=1;t.width=82;t.exit=1;t.ms=220;
            p.titles.add(t);
        }
        p.seek(Math.min(350,p.total()/2));return p;
    }
    void template(int k,List<Clip> files){
        LinearLayout form=e.box(false,Editor.PANEL);
        e.hint(form,files.size()+" sources · "+(k<0?"One scene per line, up to 30. Sources repeat in order.":"Choose a source for each shot.")+" · Creates a new project.");
        Spinner ratio=new Spinner(e);ratio.setAdapter(new ArrayAdapter<>(e,android.R.layout.simple_spinner_dropdown_item,formats));e.add(form,ratio,-1,48,0);
        Spinner[] slots=new Spinner[3];
        if(k>=0)for(int j=0;j<3;j++){
            Spinner slot=slots[j]=new Spinner(e);
            slot.setAdapter(new ArrayAdapter<>(e,android.R.layout.simple_spinner_dropdown_item,files.stream().map(c->c.name).toArray(String[]::new)));
            slot.setSelection(j%files.size());e.add(form,slot,-1,46,0);
        }
        EditText text=new EditText(e);text.setMinLines(3);text.setMaxLines(7);text.setHint("One scene per line");
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1800)});
        if(k>=0)text.setText(prompts[k].replace('|','\n'));e.add(form,text,-1,-2,0);
        ScrollView scroll=new ScrollView(e);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(e).setTitle(k<0?"Script to storyboard":names[k]).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Create",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            String[] lines=text.getText().toString().trim().split("\\n+");
            if(lines.length>30||k>=0&&lines.length!=3||Arrays.stream(lines).anyMatch(s->s.trim().isEmpty()||s.length()>160)){
                text.setError("Use "+(k<0?"1–30":"3")+" lines of 1–160 characters");return;
            }
            List<Clip> chosen=new ArrayList<>();
            if(k>=0)for(Spinner slot:slots)chosen.add(files.get(slot.getSelectedItemPosition()));else chosen.addAll(files);
            dialog.dismiss();e.pro.save(assemble(chosen,k,ratio.getSelectedItemPosition(),lines));
        });
    }
    void picked(int code,Intent data){
        ArrayList<Uri> uris=new ArrayList<>();
        if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());}
        else if(data.getData()!=null)uris.add(data.getData());
        if(uris.isEmpty()||uris.size()>30||code>=201&&uris.size()>3){e.toast(code>=201?"Choose one to three sources":"Choose up to 30 sources");return;}
        e.pro.run("Preparing media",(stop,progress)->{
            ArrayList<Clip> files=new ArrayList<>();
            for(Uri uri:uris){if(stop.get())return null;files.add(e.read(uri,false));progress.accept(100*files.size()/uris.size());}
            return ()->{if(code==150)swap(files.get(0));else if(code>=200)template(code-201,files);else insert(code-100,files);};
        });
    }
    void choose(int k){
        if(e.p.bin.isEmpty()){e.pick(100+k);return;}
        e.type.pick(cuts[k]+" · "+lengths[k]+" ms maximum",new String[]{"Select files","Choose from media pool"},i->{
            if(i==0){e.pick(100+k);return;}
            boolean[] used=new boolean[e.p.bin.size()];
            new AlertDialog.Builder(e).setTitle("Cutaways in pool order").setMultiChoiceItems(e.p.bin.stream().map(c->c.name).toArray(String[]::new),used,(d,n,v)->used[n]=v)
                .setPositiveButton("Add",(d,n)->{ArrayList<Clip> list=new ArrayList<>();for(int j=0;j<used.length;j++)if(used[j])list.add(e.p.bin.get(j));if(!list.isEmpty())insert(k,list);})
                .setNegativeButton("Cancel",null).show();
        });
    }
    void catalog(CreativeHub h){
        for(int i=0;i<cuts.length;i++){
            int k=i;h.add("B-roll",cuts[i],"broll cutaway silent overlay "+lengths[i]+"ms",Mark.LAYERS,()->choose(k)).roll=k;
        }
        h.add("B-roll","Replace shot","broll swap overlay",Mark.MEDIA,()->{if(active()!=null)e.pick(150);});
        h.add("B-roll","Slip source","broll trim overlay",Mark.PRECISION,this::slip);
        h.add("B-roll","Stock footage","online pexels pixabay giphy gif illustration vector broll",Mark.PHOTO,()->new Stock(e,true).show());
        h.add("Formats","Script to storyboard","story script scenes local",Mark.TEXT,()->e.pick(200));
        for(int i=0;i<names.length;i++){
            int k=i;h.add("Formats",names[i],"template creator marketing shorts "+prompts[k],Mark.MEDIA,()->e.pick(201+k)).format=k;
        }
        for(int i=0;i<styles.length;i++){
            int k=i;h.add("Captions",styles[i],"subtitles talking head",Mark.TEXT,()->{
                if(!LocalTools.editable(e,Tracks.TEXT))return;
                e.change(()->{e.p.caption=style(k);e.p.wordMode=k==7;e.p.burn=true;e.type.captions=true;e.type.tab=0;e.page=7;e.expanded=false;});
                if(Cue.timeline(e.p).isEmpty())e.toast("Style ready · Choose Auto captions");
            }).subtitle=k;
        }
        for(int i=0;i<formats.length;i++){
            int k=i;h.add("Social",formats[i],"aspect ratio canvas shorts reels",Mark.COMPARE,()->e.type.pick(formats[k],new String[]{"Fit all shots","Crop all shots to fill"},n->{
                if(LocalTools.editable(e,Tracks.MAIN))e.change(()->{e.p.shape=shapes[k];for(Clip c:e.p.cuts)c.fill=n==1;});
            }));
        }
        int[][] delivery={{1,720,30},{1,1080,30},{2,1080,30},{0,1080,24},{0,1080,60},{3,1080,30}};
        String[] exports={"Vertical draft","Vertical full HD","Square 1080","Wide 24 fps","Wide 60 fps","Feed 1080"};
        for(int i=0;i<delivery.length;i++){
            int[] d=delivery[i];String preset=exports[i];
            h.add("Social",preset,"export format resolution canvas "+d[1]+"p "+d[2]+"fps",Mark.EXPORT,()->{
                if(!LocalTools.editable(e,Tracks.MAIN))return;
                e.type.pick(preset+" · "+d[1]+"p · "+d[2]+" fps",
                    new String[]{"Fit all shots","Crop all shots to fill"},n->e.change(()->{
                        e.p.shape=d[0];e.p.resolution=d[1];e.p.fps=d[2];
                        for(Clip c:e.p.cuts)c.fill=n==1;
                        e.panels[3]=0;e.page=3;
                    }));
            });
        }
        h.add("Social","Find highlights","repurpose long video",Mark.CUT,()->h.video(()->e.type.pick("Active, well-lit sections",new String[]{"10 seconds","20 seconds","30 seconds"},i->e.scan(e.p.current(),.39f,5*(i+1)))));
        h.add("Social","Review fillers","remove words interview",Mark.TEXT,()->{
            if(WordEdit.visible(e.p.current()).isEmpty())e.toast("Run Auto captions on this shot first");else WordEdit.show(e,e.p.current());
        });
        h.add("Social","Drive & desktop","cloud backup save browser",Mark.EXPORT,()->new Portable(e).menu());
        h.add("Social","Usage guide","privacy rights licenses cost",Mark.PANEL,()->new AlertDialog.Builder(e).setTitle("Before publishing")
            .setMessage("Bundled edits have no export fee. Stock search uses a provider key and sends your query. Check usage rights, releases and commercial terms. Optional models need downloads. Gemini uses your account and may incur costs.\n\nReview transcripts, automated crops and claims. Get consent for voices and likenesses. Only share approved footage. Drive storage and network limits apply. Test 4K on your device before committing to a shoot.")
            .setPositiveButton("Close",null).show());
    }
}
