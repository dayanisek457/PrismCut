package studio.prismcut;
import android.app.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.function.*;
import studio.prismcut.Icon.Mark;
import static studio.prismcut.Editor.*;

final class TypePanel {
    final Editor e;
    int index,tab;
    boolean captions;
    View glass;
    final Map<String,Typeface> faces=new HashMap<>();
    List<Cue> lines=Collections.emptyList();
    TypePanel(Editor e){this.e=e;}
    Title current(){
        if(captions)return e.p.caption;
        if(e.p.titles.isEmpty())return null;
        index=Math.max(0,Math.min(index,e.p.titles.size()-1));return e.p.titles.get(index);
    }
    void attach(){
        glass=new View(e){
            float downX,downY;
            int x,y;
            Title drag;
            @Override protected void onDraw(Canvas c){
                int w=e.screen.getWidth(),h=e.screen.getHeight();if(w<1||h<1)return;
                c.save();c.translate(e.screen.getLeft(),e.screen.getTop());c.clipRect(0,0,w,h);
                long time=e.p.cursor;
                for(Title t:e.p.titles)if(t.visible(time))Captions.draw(c,t,time,faces,w,h);
                if(e.p.burn)for(Cue q:lines){
                    if(q.from>time)break;
                    if(q.to>time){
                        Title t=e.p.caption.copy();t.start=q.from;t.end=q.to;t.text=q.text;
                        Captions.draw(c,t,time,faces,w,h,q);break;
                    }
                }
                c.restore();
            }
            @Override public boolean onTouchEvent(MotionEvent ev){
                int w=e.screen.getWidth(),h=e.screen.getHeight();if(w<1||h<1)return false;
                if(ev.getActionMasked()==MotionEvent.ACTION_DOWN){
                    drag=current();
                    if(drag==null||!captions&&!drag.visible(e.p.cursor)){drag=null;return false;}
                    e.pause();downX=ev.getX();downY=ev.getY();x=drag.x;y=drag.y;return true;
                }
                if(drag==null||drag!=current())return false;
                if(ev.getActionMasked()==MotionEvent.ACTION_MOVE){
                    drag.x=Math.max(0,Math.min(100,x+Math.round(100*(ev.getX()-downX)/w)));
                    drag.y=Math.max(0,Math.min(100,y+Math.round(100*(ev.getY()-downY)/h)));
                    invalidate();
                }else if(ev.getActionMasked()==MotionEvent.ACTION_UP||ev.getActionMasked()==MotionEvent.ACTION_CANCEL){
                    int a=drag.x,b=drag.y;drag.x=x;drag.y=y;
                    if(ev.getActionMasked()==MotionEvent.ACTION_UP&&(x!=a||y!=b)){
                        e.snapshot();drag.x=a;drag.y=b;e.persist();post(()->{if(e.page==7)e.inspector(false);});
                    }
                    drag=null;invalidate();
                }
                return true;
            }
        };
        glass.setContentDescription("Drag to position selected text");
        e.monitor.addView(glass);
    }
    void update(){
        boolean visible=e.page==7&&e.p.current()!=null;
        glass.setVisibility(visible?View.VISIBLE:View.GONE);
        if(visible){lines=Cue.display(e.p);glass.invalidate();}
    }
    void amend(Runnable change){
        e.pause();e.snapshot();change.run();e.persist();e.inspector(false);e.timeline.invalidate();glass.invalidate();
    }
    void edit(Title original){
        if(e.p.current()==null){e.toast("Add a clip first");return;}
        e.pause();EditText input=new EditText(e);input.setMinLines(3);input.setMaxLines(8);
        input.setGravity(Gravity.TOP|Gravity.START);input.setHint("Enter text or emoji");input.setText(original==null?"":original.text);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(600)});
        new AlertDialog.Builder(e).setTitle(original==null?"New text layer":"Edit text").setView(input)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,i)->{
                String s=input.getText().toString().trim();if(s.isEmpty()){e.toast("Enter some text first");return;}
                if(original!=null)amend(()->original.text=s);else add(s,e.prefs.getInt("template",0));
            }).show();
    }
    long startTime(){return e.p.cursor>=e.p.total()-1?e.p.start(e.p.selected):e.p.cursor;}
    long endTime(long at){return Math.min(e.p.total(),at+new int[]{1000,2000,3000,5000,10000}[e.prefs.getInt("titleLength",2)]);}
    void add(String s,int preset){
        long at=startTime();place(new Title(s,at,endTime(at)).preset(preset));
    }
    void place(Title... layers){
        Title t=layers[0];
        e.change(()->{
            long preview=0;for(Title layer:layers)if(layer.enter!=0)preview=Math.max(preview,layer.start-t.start+layer.ms);
            e.p.seek(t.start+Math.min(t.duration()/2,preview));
            index=e.p.titles.size();Collections.addAll(e.p.titles,layers);captions=false;tab=0;e.page=7;e.expanded=false;
        });
    }
    void pick(String title,String[] names,IntConsumer run){
        e.pause();new AlertDialog.Builder(e).setTitle(title).setItems(names,(d,i)->run.accept(i)).show();
    }
    void select(int i){
        captions=false;index=i;Title t=current();
        if(t!=null)e.seek(Math.min(e.p.total()-1,t.start+Math.min(t.ms,t.duration()/2)));
        e.inspector(true);e.timeline.invalidate();
    }
    void panel(){
        LinearLayout l=e.side,r=e.row(l);
        Title t=current();
        boolean compact=e.phone()&&t!=null&&!captions;
        if(compact){
            e.button(r,"＋",()->pick("Add",new String[]{"New text","Sticker","Captions"},i->{
                if(i==0)edit(null);
                else if(i==1)e.library("Stickers");
                else{captions=true;e.inspector(true);e.timeline.invalidate();}
            }),ACCENT,0).setContentDescription("Add text, sticker or captions");
        }else{
        e.button(r,"＋ Text",()->edit(null),ACCENT,1);
        e.button(r,"Sticker",()->e.library("Stickers"),BUTTON,1);
        e.button(r,"Captions",()->{captions=!captions;e.inspector(true);e.timeline.invalidate();},captions?ACTIVE:BUTTON,1).setPadding(0,0,0,0);
        }
        if(captions){
            e.subtitlePanel(e.p.current());
            e.header(l,"STYLE FOR ALL CAPTIONS");
        }else if(t==null){
            e.hint(l,"Add a layer at the playhead. Drag it in the viewer to position it. Drag the ends of its timeline bar to trim.");
            e.full(l,"Import SRT subtitles",()->e.pick(20),BUTTON);
            return;
        }else{
            if(!compact)r=e.row(l);
            e.button(r,"T"+(index+1)+"  ▾",()->pick("Text layers",e.p.titles.stream().map(a->Timeline.time(a.start)+"   "+a.text.replace('\n',' ')).toArray(String[]::new),this::select),BUTTON,0);
            e.button(r,t.text,()->edit(t),ACTIVE,1).setTooltipText("Edit text");
            new Icon(e,r,Mark.EYE,t.hidden?"Show text":"Hide text",()->amend(()->t.hidden=!t.hidden),t.hidden?BUTTON:ACTIVE,false);
            if(t.start>=e.p.total())e.full(l,"Outside edit  ·  Move to playhead",()->amend(()->t.move(e.p.cursor,e.p.total())),ACTIVE);
            else if(!t.visible(e.p.cursor)&&!t.hidden)e.full(l,"Go to layer  ·  "+Timeline.time(t.start),()->select(index),BUTTON);
        }
        r=e.row(l);String[] names={"Style","Layout","Motion","Time"};
        if(captions&&tab==3)tab=0;
        for(int i=0;i<(captions?3:4);i++){
            int choice=i;
            TextView v=e.button(r,names[i],()->{tab=choice;e.inspector(true);},tab==i?ACTIVE:BUTTON,1);
            v.setPadding(0,0,0,0);v.setTextSize(12);
        }
        if(tab==0)style(t);
        if(tab==1){
            e.hint(l,"Drag in the viewer to reposition the selected text.");
            LinearLayout a=e.row(l);
            for(int i=0;i<3;i++){
                int k=i;new Icon(e,a,new Mark[]{Mark.ALIGN_LEFT,Mark.CENTER,Mark.ALIGN_RIGHT}[i],new String[]{"Start","Center","End"}[i],
                    ()->amend(()->t.align=k),t.align==i?ACTIVE:0,false);
            }
            e.button(a,"Recenter",()->amend(()->{t.x=t.y=50;t.rotation=0;}),BUTTON,1);
            if(!e.section("Position & typography"))return;
            slide("Position X",0,100,t.x,v->t.x=v);slide("Position Y",0,100,t.y,v->t.y=v);
            slide("Rotation (°)",-180,180,t.rotation,v->t.rotation=v);slide("Wrap width (%)",15,100,t.width,v->t.width=v);
            slide("Tracking",-5,40,t.spacing,v->t.spacing=v);slide("Line spacing (%)",-20,100,t.leading,v->t.leading=v);
        }
        if(tab==2){
            e.full(l,"In   /   "+Title.moves[t.enter],()->pick("Entrance",Title.moves,i->amend(()->t.enter=i)),BUTTON);
            e.full(l,"Out   /   "+Title.moves[t.exit],()->pick("Exit",Title.moves,i->amend(()->t.exit=i)),BUTTON);
            if(t.enter!=0)slide("In (ms)",50,2500,t.ms,v->{if(t.outMs==0)t.outMs=t.ms;t.ms=v;});
            if(t.exit!=0)slide("Out (ms)",50,2500,t.outMs==0?t.ms:t.outMs,v->t.outMs=v);
            e.full(l,t.animate?"Pan and zoom  ·  On":"＋ Animate position and size",()->amend(()->{
                t.animate=!t.animate;if(t.animate){t.endX=t.x;t.endY=t.y;t.endSize=Math.min(32,t.size+2);}
            }),t.animate?ACTIVE:BUTTON);
            if(t.animate){
                slide("End X",0,100,t.endX,v->t.endX=v);slide("End Y",0,100,t.endY,v->t.endY=v);
                slide("End size",2,32,t.endSize,v->t.endSize=v);
            }
        }
        if(tab==3)timing(t);
    }
    void slide(String label,int lo,int hi,int value,IntConsumer fn){
        e.slider(label,lo,hi,value,v->{fn.accept(v);glass.invalidate();});
    }
    void timing(Title t){
        LinearLayout l=e.side;
        e.hint(l,Timeline.time(t.start)+"   →   "+Timeline.time(t.end));
        LinearLayout r=e.row(l);
        e.button(r,"Set in",()->{if(e.p.cursor<t.end)amend(()->t.start=e.p.cursor);else e.toast("Choose a time before the end");},BUTTON,1);
        e.button(r,"Set out",()->{if(e.p.cursor>t.start)amend(()->t.end=e.p.cursor);else e.toast("Choose a time after the start");},BUTTON,1);
        if(!e.section("Timing & layer actions"))return;
        e.full(l,"Move to playhead",()->amend(()->t.move(e.p.cursor,e.p.total())),BUTTON);
        e.full(l,"Match shot",()->amend(()->{t.start=e.p.start(e.p.selected);t.end=t.start+e.p.current().duration();}),BUTTON);
        e.full(l,"Full timeline",()->amend(()->{t.start=0;t.end=e.p.total();}),BUTTON);
        e.full(l,"Split at playhead",()->{
            if(e.p.cursor<=t.start||e.p.cursor>=t.end){e.toast("Move inside the text layer");return;}
            amend(()->{Title b=t.copy();t.end=b.start=e.p.cursor;e.p.titles.add(++index,b);});
        },BUTTON);
        r=e.row(l);
        e.button(r,"To back",()->amend(()->{e.p.titles.remove(t);e.p.titles.add(0,t);index=0;}),BUTTON,1);
        e.button(r,"To front",()->amend(()->{e.p.titles.remove(t);e.p.titles.add(t);index=e.p.titles.size()-1;}),BUTTON,1);
        e.full(l,"Create narration",()->e.media.speak(t.text,t.start),BUTTON);
        r=e.row(l);
        e.button(r,"Duplicate",()->amend(()->{Title b=t.copy();b.y=b.y>85?b.y-10:b.y+10;index=e.p.titles.size();e.p.titles.add(b);}),BUTTON,1);
        e.button(r,"Delete",()->e.change(()->e.p.titles.remove(t)),ACTIVE,1);
    }
    void deviceFonts(Title t){
        ArrayAdapter<String> fonts=new ArrayAdapter<String>(e,android.R.layout.simple_list_item_1,Title.fonts){
            public View getView(int i,View recycled,ViewGroup parent){
                TextView name=(TextView)super.getView(i,recycled,parent);
                name.setTypeface(Typeface.create(Title.faces[i],Typeface.NORMAL));name.setTextSize(21);return name;
            }
        };
        new AlertDialog.Builder(e).setTitle("Device fonts").setAdapter(fonts,(d,i)->amend(()->{t.font=i;t.file="";})).show();
    }
    void style(Title t){
        LinearLayout l=e.side,r;
        if(e.phone()){
            r=e.row(l);
            e.button(r,t.file.isEmpty()?Title.fonts[t.font]+"  ▾":new File(t.file).getName()+"  ▾",()->pick("Font",new String[]{"Search Google Fonts","Device fonts","Import TTF or OTF"},i->{
                if(i==0)new FontShelf(e,t).show();
                else if(i==1)deviceFonts(t);
                else e.pick(19);
            }),ACTIVE,1);
            e.button(r,"Templates",()->e.library("Templates"),BUTTON,1);
        }else{
        e.full(e.side,t.file.contains("/GoogleFonts/")?"Google Fonts  ·  "+new File(t.file).getName().replace(".ttf",""):"Search Google Fonts",()->new FontShelf(e,t).show(),ACTIVE);
        r=e.row(l);
        e.button(r,"Templates",()->e.library("Templates"),BUTTON,1);
        e.button(r,t.file.isEmpty()?Title.fonts[t.font]+"  ▾":"Custom  ▾",()->deviceFonts(t),BUTTON,1);
        e.icon(r,Mark.PLUS,"Import TTF or OTF",()->e.pick(19));
        }
        slide("Size (% of frame height)",2,32,t.size,v->t.size=v);
        color("Fill",t.ink,v->t.ink=v);
        if(!e.phone()||e.section("Formatting")){
        r=e.row(l);
        e.button(r,"B",()->amend(()->t.bold=!t.bold),t.bold?ACTIVE:BUTTON,1).setTypeface(Typeface.DEFAULT_BOLD);
        e.button(r,"I",()->amend(()->t.italic=!t.italic),t.italic?ACTIVE:BUTTON,1).setTypeface(Typeface.DEFAULT,Typeface.ITALIC);
        TextView u=e.button(r,"U",()->amend(()->t.under=!t.under),t.under?ACTIVE:BUTTON,1);u.setPaintFlags(u.getPaintFlags()|Paint.UNDERLINE_TEXT_FLAG);
        e.button(r,"AA",()->amend(()->t.upper=!t.upper),t.upper?ACTIVE:BUTTON,1);
        }
        if(captions){
            e.full(l,t.highlight==0?"Highlight spoken word":"Spoken word  ·  On",()->amend(()->{
                t.highlight=t.highlight==0?0xffffed63:0;
                if(t.highlight!=0)e.p.wordMode=false;
                update();
            }),t.highlight==0?BUTTON:ACTIVE);
            if(t.highlight!=0)color("Highlight",t.highlight,v->t.highlight=v);
        }
        slide("Opacity (%)",0,100,t.alpha,v->t.alpha=v);
        if(!e.section("Outline, shadow & background"))return;
        color("Outline",t.edge,v->t.edge=v);slide("Stroke",0,18,t.outline,v->t.outline=v);
        slide("Shadow",0,100,t.shadow,v->t.shadow=v);
        color("Background",t.box,v->t.box=v);slide("Background opacity (%)",0,100,t.shade,v->t.shade=v);
        slide("Corner radius",0,100,t.round,v->t.round=v);

    }
    void color(String name,int value,IntConsumer set){
        String hex=String.format(Locale.ROOT,"#%06X",value&0xffffff);
        e.full(e.side,name+"   "+hex+"   ✎",()->e.input(name+"  #RRGGBB",hex,s->{
            if(!s.matches("#?[0-9a-fA-F]{6}")){e.toast("Use six hex digits");return;}
            amend(()->set.accept(Color.parseColor(s.startsWith("#")?s:"#"+s)));
        }),BUTTON);
        LinearLayout r=e.row(e.side);
        for(int n:new int[]{-1,0xff121212,0xffff5252,0xffffb341,0xffffed63,0xff64eabe,0xff4b99ff,0xffba8aff,0xffff85bb}){
            View dot=new View(e);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
            bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);bg.setColor(n);
            if(n==value)bg.setStroke(e.dp(3),ACCENT);dot.setBackground(bg);
            dot.setContentDescription(name+String.format(Locale.ROOT," #%06X",n&0xffffff));
            dot.setFocusable(true);dot.setOnClickListener(v->amend(()->set.accept(n)));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,e.dp(25),1);lp.setMargins(e.dp(2),e.dp(5),e.dp(2),e.dp(5));r.addView(dot,lp);
        }
    }
    void font(Uri uri){
        Title t=current();if(t==null||uri==null)return;
        load(uri,true,data->{
            File f=File.createTempFile("font",".ttf",e.getFilesDir());
            try{
                try(FileOutputStream s=new FileOutputStream(f)){s.write(data);}
                Typeface.createFromFile(f);
                return ()->t.file=f.getAbsolutePath();
            }catch(Exception ex){f.delete();throw ex;}
        });
    }
    void subtitles(Uri uri){
        if(uri==null)return;
        Project snapshot;
        try{snapshot=Project.load(e.p.save());}catch(Exception ex){e.error("Timeline unavailable",ex);return;}
        load(uri,false,data->{
            int count=Cue.importSrt(snapshot,new String(data,java.nio.charset.StandardCharsets.UTF_8));
            if(count==0)throw new IOException("No valid cues inside this timeline");
            return ()->{e.p=snapshot;captions=true;e.p.burn=true;tab=0;e.toast(count+" subtitle lines added");};
        });
    }
    interface Reader {Runnable parse(byte[] bytes)throws Exception;}
    void load(Uri uri,boolean font,Reader parse){
        e.pause();e.showBusy(font?"Reading font…":"Reading subtitles…");
        e.io.execute(()->{
            try(InputStream s=e.getContentResolver().openInputStream(uri);ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] block=new byte[16384];int n;
                while((n=s.read(block))!=-1){if(data.size()+n>(font?16777216:1048576))throw new IOException("File too large");data.write(block,0,n);}
                Runnable change=parse.parse(data.toByteArray());
                e.ui.post(()->{if(e.isDestroyed())return;e.hideBusy();e.change(change);});
            }catch(Exception ex){e.ui.post(()->{if(!e.isDestroyed()){e.hideBusy();e.error("Import failed",ex);}});}
        });
    }
}
