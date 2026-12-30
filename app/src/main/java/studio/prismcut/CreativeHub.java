package studio.prismcut;
import android.app.*;

import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import studio.prismcut.Icon.Mark;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;
import static studio.prismcut.LibraryPacks.*;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;


/** Local tools and explicit online search destinations. Cards execute the editor's undoable operations. */
final class CreativeHub {
    static final String[] groups={"All","Saved","Tools","Presets","Templates","Effects","Stickers","Transitions","Animations","Sounds","Color","B-roll","Formats","Captions","Social","Masks","Lighting"};
    static final String[] grades={"Monochrome","Warm print","Cool shadows","Soft light","Golden hour","Alpine","Dusk","High key",
        "Quiet morning","Amber print","Poolside","Jade shadows","Rose dusk","Graphite","Bright kitchen","Concert lights"};
    static final int[][] recipes={{0,12,-100},{3,14,7,30,4,-14,0,9,24},{0,16,-10,-14,0,-12,3,7,20,-28,28,0,0,20,-10},
        {9,-14,-8,8,2,12},{5,12,16,24,5,-8,0,6,12},{3,20,7,-24,-4,-8,2,4,8},{-15,16,-6,-16,13,-12,1,3,32},{18,-7,4,3,0,10,5},
        {5,-8,-14,5,1,9,3,-7,4},{1,15,-11,28,2,4,1,-9,16},{6,11,17,-12,-9,3,4,-3,6},{-4,13,-12,-6,-12,-6,2,-7,15},{-3,8,1,7,16,5,1,-8,17},{0,20,-82,-4,0,-6,0,5,14},{7,3,6,3,-2,4,5,-4,0},{-5,24,20,-12,9,-7,2,4,26}};
    static final String[] stickers={
        "✨ Sparkle","🔥 Fire","❤️ Heart","🎬 Movie","✈️ Plane","💬 Chat","✅ Check","🎵 Music","⚡ Lightning","🎉 Party","⭐ Star","➜ Arrow",
        "📍 Location","🌍 Earth","🗺️ Map","🚀 Rocket","🚆 Train","🏔️ Mountain","🏝️ Island","🌅 Sunset","🌊 Wave","☀️ Sun","🌙 Moon","🌈 Rainbow",
        "😂 Laugh","😍 Love","🥹 Moved","🤯 Mind blown","😎 Cool","😱 Shock","🙃 Upside down","🤔 Think","🥳 Celebrate","😭 Cry","👀 Eyes","💀 Skull",
        "👇 Down","👆 Up","👉 Right","👈 Left","👍 Like","👏 Clap","🤝 Handshake","🙌 Cheers","💪 Strong","✌️ Peace","🫶 Hands","👋 Hello",
        "🔔 Bell","📸 Camera","🎙️ Microphone","🎧 Headphones","🎮 Gaming","💡 Idea","🏆 Trophy","⏱️ Timer","💥 Boom","💯 Perfect","❌ Cross","⚠️ Warning",
        "🐶 Dog","🐱 Cat","🦋 Butterfly","🌻 Flower","🌿 Leaf","🍀 Luck","❄️ Snow","🪐 Planet","☕ Coffee","🍕 Pizza","🍿 Popcorn","🎂 Cake",
        "📌 Pin","💼 Work","🎯 Target","🔑 Key","🛫 Takeoff","🚁 Helicopter","🌋 Volcano","🌌 Galaxy","🏙️ Skyline","🏕️ Camping","🚲 Bike","🎤 Singer","📚 Books","🎓 Graduation","🔬 Science","💎 Gem","🛒 Cart","🎁 Gift","⏳ Hourglass","🍋 Lemon","🌶️ Spicy","🍓 Strawberry","🐝 Bee","🌵 Cactus"};
    final Editor e;
    final ArrayList<Card> all=new ArrayList<>(),shown=new ArrayList<>();
    final Set<String> saved;

    final boolean applyStyle;
    int group;
    Dialog dialog;
    GridView grid;
    EditText query;
    TextView count;
    LinearLayout tabs;
    HorizontalScrollView rail;
    final class Card {
        String group,name,terms,glyph="",id;
        LensPacks.Light light;int mask;
        Mark mark;
        Runnable action;
        int callout=-1,roll=-1,format=-1,subtitle=-1,style=-1,badge=-1,pair=-1,camera=-1,transition=-2,motion=-1;
        Card(String category,String title,String tags,Mark icon,Runnable task){
            group=category;name=title;id=category+"/"+name;mark=icon;action=task;
            terms=normalize(category+" "+title+" "+tags);
        }
    }
    Card add(String g,String name,String tags,Mark mark,Runnable task){
        Card card=new Card(g,name,tags,mark,task);all.add(card);return card;
    }
    void tool(String title,String tags,Mark icon,Runnable task){add("Tools",title,tags,icon,task);}
    CreativeHub(Editor e,String entry){
        this.e=e;group=Math.max(0,Arrays.asList(groups).indexOf(entry));
        applyStyle=e.page==7&&e.type.current()!=null;
        saved=new HashSet<>(e.prefs.getStringSet("library.saved",Collections.emptySet()));
        populate();
    }
    void populate(){
        add("Sounds","Freesound","online music songs sound effects mp3",Mark.AUDIO,()->new Freesound(e).show());
        LensPacks.catalog(this);
        new Creator(e).catalog(this);
        new StudioPacks(e).catalog(this);
        tool("Quick actions","smart automatic offline",Mark.BOLT,e::quick);
        tool("Smart mask","select person object magic mask",Mark.MASK,()->SmartSubject.pick(e,4));
        tool("Portrait focus","background blur subject",Mark.PORTRAIT,()->SmartSubject.start(e,3,false));
        tool("Subject color pop","monochrome scene",Mark.COLOR,()->SmartSubject.start(e,4,false));
        tool("Subject spotlight","darken surroundings",Mark.LIGHT,()->SmartSubject.start(e,5,false));
        tool("Background mosaic","pixelate background",Mark.GRID,()->SmartSubject.start(e,6,false));
        tool("Lift subject","light foreground",Mark.PHOTO,()->SmartSubject.start(e,7,false));
        tool("Smart reframe","automatic follow camera",Mark.FOCUS,()->Reframe.automatic(e,false));
        tool("Smart vertical","portrait 9:16 follow",Mark.PORTRAIT,()->Reframe.automatic(e,true));
        tool("Smart finish","auto color photo movement",Mark.BOLT,()->QuickActions.finish(e,true));
        tool("Animate photos","timeline zoom",Mark.KEY,()->QuickActions.motion(e));
        tool("Add fades","all clips transitions",Mark.COMPARE,()->QuickActions.fades(e));
        tool("Background remover","cutout remove background key green screen person",Mark.LAYERS,()->LocalTools.background(e));
        tool("Image enhancer","enhance photo video detail contrast denoise",Mark.FX,()->LocalTools.enhance(e));
        for(int i=0;i<LocalTools.voiceNames.length;i++){
            int k=i;tool(LocalTools.voiceNames[i],"audio speech isolate denoise cleaner",Mark.AUDIO,()->LocalTools.chooseVoice(e,k));
        }
        tool("Extract audio","from video detach separate sound",Mark.CUT,()->e.media.capture(false));
        tool("Adjust effects","strength texture blur mosaic sharpen retouch",Mark.PANEL,()->Looks.open(e,0));
        tool("Clip actions","split trim duplicate replace delete",Mark.CUT,e::clipMenu);
        tool("Track locks","ripple protect editing",Mark.LAYERS,()->e.p.tracks.panel(e));
        tool("Toggle marker","add remove bookmark chapter",Mark.PRECISION,()->{if(LocalTools.editable(e,Tracks.MARK))e.toggleMarker();});
        tool("Mix audio","mixer volume buses",Mark.AUDIO,()->{e.panels[2]=3;e.gotoPage(2);});
        tool("Import subtitles","srt captions",Mark.TEXT,()->e.pick(20));
        tool("Load LUT","cube color grade",Mark.COLOR,()->e.pick(17));
        tool("Narrate","text to speech piper voiceover",Mark.AUDIO,()->NeuralVoice.compose(e));
        tool("Record","camera teleprompter audio mic voiceover",Mark.AUDIO,e.audioRecorder::open);
        tool("Auto captions","subtitles transcribe",Mark.TEXT,()->{e.type.captions=true;e.type.tab=0;e.gotoPage(7);});
        tool("Balance & cut silence","volume remove pauses",Mark.PRECISION,()->video(()->Dialogue.offer(e,e.p.current())));
        tool("Match color","auto grade scene",Mark.COLOR,()->AutoLook.offer(e));
        tool("Follow subject type","auto reframe track subject",Mark.COMPARE,()->Reframe.choose(e,e.p.current()));
        tool("Freeze frame","hold photo",Mark.PHOTO,()->e.media.capture(true));
        tool("Upscale frame 4×","enlarge photo esrgan",Mark.MEDIA,()->e.captureFrame(1));
        tool("Find beats","music markers sync",Mark.AUDIO,e.pro::beats);
        for(int i=0;i<QuickStyles.names.length;i++){
            int k=i;add("Presets",QuickStyles.names[i],"quick styles filter",Mark.FX,()->look(c->QuickStyles.apply(c,k)));
        }
        for(int i=0;i<sets.length;i++){
            int k=i;add("Templates",sets[k],"two layer title intro outro",Mark.TEXT,()->create(e,k)).pair=k;
        }
        for(int i=0;i<Title.styles.length;i++){
            int k=i;add("Templates",Title.styles[i],"titles text captions",Mark.TEXT,()->template(k)).style=i;
        }
        for(int i=0;i<Clip.styles.length;i++){
            int k=i;add("Effects",i==0?"Clear look":Clip.styles[i],"look filter",Mark.FX,()->look(c->{
                c.style=k;c.intensity=100;
            }));
        }
        String[] textureNames={"Frosted glass","Soft mosaic","Big pixels","RGB split","Night grain","Diffusion","Crisp bloom","Reset texture"};
        // Blur, pixel size, fringe, grain, glow, sharpen.
        int[][] textures={{12,0,0,15,4,0},{2,14,0,0,0,0},{0,46,0,0,0,0},{0,0,82,0,0,6},
            {0,0,3,68,0,4},{3,0,0,0,43,0},{0,0,0,0,25,25},{0,0,0,0,0,0}};
        for(int i=0;i<textures.length;i++){
            int[] v=textures[i];
            add("Effects",textureNames[i],"texture blur grain pixels glow",Mark.FX,()->look(c->{
                c.blur=v[0];c.pixel=v[1];c.fringe=v[2];c.grain=v[3];c.glow=v[4];c.sharpen=v[5];
            }));
        }
        for(int i=0;i<badges.length;i++){
            int k=i;add("Stickers",badges[k],"label badge",Mark.TEXT,()->{
                if(!LocalTools.editable(e,Tracks.TEXT))return;
                long at=e.type.startTime();e.type.place(badge(k,at,e.type.endTime(at)));
            }).badge=k;
        }
        for(String s:stickers){
            int pos=s.indexOf(' ');String emoji=s.substring(0,pos);
            add("Stickers",s.substring(pos+1),"emoji "+emoji,Mark.TEXT,()->{
                if(LocalTools.editable(e,Tracks.TEXT))e.type.add(emoji,6);
            }).glyph=emoji;
        }
        for(int i=-1;i<Clip.transitions.length;i++){
            int k=i;add("Transitions",k<0?"No transition":Clip.transitions[k],"clip entrance exit fade",Mark.COMPARE,()->shot(()->{
                Clip c=e.p.current();c.transition=Math.max(0,k);
                c.fade=k<0?0:c.fade>0?c.fade:new int[]{150,250,350,500,1000}[e.prefs.getInt("edgeLength",2)];
            })).transition=i;
        }
        for(int i=0;i<cameras.length;i++){
            int k=i;add("Animations",cameras[k],"camera motion video clip photo",Mark.PHOTO,()->{
                Clip c=e.p.current();
                if(!c.keys.points.isEmpty()){e.toast("This clip uses framing keyframes. Clear them first in Motion.");return;}
                shot(()->camera(c,k));
            }).camera=i;
        }
        for(int i=0;i<Title.moves.length;i++){
            int k=i;add("Animations",Title.moves[i],"motion title text sticker captions in out",Mark.KEY,()->motion(k)).motion=i;
        }
        for(int i=0;i<MediaTools.sounds.length;i++){
            int k=i;add("Sounds",MediaTools.sounds[i],"audio sfx",Mark.AUDIO,()->e.media.sound(k));
        }
        for(int i=0;i<grades.length;i++){
            int k=i;add("Color",grades[k],"grade filter looks",Mark.COLOR,()->shot(()->e.p.current().replaceGrade(Arrays.copyOf(recipes[k],Project.COUNT))));
        }
    }
    void video(Runnable r){if(e.p.current().still())e.toast("Select a video first");else r.run();}
    void look(java.util.function.Consumer<Clip> apply){
        Layer layer=Looks.selected(e);
        if(layer==null){shot(()->apply.accept(e.p.current()));return;}
        if(!LocalTools.editable(e,Tracks.video(layer.track)))return;
        e.change(()->{
            apply.accept(layer.clip);
            if(e.p.cursor<layer.at||e.p.cursor>=layer.end())e.p.seek(layer.at);
        });
        e.toast("Applied to overlay · "+layer.clip.name);
    }
    void shot(Runnable r){
        if(!LocalTools.editable(e,Tracks.MAIN))return;
        e.pause();e.release();
        e.change(()->{
            Project.Clip c=e.p.current();
            if(e.p.cursor>=e.p.total()-1)e.p.seek(e.p.start(e.p.selected)+c.duration()/2);
            r.run();
        });
        e.toast("Applied to clip "+(e.p.selected+1)+" · "+e.p.current().name);
    }
    void template(int k){
        if(!LocalTools.editable(e,Tracks.TEXT))return;
        if(applyStyle){
            Title t=e.type.current();e.type.amend(()->t.preset(k));return;
        }
        EditText text=new EditText(e);text.setHint("Your title");text.setMaxLines(5);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});
        new AlertDialog.Builder(e).setTitle(Title.styles[k]).setView(text).setNegativeButton("Cancel",null)
            .setPositiveButton("Add title",(d,i)->{
                String s=text.getText().toString().trim();if(!s.isEmpty())e.type.add(s,k);else e.toast("Enter a title first");
            }).show();
    }
    void motion(int k){
        if(!LocalTools.editable(e,Tracks.TEXT))return;
        if(e.page!=7){
            e.type.captions=false;
            int match=-1;
            for(int i=0;i<e.p.titles.size();i++)if(e.p.titles.get(i).visible(e.p.cursor))match=i;
            if(match<0){e.toast("Select a title, sticker or captions in Text first");return;}
            e.type.index=match;
        }
        Title t=e.type.current();if(t==null){e.toast("Add a title or sticker first");return;}
        String target=e.type.captions?"Captions":t.text;
        e.type.pick(Title.moves[k]+" · "+target.substring(0,Math.min(24,target.length())),new String[]{"Entrance","Exit","Both"},i->{
            e.change(()->{if(i!=1)t.enter=k;if(i!=0)t.exit=k;e.type.tab=2;e.page=7;e.expanded=false;});
        });
    }
    static String normalize(String s){
        return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").replaceAll("[-_/·]+"," ").trim().toLowerCase(Locale.ROOT);
    }
    String[] categories(){
        String[] result=groups.clone();
        for(int i=0;i<groups.length;i++){
            int n=0;
            for(Card card:all)if(i==0||(i==1?saved.contains(card.id):groups[i].equals(card.group)))n++;
            result[i]+="   ·   "+n;
        }
        return result;
    }
    void filter(String s){
        String[] parts=normalize(s).split("\\s+");shown.clear();
        outer:for(Card card:all){
            if(group==1&&!saved.contains(card.id)||group>1&&!groups[group].equals(card.group))continue;
            for(String part:parts)if(!card.terms.contains(part))continue outer;
            shown.add(card);
        }
        // Interleave categories so the first screen is not filled by one pack.
        if(group==0&&s.trim().isEmpty()){
            Map<String,ArrayDeque<Card>> rows=new LinkedHashMap<>();
            for(String g:new String[]{"Masks","Lighting","Templates","Effects","Animations","B-roll","Tools","Color","Captions","Stickers"})
                rows.put(g,new ArrayDeque<>());
            for(Card card:shown)rows.computeIfAbsent(card.group,k->new ArrayDeque<>()).add(card);
            int size=shown.size();shown.clear();
            while(shown.size()<size)for(ArrayDeque<Card> row:rows.values())if(!row.isEmpty())shown.add(row.remove());
        }
        if(grid!=null){
            count.setText(shown.isEmpty()?(group==0?"No results · Try a different keyword":group==1&&s.isEmpty()?"Hold a card to save it":"No matches · Tap here to search all"):
                groups[group]+"   ·   "+shown.size()+" items   ·   Hold to "+(group==1?"unsave":"save"));
            ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();grid.setSelection(0);
        }
    }
    void select(int k){
        group=k;
        for(int i=0;i<tabs.getChildCount();i++){
            TextView v=(TextView)tabs.getChildAt(i);boolean active=groups[k].equals(v.getText().toString());v.setTextColor(active?ACCENT:TEXT);v.setSelected(active);
            if(active)rail.post(()->{if(v.isSelected())rail.smoothScrollTo(Math.max(0,v.getLeft()-e.dp(24)),0);});
        }
        filter(query.getText().toString());
    }
    void favorite(Card card){
        if(!saved.remove(card.id))saved.add(card.id);
        e.prefs.edit().putStringSet("library.saved",new HashSet<>(saved)).apply();
        if(group==1)filter(query.getText().toString());else grid.invalidateViews();
        e.toast(saved.contains(card.id)?"Saved · "+card.name:"Removed from Saved");
    }
    void launch(Card card){
        if(card.name.equals("Freesound")||card.name.equals("Stock footage")||card.group.equals("Formats")||card.name.equals("Drive & desktop")||card.name.equals("Usage guide")){dialog.dismiss();card.action.run();return;}
        if(e.p.current()==null){e.toast("Add a photo or video first");return;}
        if(e.p.hdr&&!card.group.equals("Tools")&&!card.group.equals("Sounds")){e.toast("Switch to SDR to apply this item");return;}
        dialog.dismiss();card.action.run();
    }
    void resize(){
        android.content.res.Configuration cfg=e.getResources().getConfiguration();
        dialog.getWindow().setLayout(e.dp(Math.min(850,cfg.screenWidthDp)),e.dp(Math.min(760,cfg.screenHeightDp)));
    }
    void show(){
        e.pause();

        dialog=new Dialog(e,android.R.style.Theme_Material_NoActionBar);
        LinearLayout body=e.box(false,BG);int pad=e.dp(e.phone()?8:12);body.setPadding(pad,pad/2,pad,pad);
        LinearLayout head=e.row(body);
        e.button(head,"Browse ▾",()->e.type.pick("Library categories",categories(),k->{
            query.setText("");select(k);
        }),BUTTON,1);
        e.button(head,"Stock",()->{Stock stock=new Stock(e,false);stock.onInsert=dialog::dismiss;stock.show();},PANEL,0);
        e.button(head,"Sounds",()->{Freesound sounds=new Freesound(e);sounds.onInsert=dialog::dismiss;sounds.show();},PANEL,0);
        e.button(head,"Done",dialog::dismiss,ACTIVE,0);
        query=new EditText(e);query.setHint("Search tools, looks, stickers…");query.setHintTextColor(MUTED);
        query.setSingleLine();query.setTextSize(e.phone()?14:15);query.setTextColor(TEXT);query.setPadding(pad,0,pad,0);
        GradientDrawable field=new GradientDrawable();field.setCornerRadius(pad);field.setColor(PANEL);query.setBackground(field);
        LinearLayout search=e.row(body);e.add(search,query,0,e.phone()?40:46,1);
        TextView clear=e.button(search,"Clear",()->query.setText(""),PANEL,0);
        clear.setVisibility(View.GONE);clear.setContentDescription("Clear Library search");
        rail=new HorizontalScrollView(e);tabs=e.box(true,BG);rail.addView(tabs);
        e.add(body,rail,MATCH_PARENT,e.phone()?42:50,0);
        LinkedHashSet<String> order=new LinkedHashSet<>(Arrays.asList("All","Saved","Masks","Lighting","Effects","Templates","Animations","Transitions","Stickers","Color"));
        order.addAll(Arrays.asList(groups));
        for(String name:order)e.button(tabs,name,()->{query.setText("");select(Arrays.asList(groups).indexOf(name));},PANEL,0);
        count=e.label("",12,MUTED);e.add(body,count,MATCH_PARENT,30,0);
        count.setOnClickListener(v->{if(shown.isEmpty()&&group!=0)select(0);});
        grid=new GridView(e);grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(e.dp(e.phone()?108:128));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setHorizontalSpacing(e.dp(8));grid.setVerticalSpacing(e.dp(8));
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return shown.size();}
            public Card getItem(int i){return shown.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                Tile tile=recycled instanceof Tile?(Tile)recycled:new Tile();tile.bind(getItem(i));return tile;
            }
        });
        e.add(body,grid,MATCH_PARENT,0,1);
        grid.setOnItemClickListener((parent,v,i,id)->{if(i>=0&&i<shown.size())launch(shown.get(i));});
        grid.setOnItemLongClickListener((parent,v,i,id)->{if(i>=0&&i<shown.size())favorite(shown.get(i));return true;});
        select(group);
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){clear.setVisibility(s.length()>0?View.VISIBLE:View.GONE);filter(s.toString());}
            public void afterTextChanged(Editable s){}
        });
        query.setOnEditorActionListener((v,id,event)->{grid.requestFocus();((android.view.inputmethod.InputMethodManager)e.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(),0);return true;});
        dialog.setContentView(body);Window window=dialog.getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        window.setBackgroundDrawable(new ColorDrawable(BG));
        View.OnLayoutChangeListener resizeListener=(v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot)resize();
        };
        e.root.addOnLayoutChangeListener(resizeListener);
        dialog.setOnDismissListener(d->e.root.removeOnLayoutChangeListener(resizeListener));
        dialog.show();resize();
        rail.post(()->{for(int i=0;i<tabs.getChildCount();i++)if(tabs.getChildAt(i).isSelected())rail.scrollTo(Math.max(0,tabs.getChildAt(i).getLeft()-pad),0);});
    }
    final long opened=android.os.SystemClock.uptimeMillis();
    final class Tile extends LinearLayout {
        final TextView label,kind;
        Card card;
        final View art;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Title sample,second;
        Tile(){
            super(e);setOrientation(VERTICAL);
            GradientDrawable shape=new GradientDrawable();shape.setColor(PANEL);shape.setCornerRadius(e.dp(10));setBackground(shape);
            art=new View(e){protected void onDraw(Canvas c){drawArt(c,getWidth(),getHeight());}};
            e.add(this,art,MATCH_PARENT,e.phone()?40:46,0);
            label=e.label("",14,TEXT);label.setSingleLine(false);label.setMaxLines(2);label.setGravity(Gravity.CENTER);
            label.setPadding(e.dp(4),0,e.dp(4),0);e.add(this,label,MATCH_PARENT,e.phone()?34:39,0);
            kind=e.label("",11,MUTED);kind.setHorizontallyScrolling(false);kind.setGravity(Gravity.CENTER);e.add(this,kind,MATCH_PARENT,e.phone()?19:22,0);
        }
        void bind(Card item){
            card=item;label.setText(item.name);boolean star=saved.contains(item.id);
            String category=item.name.equals("Stock footage")||item.name.equals("Freesound")?"Online · API key":item.group.equals("Formats")?"New project":item.roll>=0?"Up to "+Creator.lengths[item.roll]/1000f+" s":item.pair>=0?"Two layers":item.style>=0?(applyStyle?"Style selection":"New title"):
                item.group.equals("Animations")?(item.motion>=0?"Text / sticker":"Clip motion"):item.group;
            if(Looks.selected(e)!=null){
                if(Arrays.asList("Presets","Effects","Masks","Lighting").contains(item.group))category="Overlay · "+item.group;
                if(Arrays.asList("Transitions","Color").contains(item.group)||item.group.equals("Animations")&&item.motion<0)category="Main · "+item.group;
            }
            kind.setText((star?"★  ":"")+category);kind.setTextColor(star?ACCENT:MUTED);
            setContentDescription(item.name+", "+item.group+(star?", saved":""));
            sample=second=null;
            if(item.motion>=0){
                sample=new Title("Aa",0,2000);sample.enter=sample.exit=item.motion;sample.ms=700;sample.size=48;
            }else if(item.callout>=0){
                sample=StudioPacks.badge(item.callout,0,2000);sample.size=21;sample.y=50;
            }else if(item.subtitle>=0){
                sample=Creator.style(item.subtitle);sample.text="Speak";sample.end=2000;sample.size=34;sample.y=50;
            }else if(item.format>=0){
                sample=new Title("Scene 1",0,2000).preset(new int[]{7,5,10,11,1,3,9,2}[item.format%8]);
                sample.size=28;sample.align=1;sample.y=50;
            }else if(item.badge>=0){
                sample=badge(item.badge,0,2000);sample.size=32;
            }else if(item.pair>=0){
                Title[] layers=pair(item.pair,"Title","Subtitle",0,2000);
                sample=layers[0];second=layers[1];sample.size=sample.endSize=27;sample.y=sample.endY=32;
                second.y=75;second.size=17;
            }else if(item.style>=0){
                sample=new Title("Aa",0,2000).preset(item.style);sample.x=sample.endX=50;sample.y=sample.endY=50;
                sample.size=sample.endSize=48;sample.align=1;
            }
            art.invalidate();
        }
        void drawArt(Canvas canvas,int w,int h){
            if(card==null)return;
            if(sample!=null){
                long frame=1000;
                if(card.motion>0&&android.animation.ValueAnimator.areAnimatorsEnabled()){
                    frame=(android.os.SystemClock.uptimeMillis()-opened)%2000;art.postInvalidateDelayed(50);
                }
                Captions.draw(canvas,sample,frame,e.type.faces,w,h);
                if(second!=null)Captions.draw(canvas,second,1000,e.type.faces,w,h);
                return;
            }
            paint.setStyle(Paint.Style.FILL);paint.setColor(TEXT);paint.setTextAlign(Paint.Align.CENTER);
            if(card.mask!=0){LensPacks.silhouette(canvas,paint,w,h,card.mask);return;}
            if(card.light!=null){card.light.draw(canvas,paint,w,h);return;}
            if(!card.glyph.isEmpty()){paint.setTextSize(e.dp(27));canvas.drawText(card.glyph,w/2f,h*.8f,paint);return;}
            if(card.roll>=0){
                canvas.save();canvas.translate(w*.5f-h,h*.19f);canvas.scale(h,h);
                paint.setColor(0xff49547b);canvas.drawRoundRect(0,0,2,.75f,.08f,.08f,paint);
                paint.setColor(0xff82ddc6);canvas.drawRoundRect(.06f,.54f,1.94f,.67f,.03f,.03f,paint);
                int n=card.roll==0?5:card.roll==1?3:card.roll>=6&&card.roll<=8?1:2;
                for(int i=0;i<n;i++){
                    paint.setColor(i%2==0?0xffffa262:0xffffd4a9);
                    float a=1.92f*i/n+.06f,b=1.92f*(i+1)/n;
                    if(card.roll==6)a=1.25f;if(card.roll==7)b=1.25f;if(card.roll==8){a=.55f;b=1.45f;}
                    canvas.drawRoundRect(a,.08f,b,.45f,.04f,.04f,paint);
                }
                canvas.restore();return;
            }
            if(card.camera>=0||card.transition>=-1){
                canvas.save();canvas.translate(w*.5f,h*.52f);
                float unit=h*.45f;
                canvas.scale(unit,unit);canvas.clipRect(-1.6f,-.95f,1.6f,.95f);
                float t=.5f;
                if(android.animation.ValueAnimator.areAnimatorsEnabled()&&(card.camera>=0||card.transition>=0)){
                    t=((android.os.SystemClock.uptimeMillis()-opened)%2400)/2400f;
                    art.postInvalidateDelayed(50);
                }
                int alpha=255;
                if(card.camera>=0){
                    int[] pose=poses[card.camera];float f=t*t*(3-2*t);
                    canvas.translate(1.6f*(pose[1]+(pose[4]-pose[1])*f)/100,(pose[2]+(pose[5]-pose[2])*f)/100);
                    float z=(pose[0]+(pose[3]-pose[0])*f)/100;canvas.scale(z,z);
                }else if(card.transition>=0){
                    float a=Math.min(1,Math.min(t,1-t)*3),delta=(t<.5f?1:-1)*(1-a)*(1-a);
                    if(card.transition==1)canvas.drawColor(Color.WHITE);
                    alpha=(int)(255*a);float zoom=1;
                    switch(card.transition){
                        case 2,5->{canvas.translate((card.transition==2?1:-1)*3.2f*delta,0);alpha=255;}
                        case 3,6->{canvas.translate(0,(card.transition==3?1:-1)*2*delta);alpha=255;}
                        case 4->zoom+=.6f*Math.abs(delta);
                        case 7->{canvas.rotate(-110*delta);zoom+=.7f*Math.abs(delta);}
                        case 8->zoom-=.8f*Math.abs(delta);
                        case 9->canvas.scale(1-.98f*Math.abs(delta),1);
                        case 10->{canvas.rotate(18*delta);canvas.translate(1.6f*delta,0);}
                        case 11->{canvas.translate(3.2f*delta,2*delta);alpha=255;}
                        case 13,14->{canvas.translate((card.transition==13?3.2f:-3.2f)*delta,-2*delta);alpha=255;}
                        case 15->{canvas.rotate(160*delta);zoom-=.88f*Math.abs(delta);}
                        case 16->{canvas.translate(3.2f*delta+.288f*(float)Math.sin(12*delta),0);alpha=255;}
                        case 17->{canvas.rotate(-34*delta);zoom+=1.6f*Math.abs(delta);}
                        case 18->{canvas.translate(1.6f*delta,0);canvas.scale(1-.95f*Math.abs(delta),1);}
                        case 12->zoom+=.35f*(float)Math.sin(5*Math.abs(delta));
                    }
                    canvas.scale(zoom,zoom);
                }
                paint.setColor(0xff645797);paint.setAlpha(alpha);canvas.drawRect(-1.6f,-1,1.6f,1,paint);
                paint.setColor(0xffffb16e);paint.setAlpha(alpha);canvas.drawCircle(.55f,-.24f,.37f,paint);
                paint.setColor(0xff383776);paint.setAlpha(alpha);canvas.drawOval(-1.6f,.02f,1.54f,1.9f,paint);
                paint.setColor(0xff80dac3);paint.setAlpha(alpha);canvas.drawRect(-1.6f,.58f,1.6f,1,paint);
                canvas.restore();return;
            }
            int tint=switch(card.group){
                case "Effects","Presets","Color"->0xffffbc90;
                case "Transitions","Animations"->0xffc7b2fc;
                case "Sounds"->0xff83c7ff;
                default->ACCENT;
            };
            paint.setColor(tint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f);
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.save();canvas.translate(w*.5f-h*.27f,h*.28f);canvas.scale(h*.54f/24,h*.54f/24);
            canvas.drawPath(card.mark.path,paint);canvas.restore();
        }
    }
}
