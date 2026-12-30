package studio.prismcut;

import android.app.*;
import studio.prismcut.Icon.Mark;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;

import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.transformer.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Project.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class Editor extends Activity {
    static final int PANEL=0xff1a1e29, BG=0xff0f121a, BUTTON=0xff272d3b, TEXT=0xfff2f5fc,
        MUTED=0xffa4afc4, ACCENT=0xffff9369, ACTIVE=0xff433027;
    static final int IMPORT=10, MUSIC=11, SAVE=12, PHOTO=13;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService artwork=Executors.newSingleThreadExecutor();
    volatile int artworkRevision;
    void resetArtwork(){
        artworkRevision++;thumbs.clear();strips.clear();requested.clear();
    }
    void bindThumbnail(ImageView image,String uri){
        image.setTag(uri);image.setImageBitmap(thumbs.get(uri));image.setBackgroundColor(BG);
    }
    // Preserve scroll position and in-flight touches when an image finishes loading.
    void updateThumbnail(ViewGroup rows,String uri,Bitmap bitmap){
        for(int i=0;i<rows.getChildCount();i++){
            View row=rows.getChildAt(i);
            if(row instanceof LinearLayout && ((LinearLayout)row).getChildAt(0) instanceof ImageView){
                ImageView image=(ImageView)((LinearLayout)row).getChildAt(0);
                if(uri.equals(image.getTag()))image.setImageBitmap(bitmap);
            }
        }
    }
    final ExecutorService io=Executors.newSingleThreadExecutor();
    final Map<String,Bitmap> thumbs=new HashMap<>();
    final Map<String,Bitmap[]> strips=new HashMap<>();
    final HashSet<String> requested=new HashSet<>();
    final ArrayDeque<String> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    Project p=new Project();
    String key;
    SharedPreferences prefs;
    int page=0, palette=0, scopeMode=1;
    final Workspace workspace=new Workspace(this);
    boolean poolOpen=false, studioTools=false, showInspector=false;
    LinearLayout dock, bottom, film;
    HorizontalScrollView reel, strip;


    int stripHeight;
    boolean colorPage(){return page==1;}
    int[] copied;
    Bitmap stillFrame;
    File stillPng;
    boolean capturing;
    java.util.concurrent.atomic.AtomicBoolean enlarging;
    boolean bypass,active,busy,expanded;
    LinearLayout compact,center,viewer,root,bin,side,top,tools,transport;
    ScrollView sideScroll,binScroll;
    FrameLayout monitor;
    SurfaceView screen;
    Timeline timeline;
    TextView clock,project,status; Icon play;
    LinearLayout empty;
    CompositionPlayer player;
    Transformer encoder;
    AlertDialog progress;
    File temp;
    SplitExport retry;
    void clearRetry(){if(retry!=null){retry.clear();retry=null;}}
    Scope scope;
    long lastScope;
    String[] tabs={"Cut","Color","Audio","Deliver"};
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean horizontal,int color){
        LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        l.setGravity(horizontal?Gravity.CENTER_VERTICAL:Gravity.START);l.setBackgroundColor(color);return l;
    }
    int dim(int x){return x<0?x:dp(x);}
    void add(LinearLayout parent,View view,int w,int h,float weight){
        parent.addView(view,new LinearLayout.LayoutParams(dim(w),dim(h),weight));
    }
    TextView label(String t,int size,int color){
        if(color==ACCENT)color=workspace.accent();
        TextView v=new TextView(this);v.setText(t);v.setTextSize(phone()?Math.max(10,size-1):size);v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);
        int inset=dp(phone()?6:9);v.setPadding(inset,0,inset,0);return v;
    }
    TextView button(LinearLayout row,String name,Runnable action,int bg,float weight){
        TextView v=label(name,13,bg==ACCENT?BG:bg==ACTIVE?ACCENT:TEXT);
        v.setHorizontallyScrolling(false);v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        v.setBackground(workspace.surface(bg));
        v.setSelected(bg==ACTIVE);
        v.setOnClickListener(x->action.run());v.setFocusable(true);v.setMinWidth(dp(40));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(weight>0?0:WRAP_CONTENT,dp(phone()?34:38),weight);
        int gap=dp(phone()?1:2);lp.setMargins(gap,gap,gap,gap);row.addView(v,lp);return v;
    }
    TextView btn(LinearLayout row,String text,Runnable action){return button(row,text,action,BUTTON,0);}
    void fill(LinearLayout l){add(l,new View(this),0,1,1);}
    void header(LinearLayout l,String text){TextView v=label(text,11,MUTED);v.setLetterSpacing(.09f);add(l,v,MATCH_PARENT,phone()?28:34,0);}
    LinearLayout row(LinearLayout l){LinearLayout r=box(true,0);add(l,r,MATCH_PARENT,WRAP_CONTENT,0);return r;}
    void full(LinearLayout l,String text,Runnable action,int bg){button(row(l),text,action,bg,1);}
    void hint(LinearLayout l,String text){
        TextView v=label(text,13,MUTED);v.setSingleLine(false);int pad=dp(phone()?6:8);v.setPadding(dp(9),pad,dp(9),pad);add(l,v,MATCH_PARENT,WRAP_CONTENT,0);
    }
    void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    void error(String title,Throwable ex){
        Diagnostics.record(this,"failure.txt",title,ex);android.util.Log.e("PrismCut",title,ex);if(isDestroyed()||isFinishing())return;
        Throwable why=ex;while(why.getCause()!=null&&why!=why.getCause())why=why.getCause();
        new AlertDialog.Builder(this).setTitle(title).setMessage(why.toString()).setPositiveButton("Close",null).show();
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);welcome=b==null;
        Diagnostics.install(this);
        if(b!=null&&b.containsKey("png")){
            String f=b.getString("png","");
            if(f.matches("enlarged[0-9]+[.]png"))stillPng=new File(getCacheDir(),f);
        }
        prefs=getSharedPreferences("edits",MODE_PRIVATE); key=prefs.getString("current","film0");
        try{if(prefs.contains(key))p=Project.load(prefs.getString(key,""));}
        catch(Exception ex){key="film"+System.currentTimeMillis();error("Unable to reopen project",ex);}
        audioLane=Math.max(0,p.audio.size()-1);
        pro.snap=prefs.getBoolean("snap",false);scopeMode=prefs.getInt("scope",1);
        root=box(false,BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(root);
        top=box(true,PANEL);top.setPadding(dp(6),0,dp(6),0);add(root,top,MATCH_PARENT,phone()?40:44,0);
        center=box(true,BG);add(root,center,MATCH_PARENT,0,1);
        workspace.setup();
        binScroll=new ScrollView(this);bin=box(false,PANEL);binScroll.addView(bin);binScroll.setBackgroundColor(PANEL);
        sideScroll=new ScrollView(this);side=box(false,PANEL);sideScroll.addView(side);sideScroll.setBackgroundColor(PANEL);
        int width=getResources().getConfiguration().screenWidthDp;
        add(center,binScroll,Math.min(326,Math.max(158,width/4)),MATCH_PARENT,0);
        viewer=box(false,BG);add(center,viewer,0,MATCH_PARENT,1);
        monitor=new FrameLayout(this);monitor.setBackgroundColor(0xff08090b);add(viewer,monitor,MATCH_PARENT,0,1);
        screen=new SurfaceView(this);monitor.addView(screen);type.attach();
        monitor.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->fit());
        empty=box(false,0);empty.setGravity(Gravity.CENTER);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.prism);add(empty,mark,60,60,0);
        add(empty,label("Start your edit",20,TEXT),WRAP_CONTENT,40,0);
        button(empty,"＋  Add media",this::sources,ACCENT,0);
        monitor.addView(empty,new FrameLayout.LayoutParams(MATCH_PARENT,MATCH_PARENT));
        monitor.setOnClickListener(v->{if(p.current()!=null)toggle();});
        monitor.setOnTouchListener(new MaskGesture(this));
        status=label("",12,0xffffb398);status.setBackgroundColor(0xc0191c22);status.setVisibility(View.GONE);
        monitor.addView(status,new FrameLayout.LayoutParams(MATCH_PARENT,dp(32),Gravity.BOTTOM));
        transport=box(true,BG);transport.setGravity(Gravity.CENTER);add(viewer,transport,MATCH_PARENT,phone()?40:46,0);
        workspace.transport();
        side.setPadding(dp(6),0,dp(6),dp(12));bin.setPadding(dp(5),0,dp(5),dp(12));
        add(center,sideScroll,Math.min(328,Math.max(232,width/4)),MATCH_PARENT,0);
        reel=new HorizontalScrollView(this);film=box(true,0xff11151f);reel.addView(film);
        add(root,reel,MATCH_PARENT,75,0);
        dock=box(true,PANEL);int sh=getResources().getConfiguration().screenHeightDp;
        add(root,dock,MATCH_PARENT,Math.max(168,Math.min(286,(int)(sh*.34f))),0);
        strip=new HorizontalScrollView(this);strip.setFillViewport(true);strip.setHorizontalScrollBarEnabled(false);
        tools=box(true,BG);strip.addView(tools);add(root,strip,MATCH_PARENT,44,0);
        timeline=new Timeline(this);stripHeight=Math.max(126,Math.min(234,(int)(sh*.28f)));
        add(root,timeline,MATCH_PARENT,stripHeight,0);
        compact=box(false,BG);compact.setGravity(Gravity.CENTER_VERTICAL);add(center,compact,0,MATCH_PARENT,1);
        bottom=box(true,BG);add(root,bottom,MATCH_PARENT,50,0);
        refresh();persist();
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(root!=null)root.post(()->{workspace.transport();layoutPanels();navigation();toolbar();inspector(false);timeline.post(()->{timeline.follow();fit();});});
    }
    boolean phone(){return getResources().getConfiguration().smallestScreenWidthDp<540;}
    boolean narrowHeight(){
        android.content.res.Configuration cfg=getResources().getConfiguration();
        return cfg.screenHeightDp<500&&cfg.screenWidthDp>cfg.screenHeightDp;
    }
    float panelWeight(int height){
        if(!phone())return workspace.lite()?.65f:.85f;
        return height>=680&&(page==0||page==4)?.70f:.85f;
    }
    void layoutPanels(){
        int width=getResources().getConfiguration().screenWidthDp,h=getResources().getConfiguration().screenHeightDp;
        boolean portrait=width<=h;
        boolean pool=!expanded&&poolOpen&&(page==0||page==4);
        center.setOrientation(portrait?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        viewer.setLayoutParams(new LinearLayout.LayoutParams(portrait?MATCH_PARENT:0,portrait?0:MATCH_PARENT,1));
        binScroll.setLayoutParams(new LinearLayout.LayoutParams(portrait?MATCH_PARENT:dp(Math.min(326,Math.max(180,width/4))),portrait?0:MATCH_PARENT,portrait?.85f:0));
        int sideWidth=page==1?Math.max(240,(int)(width*.34f)):page>=7?Math.min(372,Math.max(276,width/3)):Math.min(326,Math.max(232,width/4));
        if(narrowHeight())sideWidth=Math.min(410,width/2);
        sideScroll.setLayoutParams(new LinearLayout.LayoutParams(portrait?MATCH_PARENT:dp(sideWidth),portrait?0:MATCH_PARENT,portrait?panelWeight(h):0));
        binScroll.setVisibility(pool?View.VISIBLE:View.GONE);
        boolean panel=!expanded&&(showInspector||page!=0)&&!(pool&&(portrait||width<1000));
        sideScroll.setVisibility(panel?View.VISIBLE:View.GONE);
        type.update();
        boolean grade=colorPage()&&!expanded;
        boolean shortScreen=narrowHeight();
        if(shortScreen!=(strip.getParent()==compact)){
            ((ViewGroup)strip.getParent()).removeView(strip);
            ((ViewGroup)timeline.getParent()).removeView(timeline);
            if(shortScreen){compact.addView(strip);compact.addView(timeline);}
            else{root.addView(strip,root.indexOfChild(bottom));root.addView(timeline,root.indexOfChild(bottom));}
        }
        compact.setVisibility(shortScreen&&!grade&&!expanded&&!pool&&!panel&&page==0?View.VISIBLE:View.GONE);
        dock.getLayoutParams().height=dp(shortScreen?204:Math.max(168,Math.min(286,(int)(h*.34f))));
        dock.setVisibility(grade?View.VISIBLE:View.GONE);
        reel.setVisibility(grade&&h>=(portrait?850:560)?View.VISIBLE:View.GONE);
        int base=Math.max(126,Math.min(210,(int)(h*(portrait?.17f:.24f))));
        if(h<500&&!portrait&&!panel&&!pool&&!expanded){
            base=121;
        }
        if(workspace.studio()&&!shortScreen&&h>=700)base+=24;
        if(!shortScreen)base=Math.max(126,base-(workspace.lite()?22:phone()?10:0));
        timeline.getLayoutParams().height=dp(base+(p.layers.isEmpty()?0:26)+(p.titles.isEmpty()?0:28)+timeline.extraHeight());
        timeline.requestLayout();
        timeline.setVisibility(expanded||grade||page==3||h<500&&(panel||pool)?View.GONE:View.VISIBLE);
        strip.getLayoutParams().height=dp(phone()?(workspace.lite()?48:44):workspace.lite()?60:52);
        strip.setVisibility(p.current()==null||expanded||page!=0||workspace.singleRow()&&!workspace.precision()||(pool||panel)&&(h<800||!workspace.precision()&&width<540)?View.GONE:View.VISIBLE);
    }
    void fit(){
        int w=monitor.getWidth(),h=monitor.getHeight();if(w*h==0)return;
        float scale=Math.min(w/(float)p.width(),h/(float)p.height());
        int sw=Math.round(p.width()*scale),sh=Math.round(p.height()*scale);
        if(screen.getLayoutParams().width!=sw||screen.getLayoutParams().height!=sh)screen.setLayoutParams(new FrameLayout.LayoutParams(sw,sh,Gravity.CENTER));
    }
    void gotoPage(int k){
        pause();
        boolean restart=uiPending||(page==7)!=(k==7)||p.monitor&&k!=3||bypass&&k!=1;
        if(k!=1)bypass=false;
        if(p.monitor&&k!=3)p.monitor=p.patches=false;
        if(k==4){poolOpen=studioTools=false;panels[4]=0;}
        int previous=page;page=k;
        if(restart)preview();
        expanded=false;toolbar();layoutPanels();navigation();inspector(true);timeline.follow();timeline.focusTrack();
        if(previous!=page)workspace.enter(sideScroll.getVisibility()==View.VISIBLE?sideScroll:strip);
    }
    final Suite suite=new Suite(this);
    final AudioRecorder audioRecorder=new AudioRecorder(this);
    final Voiceover mic=new Voiceover(this);
    final Workbench pro=new Workbench(this);
    final TypePanel type=new TypePanel(this);
    final MediaTools media=new MediaTools(this);
    Icon icon(LinearLayout row,Mark mark,String name,Runnable action){
        return new Icon(this,row,mark,name,action,0,false);
    }
    void divider(LinearLayout l){
        View line=new View(this);line.setBackgroundColor(0xff454545);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(1),dp(20));lp.setMargins(dp(6),0,dp(6),0);l.addView(line,lp);
    }
    Director director;
    void agent(){
        if(busy)return;
        director=new Director(this);director.open();
    }
    final int[] panels=new int[9];
    int tabs(String... names){
        int target=page;
        LinearLayout row=row(side);
        for(int i=0;i<names.length;i++){
            int k=i;
            TextView v=button(row,names[k],()->{panels[target]=k;inspector(true);workspace.enter(side);},panels[target]==k?ACTIVE:PANEL,1);
            v.setPadding(0,0,0,0);v.setTextSize(phone()?11:12);
        }
        return panels[target];
    }
    final Set<String> sections=new HashSet<>();
    boolean section(String name){
        boolean open=sections.contains(name)!=prefs.getBoolean("details",false);
        TextView v=button(row(side),(open?"−   ":"＋   ")+name,()->{
            if(!sections.remove(name))sections.add(name);
            inspector(false);
        },open?ACTIVE:BUTTON,1);
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);return open;
    }
    void clipMenu(){
        pause();if(p.current()==null){pick(IMPORT);return;}
        type.pick("Clip "+(p.selected+1)+"  ·  "+p.current().name,
            new String[]{"Split here","Trim start here","Trim end here","Duplicate","Transition","Fit timeline","Delete clip"},i->{
                switch(i){
                    case 0->cut(0);case 1->cut(-1);case 2->cut(1);
                    case 3->change(()->{int n=p.selected+1;p.cuts.add(n,p.current().copy());p.select(n);});
                    case 4->transition();case 5->timeline.zoomBy(1/timeline.zoom);
                    case 6->change(p::remove);
                }
            });
    }
    void home(){
        poolOpen=showInspector=studioTools=false;gotoPage(0);
    }
    @Override public void onBackPressed(){
        if(expanded||page!=0||showInspector||poolOpen||studioTools){home();return;}
        super.onBackPressed();
    }
    void navigation(){
        top.removeAllViews();bottom.removeAllViews();
        int width=getResources().getConfiguration().screenWidthDp;
        Icon logo=icon(top,Mark.HOME,"Projects",this::projects);
        logo.setOnLongClickListener(v->{diagnostics();return true;});
        if(!workspace.lite()&&width>=520&&(page==0||page==4))new Icon(this,top,Mark.MEDIA,"Media pool",()->{
            poolOpen=!poolOpen;if(poolOpen&&width<1000&&page==0)showInspector=false;
            expanded=false;layoutPanels();navigation();
        },binScroll.getVisibility()==View.VISIBLE?ACTIVE:0,false);

        if(width>=520)divider(top);
        icon(top,Mark.UNDO,"Undo",()->history(undo,redo));icon(top,Mark.REDO,"Redo",()->history(redo,undo));
        project=button(top,p.name+"   ▾",this::projects,PANEL,1);
        if(width>=760&&(page==0||page>=5))new Icon(this,top,Mark.PANEL,"Clip inspector",()->{
            if(page>=5){poolOpen=false;showInspector=true;gotoPage(0);return;}
            poolOpen=false;showInspector=!showInspector;expanded=false;layoutPanels();navigation();
        },page==0&&showInspector?ACTIVE:0,false);
        if(colorPage())new Icon(this,top,Mark.COMPARE,"Bypass grade",()->{pause();bypass=!bypass;preview();navigation();},bypass?ACTIVE:0,false);
        if(width>=900)add(top,label(p.width()+" × "+p.height(),12,MUTED),WRAP_CONTENT,40,0);
        if(width>=720)button(top,Workspace.names[workspace.mode]+"  ▾",this::settings,ACTIVE,0);
        if(workspace.lite()&&width<720)icon(top,Mark.ADJUST,"Settings",this::settings);
        else new Icon(this,top,Mark.BOLT,"Quick actions",this::quick,ACTIVE,false);
        new Icon(this,top,Mark.EXPORT,"Export movie",this::export,ACCENT,false);
        workspace.navigation(width);
    }
    void quick(){new QuickActions(this).show();}
    void settings(){new PreferencesPanel(this).show();}
    void library(String group){new CreativeHub(this,group).show();}
    void moreTools(){new Navigator(this);}
    void filmstrip(){
        film.removeAllViews();if(!colorPage())return;
        for(int i=0;i<p.cuts.size();i++){
            int index=i;Clip c=p.cuts.get(i);
            LinearLayout card=box(false,i==p.selected?0xffff5d4d:0xff141414);card.setPadding(dp(2),dp(2),dp(2),dp(2));
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);bindThumbnail(image,c.uri);
            add(card,image,96,48,0);TextView text=label((i+1)+"  "+c.name,10,TEXT);text.setBackgroundColor(PANEL);add(card,text,96,18,0);
            card.setOnClickListener(v->seek(p.start(index)));add(film,card,100,70,0);
        }
        reel.post(()->reel.scrollTo(Math.max(0,dp(100)*p.selected-reel.getWidth()/2+dp(50)),0));
    }
    void shortcut(Mark mark,String name,Runnable action){
        Icon v=new Icon(this,tools,mark,name,action,0,true);
        v.setLayoutParams(new LinearLayout.LayoutParams(workspace.precision()?dp(phone()?58:68):0,dp(phone()?(workspace.lite()?46:42):workspace.lite()?56:50),workspace.precision()?0:1));
    }
    void transition(){
        Clip c=p.current();if(c==null){toast("Add a clip first");return;}
        pause();
        String[] options=new String[Clip.transitions.length+1];options[0]="None";
        System.arraycopy(Clip.transitions,0,options,1,Clip.transitions.length);
        LinearLayout form=box(false,PANEL);
        TextView duration=label("",14,TEXT);add(form,duration,MATCH_PARENT,36,0);
        SeekBar length=new SeekBar(this);length.setMin(50);length.setMax(2000);length.setProgress(c.fade>0?c.fade:new int[]{150,250,350,500,1000}[prefs.getInt("edgeLength",2)]);
        duration.setText("Duration   "+length.getProgress()+" ms");
        length.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){duration.setText("Duration   "+v+" ms");}
        });
        add(form,length,MATCH_PARENT,44,0);
        ListView list=new ListView(this);list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_single_choice,options));
        list.setItemChecked(c.fade>0?c.transition+1:0,true);
        add(form,list,MATCH_PARENT,Math.min(390,getResources().getConfiguration().screenHeightDp/2),0);
        new AlertDialog.Builder(this).setTitle("Clip entrance and exit").setView(form)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,k)->change(()->{
                int choice=list.getCheckedItemPosition();c.transition=Math.max(0,choice-1);
                c.fade=choice>0?length.getProgress():0;
            })).show();
    }
    void toolbar(){
        tools.removeAllViews();
        if(!workspace.precision()){
            strip.scrollTo(0,0);
            if(workspace.lite()){
                new Icon(this,tools,Mark.BOLT,"Auto",this::quick,ACTIVE,true);
                shortcut(Mark.SPLIT,"Split",()->cut(0));
                shortcut(Mark.ADJUST,"Adjust",()->{if(showInspector)home();else openClipTools();});
                shortcut(Mark.FX,"Library",()->library("All"));
                return;
            }

            shortcut(Mark.SPLIT,"Split",()->cut(0));
            shortcut(Mark.ADJUST,"Adjust",()->{if(showInspector)home();else openClipTools();});
            shortcut(Mark.COMPARE,"Transition",this::transition);
            shortcut(Mark.FX,"Effects",()->Looks.open(this,0));
            shortcut(Mark.MORE,"Clip",this::clipMenu);
            return;
        }
        if(workspace.studio()){
            shortcut(Mark.SPLIT,"Split",()->cut(0));
            shortcut(Mark.PRECISION,"Trim",()->pro.open(0));
            shortcut(Mark.KEY,"Keys",()->pro.open(1));
            shortcut(Mark.MARK,"Marker",this::toggleMarker);
            shortcut(Mark.GRID,"Library",()->library("All"));
            shortcut(Mark.TEXT,"Text",()->workspace.target(7));
            shortcut(Mark.PANEL,"Tools",()->pro.open(2));
        }else shortcut(Mark.LEFT,"Simple",()->{studioTools=false;toolbar();strip.scrollTo(0,0);});

        icon(tools,Mark.MEDIA,"Browse sources",()->{if(p.bin.isEmpty())pick(IMPORT);else new AlertDialog.Builder(this)
            .setTitle("Media pool").setItems(p.bin.stream().map(c->c.name).toArray(String[]::new),(d,i)->source(p.bin.get(i))).show();});
        divider(tools);
        if(!workspace.studio()){
        icon(tools,Mark.PRECISION,"Precision trim",()->pro.open(0));
        icon(tools,Mark.KEY,"Video keyframes",()->pro.open(1));
        icon(tools,Mark.MORE,"More editing tools",()->pro.open(2));
        divider(tools);
        }
        icon(tools,Mark.TRIM_IN,"Trim start",()->cut(-1));if(!workspace.studio())icon(tools,Mark.SPLIT,"Split clip",()->cut(0));icon(tools,Mark.TRIM_OUT,"Trim end",()->cut(1));
        icon(tools,Mark.COPY,"Duplicate clip",()->change(()->{int i=p.selected+1;p.cuts.add(i,p.current().copy());p.select(i);}));
        icon(tools,Mark.DELETE,"Delete clip",()->change(p::remove));
        icon(tools,Mark.LEFT,"Move clip earlier",()->change(()->p.move(-1)));icon(tools,Mark.RIGHT,"Move clip later",()->change(()->p.move(1)));
        divider(tools);
        icon(tools,Mark.TEXT,"Add text",()->type.edit(null));icon(tools,Mark.FREEZE,"Freeze frame",()->media.capture(true));
        icon(tools,Mark.EXTRACT,"Extract audio",()->media.capture(false));
        divider(tools);
        if(!workspace.studio())icon(tools,Mark.MARK,"Toggle marker",this::toggleMarker);
        icon(tools,Mark.NEXT,"Next marker",()->{Long n=p.markers.higher(p.cursor);if(n==null&&!p.markers.isEmpty())n=p.markers.first();if(n!=null)seek(n);});
        divider(tools);
        icon(tools,Mark.OUT,"Zoom out",()->timeline.zoomBy(.5f));icon(tools,Mark.IN,"Zoom in",()->timeline.zoomBy(2));
        if(!p.cuts.isEmpty())add(tools,label(Timeline.time(p.total()),12,MUTED),WRAP_CONTENT,40,0);
    }
    void toggleMarker(){snapshot();if(!p.markers.add(p.cursor))p.markers.remove(p.cursor);persist();timeline.invalidate();}
    boolean restoring;
    long cursorBeforeEdit=-1;
    void persist(){
        long anchor=cursorBeforeEdit;cursorBeforeEdit=-1;
        if(!restoring&&(p.tracks.ripple||!p.tracks.locks.isEmpty())&&prefs.contains(key)){
            Project prior=null;
            try{
                prior=Project.load(prefs.getString(key,""));
                if(anchor>=0)prior.seek(anchor);
                p.tracks.reconcile(prior,p);
            }catch(Exception ex){
                if(prior!=null){
                    if(anchor<0)prior.seek(Math.min(prior.total(),p.cursor));p=prior;
                    ui.post(()->{if(!isDestroyed()){refresh();preview();}});
                }
                toast(ex.getMessage()==null?"Track edit unavailable":ex.getMessage());return;
            }
        }
        dashboard.save(key,p.save());
    }
    void snapshot(){cursorBeforeEdit=p.cursor;undo.push(p.save());if(undo.size()>50)undo.removeLast();redo.clear();}
    void history(ArrayDeque<String> from,ArrayDeque<String> to){
        if(from.isEmpty()){toast("No more edits");return;}
        try{Project next=Project.load(from.peek());pause();to.push(p.save());from.pop();p=next;
            editing=null;selectedKey=-1;audioLane=timeline.activeLane();type.index=Math.max(0,Math.min(type.index,p.titles.size()-1));
            restoring=true;try{applyEdit();}finally{restoring=false;}}catch(Exception e){error("History unavailable",e);}
    }
    void change(Runnable task){if(p.current()==null)return;pause();snapshot();task.run();applyEdit();}
    void cut(int dir){
        if(p.current()==null)return;pause();long editCursor=p.cursor;String before=p.save();
        if(!p.cut(dir)){toast("Move the playhead inside the clip");return;}
        cursorBeforeEdit=editCursor;undo.push(before);if(undo.size()>50)undo.removeLast();redo.clear();applyEdit();
    }
    void applyEdit(){bypass=false;persist();refresh();preview();}
    void refresh(){
        layoutPanels();navigation();toolbar();pool();inspector(true);fit();
        empty.setVisibility(p.current()==null?View.VISIBLE:View.GONE);screen.setVisibility(p.current()!=null?View.VISIBLE:View.GONE);
        updateTime();timeline.follow();timeline.focusTrack();
    }
    void updateTime(){if(page==7)type.glass.invalidate();clock.setText(Timeline.time(p.cursor));play.mark=queuedPlay||player!=null&&player.getPlayWhenReady()?Mark.PAUSE:Mark.PLAY;play.invalidate();}
    int shuttleRate;
    final Runnable shuttle=new Runnable(){
        public void run(){
            int rate=shuttleRate;
            if(rate==0||!active||busy||p.current()==null||player==null){shuttleRate=0;return;}
            seek(p.cursor+rate*100L);
            if(p.cursor>0&&p.cursor<p.total()){shuttleRate=rate;ui.postDelayed(this,100);}
        }
    };
    void shuttle(int direction){
        if(player==null||p.current()==null)return;
        int previous=shuttleRate;
        pause();
        if(uiPending){ui.removeCallbacks(redraw);redraw.run();if(player==null)return;}
        if(direction>0&&previous==0){toggle();shuttleRate=1;return;}
        shuttleRate=previous*direction>0?direction*Math.min(8,Math.abs(previous)*2):direction;
        shuttle.run();
    }
    void pause(){queuedPlay=false;shuttleRate=0;ui.removeCallbacks(shuttle);if(player!=null)player.pause();updateTime();}
    void seek(long ms){
        pause();int prev=p.selected;p.seek(ms);
        if(player!=null)player.seekTo(Math.min(p.cursor,Math.max(0,p.total()-1)));
        updateTime();timeline.follow();if(prev!=p.selected)inspector(page!=7);
    }
    void toggle(){
        if(p.current()==null)return;
        if(uiPending){ui.removeCallbacks(redraw);redraw.run();}
        if(resolving){queuedPlay=!queuedPlay;updateTime();return;}
        if(player==null||player.getPlayerError()!=null){
            release();preview();if(resolving)queuedPlay=true;
            if(player==null)return;
        }
        if(shuttleRate!=0||player.getPlayWhenReady())pause();
        else{if(p.cursor>=p.total()-1||player.getPlaybackState()==Player.STATE_ENDED)seek(0);player.play();updateTime();}
    }
    final AudioLane audioCache=new AudioLane();
    boolean resolving,queuedPlay;
    volatile long generation;
    int graphWidth,graphHeight;boolean graphHdr;
    void release(){resolving=queuedPlay=false;generation++;shuttleRate=0;ui.removeCallbacks(shuttle);if(player!=null){CompositionPlayer old=player;player=null;old.release();}}
    void preview(){
        ui.removeCallbacks(redraw);uiPending=false;
        if(!colorPage())bypass=false;
        if(!active||busy||encoder!=null||suite.live!=null)return;
        generation++;
        fit();
        if(player!=null&&(p.width()!=graphWidth||p.height()!=graphHeight||p.monitor!=graphHdr||multi!=p.layered()))release();
        boolean linked=GifSearch.linked(p);
        if(linked||AudioLane.needed(p)){
            release();resolving=true;
            long ticket=generation;String json=p.save();
            status.setText(linked?"Connecting to GIPHY…":"Preparing audio…");status.setVisibility(View.VISIBLE);status.setOnClickListener(null);
            io.execute(()->{
                if(ticket!=generation)return;
                try{
                    Project graph=linked?GifSearch.resolve(this,json):Project.load(json);
                    audioCache.prepare(this,graph,ticket);
                    ui.post(()->{
                        if(ticket!=generation)return;
                        boolean start=queuedPlay;resolving=queuedPlay=false;
                        if(active&&!busy&&!isDestroyed()){
                            playGraph(graph);
                            if(start&&player!=null)toggle();
                        }
                    });
                }catch(Exception ex){ui.post(()->{
                    if(ticket!=generation||isDestroyed())return;
                    release();status.setVisibility(View.VISIBLE);status.setText(!linked?"Audio unavailable · Tap to retry":"GIF unavailable · Check connection and GIPHY key · Tap to retry");
                    status.setOnClickListener(v->preview());
                });}
            });return;
        }
        playGraph(p);
    }
    void playGraph(Project graph){
        Diagnostics.operation=colorPage()?"Grade preview":"Preview";
        status.setOnClickListener(null);status.setClickable(false);status.setVisibility(View.GONE);
        if(p.current()==null){release();return;}
        try{
            if(p.monitor&&(!p.hdr||page!=3)){p.monitor=false;p.patches=false;release();}
            getWindow().setColorMode(p.monitor?android.content.pm.ActivityInfo.COLOR_MODE_HDR:android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT);
            if(player!=null&&multi!=p.layered())release();
            if(player==null){
                graphWidth=p.width();graphHeight=p.height();graphHdr=p.monitor;multi=p.layered();
                CompositionPlayer.Builder builder=new CompositionPlayer.Builder(this);
                if(multi)builder.setVideoGraphFactory(new androidx.media3.effect.MultipleInputVideoGraph.Factory());
                player=builder.build();
                CompositionPlayer watched=player;
                player.addListener(new Player.Listener(){
                    public void onPlayerError(PlaybackException ex){
                        if(watched!=player)return;
                        Diagnostics.record(Editor.this,"failure.txt","Preview",ex);
                        android.util.Log.e("PrismCut","Preview",ex);status.setText("Preview failed · Tap to retry");status.setOnClickListener(v->{release();preview();});status.setVisibility(View.VISIBLE);
                    }
                    public void onPlaybackStateChanged(int state){
                        if(watched==player&&state==Player.STATE_ENDED){pause();p.seek(p.total());timeline.follow();updateTime();}
                    }
                });
                player.setVideoSurfaceView(screen);
            }
            player.pause();player.setComposition(Render.graph(this,graph,bypass,true),Math.min(p.cursor,Math.max(0,p.total()-1)));
            if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();updateTime();
        }catch(Exception|OutOfMemoryError e){release();error("Unable to prepare preview",e);}
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!active)return;
            if(player!=null&&player.isPlaying()){
                int old=p.selected;p.seek(player.getCurrentPosition());timeline.follow();if(p.selected!=old&&page!=7)inspector(true);
            }
            updateTime();
            if(activeDrags==0&&!uiPending&&colorPage()&&scope!=null&&SystemClock.elapsedRealtime()-lastScope>400){
                lastScope=SystemClock.elapsedRealtime();scope.sample(screen,ui);
            }
            ui.postDelayed(this,65);
        }
    };
    @Override protected void onStart(){super.onStart();active=true;if(!busy)preview();ui.post(tick);}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==55){if(grants.length>0&&grants[0]==0)audioRecorder.prepare();else toast("Allow microphone access to record");return;}
        if(code==54){
            if(grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)mic.begin();
            else toast("Voiceover requires microphone permission");
        }
    }
    StreamPreview stream;
    @Override protected void onStop(){if(preparingExport){preparingExport=false;hideBusy();}if(stream!=null){StreamPreview activePreview=stream;activePreview.dialog.dismiss();activePreview.stop();}audioRecorder.stop(false);mic.stop(true);active=false;if(suite.live!=null)suite.live.close();ui.removeCallbacks(tick);persist();release();super.onStop();}
    @Override protected void onDestroy(){
        if(dashboard.dialog!=null)dashboard.dialog.dismiss();
        if(director!=null)director.stop();
        media.close();
        if(enlarging!=null)enlarging.set(true);
        if(encoder!=null)cancelEncoder();
        hideBusy();artworkRevision++;artwork.shutdownNow();
        io.execute(audioCache::clear);io.shutdown();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public boolean onKeyDown(int k,KeyEvent e){
        if(busy)return super.onKeyDown(k,e);
        long step=Math.round(1000f/(p.fps>0?p.fps:30));
        switch(k){
            case KeyEvent.KEYCODE_K:pause();return true;
            case KeyEvent.KEYCODE_J:case KeyEvent.KEYCODE_L:
                if(e.getRepeatCount()==0)shuttle(k==KeyEvent.KEYCODE_J?-1:1);
                return true;
            case KeyEvent.KEYCODE_SPACE:toggle();return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:seek(p.cursor-step);return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:seek(p.cursor+step);return true;
            case KeyEvent.KEYCODE_B:cut(0);return true;
            case KeyEvent.KEYCODE_M:toggleMarker();return true;
            case KeyEvent.KEYCODE_Z:if(e.isCtrlPressed()){if(e.isShiftPressed())history(redo,undo);else history(undo,redo);return true;}
        }
        return super.onKeyDown(k,e);
    }
    void input(String title,String old,Consumer<String> done){
        pause();EditText v=new EditText(this);v.setSingleLine();v.setText(old);v.selectAll();
        v.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});
        new AlertDialog.Builder(this).setTitle(title).setView(v).setPositiveButton("Save",(d,k)->done.accept(v.getText().toString().trim())).setNegativeButton("Cancel",null).show();
    }
    void diagnostics(){
        pause();String report=Diagnostics.report(this);
        new AlertDialog.Builder(this).setTitle("Local diagnostics").setMessage(report)
            .setPositiveButton("Close",null).setNeutralButton("Copy report",(d,i)->{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("PrismCut",report));
            }).setNegativeButton("Clear local logs",(d,i)->{deleteFile("crash.txt");deleteFile("failure.txt");}).show();
    }
    final ProjectHome dashboard=new ProjectHome(this);
    boolean welcome;
    @Override protected void onPostResume(){
        super.onPostResume();
        if(welcome){welcome=false;dashboard.show();}
    }
    void projects(){dashboard.show();}
    void open(String id,Project go){
        release();lane=type.index=type.tab=0;audioLane=Math.max(0,go.audio.size()-1);type.captions=false;type.faces.clear();key=id;p=go;bypass=false;page=0;timeline.vertical=0;undo.clear();redo.clear();resetArtwork();editing=null;selectedKey=-1;selectedPass=bank=0;
        Arrays.fill(panels,0);sections.clear();expanded=false;timeline.zoomBy(.001f);applyEdit();
    }
    void pick(int kind){
        pause();
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if(kind==44||kind==35||kind==38||kind==150)intent.setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"video/*","image/*"});
        else if(kind==26||kind==25||kind==24||kind==17||kind==19||kind==20)intent.setType("*/*");
        else if(kind==MUSIC||kind==16)intent.setType("audio/*");
        else if(kind==14)intent.setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        else intent.setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"video/*","image/*"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        startActivityForResult(intent,kind);
    }
    static String mediaType(String name,String mime,boolean song){
        if(mime!=null)mime=mime.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
        if(mime==null||mime.endsWith("/*")||mime.isEmpty()||mime.equals("application/octet-stream")){
            String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
            String inferred=switch(ext){
                case "jpg","jpeg","jpe"->"image/jpeg";
                case "png","webp","avif","heif","heic","bmp","gif"->"image/"+ext;
                case "mp4","m4v"->"video/mp4";
                case "wav"->"audio/wav";
                case "m4a"->"audio/mp4";
                case "mp3"->"audio/mpeg";
                default->android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            };
            if(inferred!=null)return inferred;
            if(mime==null||!mime.startsWith("image/"))return song?"audio/*":"video/*";
        }
        return mime;
    }
    Clip read(Uri uri,boolean song) throws Exception{
        ContentResolver cr=getContentResolver();
        Clip c=new Clip(); c.uri=uri.toString();c.name=song?"Soundtrack":"Shot";
        if("file".equals(uri.getScheme())){
            c.name=uri.getLastPathSegment();c.mime=null;
        }else{
        try{cr.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
        c.mime=cr.getType(uri);
        try(Cursor cur=cr.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cur!=null&&cur.moveToFirst()&&!cur.isNull(0))c.name=cur.getString(0);
        }
        }
        if(c.name==null)throw new IOException("Missing media name");
        c.mime=mediaType(c.name,c.mime,song);
        if(c.still()&&song)throw new IOException("Choose a sound file");
        if(c.still())c.length=4000;
        else{
            MediaMetadataRetriever r=new MediaMetadataRetriever();
            try{
                r.setDataSource(this,uri);
                if(!"yes".equals(r.extractMetadata(song?MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO:MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))throw new IOException("Missing media track");
                c.length=Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            }finally{r.release();}
        }
        if(c.length<=0)throw new IOException("Duration unavailable");
        c.out=c.length;return c;
    }
    void decodeStrip(Clip c,int revision){
        if(revision!=artworkRevision)return;
        if(c.still()||c.length<500)return;
        Bitmap[] result=new Bitmap[6];
        MediaMetadataRetriever m=new MediaMetadataRetriever();
        try{
            m.setDataSource(this,Uri.parse(c.uri));
            for(int i=0;i<result.length;i++)result[i]=m.getScaledFrameAtTime(c.length*1000*(2*i+1)/(2*result.length),
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,130,80);
            ui.post(()->{if(!isDestroyed()&&revision==artworkRevision){strips.put(c.uri,result);timeline.invalidate();}});
        }catch(Exception|OutOfMemoryError ignored){}finally{try{m.release();}catch(Exception ignored){}}
    }
    void thumbnail(Clip media){
        if(GifSearch.linked(media))return;
        if(!requested.add(media.uri))return;
        int revision=artworkRevision;
        artwork.execute(()->{
            if(revision!=artworkRevision)return;
            try{
                Uri uri=Uri.parse(media.uri); Bitmap bitmap;
                if(media.still()){
                    bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,src)->{
                        int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                        float f=180f/Math.max(w,h);decoder.setTargetSize(Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)));
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
                }else{
                    MediaMetadataRetriever m=new MediaMetadataRetriever();
                    try{m.setDataSource(this,uri);bitmap=m.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,180,112);}finally{m.release();}
                }
                if(bitmap!=null)ui.post(()->{
                    if(isDestroyed()||revision!=artworkRevision)return;
                    thumbs.put(media.uri,bitmap);timeline.invalidate();
                    updateThumbnail(bin,media.uri,bitmap);updateThumbnail(film,media.uri,bitmap);
                    if(p.bin.size()<=64)artwork.execute(()->decodeStrip(media,revision));
                });
            }catch(Exception|OutOfMemoryError ignored){}
        });
    }
    void source(Clip asset){
        pause();
        Clip copy=asset.copy();
        LinearLayout l=box(false,PANEL);
        ImageView still=new ImageView(this);still.setScaleType(ImageView.ScaleType.FIT_CENTER);
        still.setImageBitmap(thumbs.get(asset.uri));add(l,still,MATCH_PARENT,112,0);
        TextView time=label("",13,TEXT);add(l,time,MATCH_PARENT,36,0);
        Runnable update=()->time.setText("In   "+Timeline.time(copy.in)+"     Out   "+Timeline.time(copy.out));
        update.run();
        if(!copy.still()&&copy.length>100){
            for(int i=0;i<2;i++){
                boolean left=i==0;
                SeekBar b=new SeekBar(this);b.setMax(10000);b.setProgress(left?0:10000);
                b.setContentDescription(left?"Source in":"Source out");add(l,b,MATCH_PARENT,40,0);
                b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onStartTrackingTouch(SeekBar s){}
                    public void onProgressChanged(SeekBar s,int v,boolean user){
                        if(!user)return;long pos=v*copy.length/10000;
                        if(left)copy.in=Math.min(copy.out-80,pos);else copy.out=Math.max(copy.in+80,pos);
                        update.run();
                    }
                    public void onStopTrackingTouch(SeekBar s){
                        long at=left?copy.in:copy.out-1;
                        s.setProgress((int)((left?copy.in:copy.out)*10000/copy.length));
                        io.execute(()->{
                            MediaMetadataRetriever r=new MediaMetadataRetriever();
                            try{
                                r.setDataSource(Editor.this,Uri.parse(asset.uri));
                                Bitmap img=r.getScaledFrameAtTime(at*1000,MediaMetadataRetriever.OPTION_CLOSEST,480,270);
                                if(img!=null)ui.post(()->still.setImageBitmap(img));
                            }catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}
                        });
                    }
                });
            }
        }
        new AlertDialog.Builder(this).setTitle(asset.name).setView(l)
            .setPositiveButton("Append",(d,n)->{snapshot();p.append(copy);applyEdit();})
            .setNeutralButton("Insert",(d,n)->{snapshot();p.insert(copy,false);applyEdit();})
            .setNegativeButton("Replace",(d,n)->{snapshot();p.insert(copy,true);applyEdit();}).show();
    }
    final Deliver deliver=new Deliver(this);
    final Batch batch=new Batch();
    String reconnect;
    void pool(){
        bin.removeAllViews();header(bin,"MEDIA POOL   /   "+p.bin.size());

        full(bin,"Tracks  ·  "+(p.tracks.ripple?"Ripple":"Fixed")+"  ·  "+p.tracks.locks.size()+" locked",()->p.tracks.panel(this),p.tracks.ripple?ACTIVE:BUTTON);
        if(!batch.clipboard.isEmpty())full(bin,"Paste shots · "+batch.clipboard.size(),()->batch.destination(this),ACTIVE);
        if(!p.cuts.isEmpty())full(bin,"Select multiple shots",()->batch.choose(this),BUTTON);
        if(!p.bin.isEmpty())full(bin,"Relink source",()->{
            String[] names=new String[p.bin.size()];
            for(int i=0;i<names.length;i++)names[i]=p.bin.get(i).name+"   "+Timeline.time(p.bin.get(i).length);
            new AlertDialog.Builder(this).setTitle("Replace all uses in this project").setItems(names,(d,i)->{
                reconnect=p.bin.get(i).uri;pick(35);
            }).show();
        },BUTTON);
        if(p.bin.isEmpty())hint(bin,"Choose videos and photos from your tablet. Edits keep the originals intact.");
        else hint(bin,"Tap a shot to set source in and out.");
        for(Clip c:p.bin){
            thumbnail(c);LinearLayout r=row(bin);r.setPadding(dp(3),dp(5),dp(3),dp(5));
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);bindThumbnail(image,c.uri);
            add(r,image,58,46,0);LinearLayout meta=box(false,0);add(r,meta,0,WRAP_CONTENT,1);
            add(meta,label(c.name,12,TEXT),MATCH_PARENT,23,0);
            add(meta,label(c.still()?"Photo":Timeline.time(c.length).substring(3),11,MUTED),MATCH_PARENT,20,0);
            r.setOnClickListener(v->source(c));
        }
    }
    @Override public void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null){if(request==PHOTO)discardPng();return;}
        if(data.getData()==null&&data.getClipData()!=null&&data.getClipData().getItemCount()>0){
            Uri first=data.getClipData().getItemAt(0).getUri();
            if(first!=null)data.setData(first);
        }
        if(data.getData()==null&&request!=39&&request!=40&&request!=43&&request!=45){
            if(request==PHOTO)discardPng();toast("No file returned");return;
        }
        if(request>=151&&request<=153){new Portable(this).result(request,data.getData());return;}
        if(request>=100&&request<100+Creator.cuts.length||request==150||request>=200&&request<=200+Creator.names.length){new Creator(this).picked(request,data);return;}
        if(request==41){audioRecorder.save(data.getData());return;}
        if(request==39||request==40||request==43||request==45){
            String name=data.getStringExtra("take");
            if(name==null||!name.matches("take[0-9]+[.]mp4"))return;
            pro.run("Opening recording",(cancel,progress)->{
                Clip take=read(Uri.fromFile(new File(getFilesDir(),name)),false);
                return ()->acceptTarget(take,request==45?3:request==40?2:request==43?0:1);
            });return;
        }
        if(request==37){suite.document(request,data.getData());return;}
        if(request==36){deliver.next(data.getData());return;}
        if(request==38||request==44){
            Uri uri=data.getData();if(uri==null)return;
            pro.run(request==44?"Replace clip":"Import overlay",(cancel,progress)->{
                Clip source=read(uri,false);return ()->acceptTarget(source,request==44?3:2);
            });return;
        }
        if(request==35){
            String old=reconnect;reconnect=null;Uri uri=data.getData();
            if(uri==null||old==null){toast("Choose Relink source again");return;}
            pro.run("Relink media",(cancel,progress)->{
                Clip replacement=read(uri,false);
                return ()->{
                    try{
                        Project next=Project.load(p.save());Batch.relink(next,old,replacement);
                        snapshot();p=next;resetArtwork();editing=null;selectedKey=-1;applyEdit();
                    }catch(Exception ex){error("Cannot relink source",ex);}
                };
            });return;
        }
        if(request>=30&&request<=34){
            if(data.getData()!=null)try{render(data.getData(),Buses.isolate(p,request-30),null,request-30);}
            catch(Exception ex){error("Audio export unavailable",ex);}
            return;
        }
        if(request>=22&&request<=26){suite.document(request,data.getData());return;}
        if(request==21){if(data.getData()!=null)pro.write(data.getData());return;}
        if(request==19){type.font(data.getData());return;}
        if(request==20){type.subtitles(data.getData());return;}
        if(request==18){if(data.getData()!=null)writeSrt(data.getData());return;}
        if(request==17){importLut(data.getData());return;}
        if(request==SAVE||request==PHOTO){
            if(data.getData()!=null){if(request==PHOTO)saveFrame(data.getData());else render(data.getData());}return;
        }
        ArrayList<Uri> uris=new ArrayList<>();
        if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++){Uri item=data.getClipData().getItemAt(i).getUri();if(item!=null&&!uris.contains(item))uris.add(item);}
        else if(data.getData()!=null)uris.add(data.getData());
        if(uris.isEmpty())return;
        showBusy("Reading "+uris.size()+" file(s)…");
        io.execute(()->{
            ArrayList<Clip> loaded=new ArrayList<>();
            for(Uri uri:uris)try{loaded.add(read(uri,request==MUSIC||request==16));}catch(Exception e){android.util.Log.w("PrismCut","Import skipped",e);}
            ui.post(()->{
                if(isDestroyed())return;hideBusy();
                if(loaded.size()!=uris.size())toast((uris.size()-loaded.size())+" unsupported or inaccessible file(s)");
                if(loaded.isEmpty()){preview();return;}
                if(request==16){insertAudio(loaded.get(0),p.cursor);return;}
                snapshot();
                if(request==MUSIC){p.music=loaded.get(0);p.musicStart=0;page=2;}
                else if(request==42){
                    p.bin.addAll(loaded);
                    for(int i=loaded.size()-1;i>=0;i--)p.insert(loaded.get(i),false);
                    page=0;
                }else{
                    int first=p.cuts.size();
                    for(Clip c:loaded){p.bin.add(c);p.append(c);}
                    p.select(first);page=request==14?4:0;
                    if(request==14){panels[4]=0;poolOpen=studioTools=expanded=false;}
                }
                applyEdit();
            });
        });
    }
    int curveBase=CURVE,activeDrags;
    void beginSlider(){
        ui.removeCallbacks(redraw);
        activeDrags++;
        pause();snapshot();
    }
    void endSlider(){
        activeDrags=Math.max(0,activeDrags-1);
        commitSlider();
    }
    void slider(String name,int min,int max,int value,IntConsumer change){
        LinearLayout l=row(side);TextView text=label(name,12,TEXT);add(l,text,0,phone()?20:23,1);
        TextView num=label(""+value,12,ACCENT);add(l,num,WRAP_CONTENT,phone()?20:23,0);
        SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(value-min);bar.setContentDescription(name);
        android.content.res.ColorStateList tint=android.content.res.ColorStateList.valueOf(workspace.accent());
        bar.setProgressTintList(tint);bar.setThumbTintList(tint);
        add(side,bar,MATCH_PARENT,phone()?32:36,0);
        Clip owner=p.current();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            boolean drag;
            // A seek or undo can replace the inspector while a finger is still down.
            boolean current(){return bar.getParent()==side&&owner==p.current();}
            public void onStartTrackingTouch(SeekBar s){if(current()){beginSlider();drag=true;}}
            public void onProgressChanged(SeekBar s,int v,boolean user){
                if(!user||!current())return;
                if(!drag){pause();snapshot();}
                num.setText(""+(min+v));change.accept(min+v);
                if(!drag)commitSlider();
            }
            public void onStopTrackingTouch(SeekBar s){if(drag&&current())endSlider();drag=false;}
        });
    }
    // Never detach the control whose touch event is still being dispatched.
    boolean uiPending;
    final Runnable redraw=()->{
        uiPending=false;
        if(!active||busy||isDestroyed()||isFinishing()||p.current()==null)return;
        if(colorPage())navigation();
        preview();
    };
    void commitSlider(){
        if(page==7){persist();timeline.follow();type.glass.invalidate();return;}
        bypass=false;persist();timeline.follow();uiPending=true;
        ui.removeCallbacks(redraw);if(activeDrags==0){
            if(colorPage()&&prefs.getBoolean("manualGrade",false)){
                status.setText("Grade saved · tap here to preview");
                status.setVisibility(View.VISIBLE);
                status.setOnClickListener(v->{if(uiPending)redraw.run();});
            }else ui.postDelayed(redraw,220);
        }
    }
    void inspector(boolean reset){
        if(activeDrags>0){activeDrags=0;commitSlider();}
        int y=reset?0:sideScroll.getScrollY();side.removeAllViews();dock.removeAllViews();scope=null;filmstrip();
        Clip c=p.current();
        if(narrowHeight()){
            if(dock.getParent()==root)root.removeView(dock);
            if(colorPage())add(side,dock,MATCH_PARENT,204,0);
        }else if(dock.getParent()==null){
            root.addView(dock,root.indexOfChild(reel)+1);
        }
        if(page==3){delivery();}
        else if(page==4&&(c==null||!c.still()))ClipPanel.photoPicker(this);
        else if(c==null){
            header(side,"INSPECTOR");hint(side,"Import footage, drag along the timeline to seek, then split or trim at the playhead.");
            hint(side,"Use Color for individual shots and Audio to mix a soundtrack. Your project saves automatically.");
        }else{

            if(!phone())header(side,(p.selected+1)+" / "+p.cuts.size()+"    "+c.name);
            if(page==8)pro.panel(c);else if(page==7)type.panel();else if(page==5)layersPanel();else if(page==6)fxPanel(c);else if(page==0||page==4)cutPanel(c);else if(colorPage())colorPanel(c);else audioPanel(c);
        }
        sideScroll.post(()->sideScroll.scrollTo(0,y));
    }
    Layer editing;
    long selectedKey=-1;
    boolean multi;
    int lane;
    void openClipTools(){
        poolOpen=studioTools=false;showInspector=true;panels[0]=0;
        editing=null;selectedKey=-1;gotoPage(0);
    }
    void replaceClip(Clip next,boolean imported){
        if(p.current()==null||p.tracks.locks.contains(Tracks.MAIN)){toast("Select an unlocked clip");return;}
        change(()->{
            if(imported)p.bin.add(next);
            p.insert(next,true);editing=null;selectedKey=-1;
            poolOpen=studioTools=expanded=false;showInspector=true;panels[0]=page=0;
        });
    }
    void acceptTarget(Clip c,int dest){
        if(dest==3)replaceClip(c,true);else acceptMedia(c,dest==2,dest==0);
    }
    void sources(){new AddMedia(this,false);}
    void recordVideo(boolean overlay){recordTo(overlay?2:1);}
    void recordTo(int target){
        new RecordPanel(this,target,true);
    }
    void acceptMedia(Clip c,boolean overlay){acceptMedia(c,overlay,false);}
    void acceptMedia(Clip c,boolean overlay,boolean append){
        if(overlay&&p.current()!=null){placeOverlay(c,true);return;}
        snapshot();p.bin.add(c);if(append)p.append(c);else p.insert(c,false);page=0;showInspector=poolOpen=expanded=false;applyEdit();
    }
    void quickLayer(){new AddMedia(this,true);}
    void placeOverlay(Clip source,boolean imported){
        if(p.total()-p.cursor<80){toast("Move the playhead before the end");return;}
        Layer next=new Layer(source,p.cursor);
        outer:for(int n=0;;n++){
            if(p.tracks.locks.contains(Tracks.video(n)))continue;
            for(Layer other:p.layers)if(other.track==n&&other.end()>next.at&&other.at<next.end())continue outer;
            next.track=n;break;
        }
        String before=p.save();
        if(!p.place(next,p.cursor)){toast("Choose a longer range");return;}
        undo.push(before);if(undo.size()>50)undo.removeLast();redo.clear();if(imported)p.bin.add(source);
        panels[5]=0;p.hideLayers=false;lane=next.track;editing=next;selectedKey=-1;page=5;expanded=false;applyEdit();
    }
    void addLayer(){
        if(p.current()==null){toast("Add the main footage first");return;}
        pause();
        if(p.tracks.locks.contains(Tracks.video(lane))){toast("Track locked");return;}
        if(p.layerAt(p.cursor,lane)!=null){toast("Choose a gap or another track");return;}
        new AlertDialog.Builder(this).setTitle("Place on V"+(lane+2)+" at "+Timeline.time(p.cursor))
          .setItems(p.bin.stream().map(c->c.name).toArray(String[]::new),(d,i)->{
              Layer next=new Layer(p.bin.get(i),p.cursor);next.track=lane;
              String before=p.save();
              if(!p.place(next,p.cursor)){toast("Choose a longer empty range");return;}
              undo.push(before);redo.clear();p.hideLayers=false;editing=next;page=5;applyEdit();
          }).show();
    }
    int selectedPass,bank;
    void stack(Layer layer){
        header(side,"COMPOSITE   /   NODE GRAPH");
        slider("Rotation (°)",-180,180,layer.rotation,v->layer.rotation=v);
        full(side,layer.custom?"Routing   ·   Custom graph":"Routing   ·   Serial / A+B",()->change(()->{layer.custom=!layer.custom;selectedPass=0;}),layer.custom?ACTIVE:BUTTON);
        if(layer.custom){routing(layer);return;}
        full(side,"Merge    ·    "+Fork.modes[layer.mode],()->new AlertDialog.Builder(this).setTitle("Source → A + B → Merge → Output")
            .setItems(Fork.modes,(d,i)->change(()->{layer.mode=i;bank=0;selectedPass=0;})).show(),layer.mode==0?BUTTON:ACTIVE);
        if(layer.mode!=0){
            slider("B mix (%)",0,100,layer.mix,v->layer.mix=v);
            LinearLayout lanes=row(side);
            String[] labels={"A  ·  "+layer.passes.size(),"B  ·  "+layer.branch.size(),"Output  ·  "+layer.post.size()};
            for(int i=0;i<3;i++){
                int n=i;button(lanes,labels[i],()->{bank=n;selectedPass=0;inspector(false);},bank==i?ACTIVE:BUTTON,1);
            }
            hint(side,"A and B start from the same cutout. Output runs after the merge.");
        }
        ArrayList<int[]> list=layer.mode==0||bank==0?layer.passes:bank==1?layer.branch:layer.post;
        full(side,"＋   Add node",()->new AlertDialog.Builder(this).setTitle("Add to selected path")
            .setItems(NodePass.types,(d,i)->change(()->{list.add(NodePass.create(i));selectedPass=list.size()-1;})).show(),BUTTON);
        if(list.isEmpty())return;
        selectedPass=Math.max(0,Math.min(selectedPass,list.size()-1));
        for(int i=0;i<list.size();i++){
            int index=i;int[] node=list.get(i);
            full(side,(i+1)+"    "+NodePass.types[node[0]]+(node[1]==0?"":"    ·   Off"),()->{selectedPass=index;inspector(false);},selectedPass==index?ACTIVE:BUTTON);
        }
        int[] v=list.get(selectedPass);
        LinearLayout row=row(side);
        if(selectedPass>0)button(row,"↑",()->change(()->{Collections.swap(list,selectedPass,selectedPass-1);selectedPass--;}),BUTTON,1);
        if(selectedPass+1<list.size())button(row,"↓",()->change(()->{Collections.swap(list,selectedPass,selectedPass+1);selectedPass++;}),BUTTON,1);
        button(row,v[1]==0?"Bypass":"Enable",()->change(()->v[1]=1-v[1]),BUTTON,2);
        button(row,"Delete",()->change(()->list.remove(v)),BUTTON,2);
        editPass(v);
    }
    String nodeName(Layer l,int id){return id==0?"Source":id+" · "+Routing.types[l.route.get(id-1)[0]];}
    void connect(Layer l,int limit,String label,IntConsumer set){
        String[] options=new String[limit+1];
        for(int i=0;i<=limit;i++)options[i]=nodeName(l,i);
        new AlertDialog.Builder(this).setTitle(label).setItems(options,(d,i)->change(()->set.accept(i))).show();
    }
    void routing(Layer l){
        hint(side,"Tap a node to edit. Connect inputs to any earlier node. Multiple nodes can share a source.");
        full(side,"Output   ←   "+nodeName(l,l.output),()->connect(l,l.route.size(),"Output",i->l.output=i),ACTIVE);
        full(side,"＋   Add connected node",()->new AlertDialog.Builder(this).setTitle("Append after output")
            .setItems(Routing.types,(d,i)->change(()->{l.route.add(Routing.add(i,l.output));l.output=l.route.size();selectedPass=l.output-1;})).show(),BUTTON);
        if(l.route.isEmpty())return;
        selectedPass=Math.max(0,Math.min(selectedPass,l.route.size()-1));
        for(int i=0;i<l.route.size();i++){
            int index=i;int[] n=l.route.get(i);
            String link=" ← "+n[9]+(n[0]==6?" + "+(l.plates.containsKey(n)?Plate.label(l.plates.get(n)):n[10]):"");
            full(side,nodeName(l,i+1)+link+(n[1]==0?"":" · Off"),()->{selectedPass=index;inspector(false);},selectedPass==index?ACTIVE:BUTTON);
        }
        int[] v=l.route.get(selectedPass);
        full(side,"Input A   ←   "+nodeName(l,v[9]),()->connect(l,selectedPass,"Input A",i->v[9]=i),BUTTON);
        if(v[0]==6){
            full(side,"Input B   ←   "+(l.plates.containsKey(v)?Plate.label(l.plates.get(v)):nodeName(l,v[10])),()->connect(l,selectedPass,"Input B",i->{l.plates.remove(v);v[10]=i;}),BUTTON);
            full(side,"Use video as B",()->{
                ArrayList<Clip> videos=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
                for(Clip c:p.bin)if(!c.still()){videos.add(c);names.add(c.name);}
                if(videos.isEmpty()){toast("Import video first");return;}
                type.pick("Video B · silent, fitted to frame",names.toArray(new String[0]),i->{
                    Clip c=videos.get(i);
                    input("Video B start in milliseconds",Long.toString(c.in),value->{
                        try{
                            long start=Long.parseLong(value);
                            if(start<0||start>=c.length)throw new NumberFormatException();
                            change(()->l.plates.put(v,Plate.encode(c.uri,start,c.length)));
                        }catch(NumberFormatException ex){toast("Choose a start inside this video");}
                    });
                });
            },BUTTON);
            if(Plate.video(l.plates.get(v)))hint(side,"Experimental. Last frame holds. Extra video decoding can slow preview. Use an overlay track for smoother playback.");
            full(side,"Use pool image as B",()->{
                ArrayList<Clip> images=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
                for(Clip c:p.bin)if(c.still()){images.add(c);names.add(c.name);}
                if(images.isEmpty()){toast("Import a still image first");return;}
                type.pick("Fit image to frame",names.toArray(new String[0]),i->change(()->l.plates.put(v,images.get(i).uri)));
            },BUTTON);
            full(side,"Blend   ·   "+Fork.modes[v[11]],()->new AlertDialog.Builder(this).setTitle("Blend")
                .setItems(Arrays.copyOfRange(Fork.modes,1,Fork.modes.length),(d,i)->change(()->v[11]=i+1)).show(),BUTTON);
            slider("B mix (%)",0,100,v[2],i->v[2]=i);
        }
        LinearLayout row=row(side);
        button(row,v[1]==0?"Bypass":"Enable",()->change(()->v[1]=1-v[1]),BUTTON,1);
        button(row,"Delete",()->change(()->Routing.remove(l,selectedPass)),BUTTON,1);
        editPass(v);
        Anim.panel(this,l,v);
    }
    void editPass(int[] v){
        if(v[0]==7){
            slider("Angle (°)",-180,180,v[2],x->v[2]=x);
            slider("Translate X",-200,200,v[3],x->v[3]=x);slider("Translate Y",-200,200,v[4],x->v[4]=x);
            slider("Scale X (%)",1,400,v[5],x->v[5]=x);slider("Scale Y (%)",1,400,v[6],x->v[6]=x);
        }
        if(v[0]<2){
            slider("X",-100,100,v[3],x->v[3]=x);slider("Y",-100,100,v[4],x->v[4]=x);
            slider("Width",1,200,v[5],x->v[5]=x);slider("Height",1,200,v[6],x->v[6]=x);
        }
        if(v[0]==2)slider("Luma threshold",0,100,v[2],x->v[2]=x);
        if(v[0]<=2){
            slider("Feather",0,100,v[7],x->v[7]=x);
            full(side,"Invert matte",()->change(()->v[8]=1-v[8]),v[8]==1?ACTIVE:BUTTON);
        }
        if(v[0]==3)slider("Exposure (EV × 100)",-300,300,v[2],x->v[2]=x);
        if(v[0]==4)slider("Saturation (%)",0,200,v[2],x->v[2]=x);
        if(v[0]==5)slider("Blur",1,100,v[2],x->v[2]=x);
    }
    void chooseOverlay(){
        ArrayList<Layer> items=new ArrayList<>(p.layers);
        items.sort(Comparator.comparingInt((Layer l)->l.track).reversed().thenComparingLong(l->l.at));
        type.pick("Overlays · front to back",items.stream().map(a->Tracks.video(a.track)+"   "+Timeline.time(a.at)+"   "+a.clip.name).toArray(String[]::new),k->{
            editing=items.get(k);lane=editing.track;selectedKey=-1;seek(editing.at);gotoPage(5);
        });
    }
    void layersPanel(){
        lane=Math.min(lane,p.highest()+1);
        if(p.layers.isEmpty()){
            full(side,"Add overlay",this::quickLayer,ACTIVE);
            hint(side,"Place a photo or video over your main clip, then tap it to adjust its mask and position.");
            return;
        }
        if(!p.layers.contains(editing)||editing.track!=lane){
            editing=null;for(Layer l:p.layers)if(l.track==lane){editing=l;break;}
        }
        if(editing==null){full(side,"Place from pool on V"+(lane+2),this::addLayer,ACTIVE);full(side,"Choose overlay",this::chooseOverlay,BUTTON);return;}
        int group=tabs("Layer","Position","Mask","Look");
        Layer l=editing;
        full(side,"V"+(lane+2)+"   ·   "+l.clip.name+"   ▾",this::chooseOverlay,ACTIVE);
        if(group==0){
        LinearLayout order=row(side);
        new Icon(this,order,Mark.LAYERS,"Layer order",()->type.pick("Layer order",
            new String[]{"Bring forward","Send backward","Bring to front","Send to back"},
            i->Looks.order(this,l,new int[]{1,-1,2,-2}[i])),PANEL,true);
        slider(l.motion?"Start opacity (%)":"Opacity (%)",0,100,l.opacity,v->l.opacity=v);
        new Icon(this,order,Mark.FULL,"Full frame",()->change(()->{l.size=100;l.x=l.y=0;l.clip.fill=true;l.motion=false;}),PANEL,true);
        new Icon(this,order,Mark.PANEL,"Inset",()->change(()->{l.size=38;l.x=54;l.y=-54;l.clip.fill=false;l.motion=false;}),PANEL,true);
        if(section("Timing & track options")){
        full(side,"Track   V"+(lane+2)+"    ▾",()->{
            String[] tracks=new String[p.highest()+2];
            for(int i=0;i<tracks.length;i++)tracks[i]="V"+(i+2)+(i==tracks.length-1?"    ＋ New":"");
            new AlertDialog.Builder(this).setTitle("Higher tracks appear on top").setItems(tracks,(d,i)->{
                lane=i;editing=null;selectedKey=-1;refresh();
            }).show();
        },BUTTON);
        full(side,"Place from pool on this track",this::addLayer,ACTIVE);
        full(side,p.hideLayers?"Enable overlays":"Disable overlays",()->change(()->p.hideLayers=!p.hideLayers),BUTTON);
        full(side,"Move to playhead",()->change(()->{if(!p.place(l,p.cursor))toast("Track is occupied or too short");}),BUTTON);
        full(side,"Trim end here",()->change(()->{
            if(p.cursor>l.at+80&&p.cursor<=l.end())l.clip.out=l.clip.in+p.cursor-l.at;
            else toast("Seek inside this layer");
        }),BUTTON);
        }
        full(side,"Remove layer",()->change(()->p.layers.remove(l)),BUTTON);
        return;
        }
        if(group==2){
        Looks.mask(this,l.clip.lens,true);
        if(section("Background & chroma key")){
        full(side,"Cutout  ·  "+Cutout.names[l.keyMode],()->new AlertDialog.Builder(this).setTitle("Keep subject or key out color").setItems(Cutout.names,(d,i)->change(()->l.keyMode=i)).show(),l.keyMode==0?BUTTON:ACTIVE);
        if(l.keyMode!=0)slider("Threshold",0,100,l.edge,v->l.edge=v);
        if(l.keyMode>=3)hint(side,"Local AI runs on every frame. Playback may be slow. All subjects in this category are kept.");
        }
        if(section("Custom mask & nodes")){suite.mask(l);stack(l);}
        return;
        }
        if(group==3){
            slider("Retouch skin",0,100,l.clip.skin,v->l.clip.skin=v);
            if(section("Relight"))Looks.lighting(this,l.clip.lens);
            if(section("Motion blur"))Looks.blur(this,l.clip.lens);
        return;
        }
        slider("Size (%)",5,160,l.size,v->l.size=v);
        slider("X",-100,100,l.x,v->l.x=v);slider("Y",-100,100,l.y,v->l.y=v);
        slider("Opacity",0,100,l.opacity,v->l.opacity=v);
        slider("Dissolve edges (ms)",0,2500,l.fade,v->l.fade=v);
        full(side,l.motion?"Disable motion":"Animate to end",()->{
            snapshot();l.motion=!l.motion;persist();inspector(false);preview();
        },l.motion?ACTIVE:BUTTON);
        if(l.motion){
            header(side,"MOTION    /    INTERPOLATION");
            LinearLayout modes=row(side);
            String[] options={"Ease","Linear","Hold"};
            for(int i=0;i<3;i++){
                int mode=i;
                button(modes,options[i],()->change(()->l.interpolation=mode),mode==l.interpolation?ACTIVE:BUTTON,1);
            }
            full(side,"＋  Keyframe at playhead",()->{
                long offset=p.cursor-l.at;
                if(offset<=0||offset>=l.clip.duration()){toast("Seek inside this overlay");return;}
                change(()->{l.addKey(offset);selectedKey=offset;});
            },ACTIVE);
            for(long t:l.keys.keySet())if(t<l.clip.duration())
                full(side,"◆  "+Timeline.time(l.at+t),()->{selectedKey=t;seek(l.at+t);inspector(false);},selectedKey==t?ACTIVE:BUTTON);
            int[] key=l.keys.get(selectedKey);
            if(key!=null&&selectedKey<l.clip.duration()){
                header(side,"◆    "+Timeline.time(l.at+selectedKey));
                slider("Size (%)",5,160,key[2],v->key[2]=v);
                slider("X",-100,100,key[0],v->key[0]=v);
                slider("Y",-100,100,key[1],v->key[1]=v);
                slider("Opacity",0,100,key[3],v->key[3]=v);
                full(side,"Delete selected key",()->change(()->l.keys.remove(selectedKey)),BUTTON);
            }
            header(side,"TRANSFORM    /    END");
            slider("Size (%)",5,160,l.endSize,v->l.endSize=v);
            slider("X",-100,100,l.endX,v->l.endX=v);slider("Y",-100,100,l.endY,v->l.endY=v);
            slider("Opacity",0,100,l.endOpacity,v->l.endOpacity=v);
        }
    }
    void fxPanel(Clip c){
        int tab=tabs("Retouch","Mask","Light","Motion");
        if(tab==1){Looks.mask(this,c.lens,false);return;}
        if(tab==2){Looks.lighting(this,c.lens);return;}
        if(tab==3){Looks.motion(this,c);return;}
        SubjectMask.panel(this,c);
        slider("Opacity over black (%)",0,100,c.lens.opacity,v->c.lens.opacity=v);
        slider("Skin-tone smoothing",0,100,c.skin,v->c.skin=v);
        slider("Noise reduction",0,100,c.noise,v->c.noise=v);

        full(side,"Library  ·  "+(c.style==0?"Effects":Clip.styles[c.style]),()->library("Effects"),ACTIVE);
        if(c.style!=0)slider("Look strength",0,100,c.intensity,v->c.intensity=v);
        if(!section("More effects")){texture(c);return;}
        full(side,"Reset effects",()->change(()->{c.lens.resetLight();c.lens.preset(0);c.lens.blur=0;c.lens.opacity=100;c.style=c.subject=0;c.mask.reset();c.intensity=100;c.skin=c.motionMode=c.noise=c.blur=c.fringe=c.pixel=c.glow=c.grain=c.sharpen=0;}),BUTTON);
        if(!c.still()){
            String[] modes={"Off","Stabilize","Track center"};
            full(side,"Motion  ·  "+modes[c.motionMode],()->new AlertDialog.Builder(this).setTitle("Translation correction").setItems(modes,(d,i)->change(()->c.motionMode=i)).show(),BUTTON);
            if(c.motionMode!=0)hint(side,"Crops the frame. Play from the shot start to initialize tracking. Seeking resets motion.");
        }
        texture(c);
    }
    void texture(Clip c){
        if(!section("Blur, detail & texture"))return;
        slider("Gaussian blur",0,40,c.blur,v->c.blur=v);
        slider("Sharpen",0,100,c.sharpen,v->c.sharpen=v);
        slider("Highlight glow",0,100,c.glow,v->c.glow=v);
        slider("Film grain",0,100,c.grain,v->c.grain=v);
        slider("RGB separation",0,100,c.fringe,v->c.fringe=v);
        slider("Mosaic (px)",0,90,c.pixel,v->c.pixel=v);
    }
    void scan(Clip c,float threshold,int highlights){
        pause();release();

        java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean();
        busy=true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        progress=new AlertDialog.Builder(this).setTitle("Scene detection").setMessage("Looking for scene changes…")
            .setNegativeButton("Cancel",(d,w)->cancel.set(true)).show();
        progress.setCanceledOnTouchOutside(false);
        progress.setOnCancelListener(d->cancel.set(true));
        long step=Math.max(150,(c.out-c.in+1799)/1800);
        io.execute(()->{
            SceneScan scan=new SceneScan(threshold);Highlights scoring=new Highlights();
            try{
                MediaMetadataRetriever m=new MediaMetadataRetriever();
                try{
                m.setDataSource(this,Uri.parse(c.uri));
                int count=0;
                for(long t=c.in;t<c.out&&!cancel.get()&&!isDestroyed();t+=step){
                    Bitmap frame=m.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,64,36);
                    if(frame==null)throw new IOException("Unable to decode sample");
                    Bitmap small=Bitmap.createScaledBitmap(frame,48,27,true);
                    int[] rgb=new int[48*27];small.getPixels(rgb,0,48,0,0,48,27);
                    if(small!=frame)small.recycle();frame.recycle();
                    scan.sample(t,rgb);if(highlights>0)scoring.sample(t,rgb);
                    if(++count%5==0){
                        long percent=(t-c.in)*100/(c.out-c.in);
                        ui.post(()->{if(busy&&progress!=null&&!cancel.get())progress.setMessage("Finding scene changes   "+percent+"%");});
                    }
                }
                }finally{m.release();}
                ui.post(()->{
                    if(isDestroyed())return;
                    hideBusy();preview();
                    if(cancel.get()||p.current()!=c)return;
                    if(highlights==0)reviewScenes(scan.points,step);
                    else{
                        Project reel=scoring.reel(p,scan.points,highlights);
                        if(reel.cuts.isEmpty()){toast("No continuous two-second scenes found");return;}
                        new AlertDialog.Builder(this).setTitle("Highlights  ·  "+Timeline.time(reel.total()))
                            .setMessage("Save "+reel.cuts.size()+" excerpts from this shot as a new project? Each plays for two seconds at normal speed. Music, titles and overlays stay in the original.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Create",(d,i)->{persist();open("film"+System.currentTimeMillis(),reel);}).show();
                    }
                });
            }catch(Exception e){
                ui.post(()->{if(!isDestroyed()){hideBusy();preview();if(!cancel.get())error("Scene analysis failed",e);}});
            }
        });
    }
    void reviewScenes(List<Long> times,long step){
        if(times.isEmpty()){toast("No clear scene changes detected");return;}
        boolean[] selected=new boolean[times.size()];Arrays.fill(selected,true);
        String[] names=new String[times.size()];
        for(int i=0;i<times.size();i++)names[i]="Source   "+Timeline.time(times.get(i));
        Consumer<Boolean> apply=split->{
            ArrayList<Long> chosen=new ArrayList<>();
            for(int i=0;i<times.size();i++)if(selected[i])chosen.add(times.get(i));
            if(!chosen.isEmpty())change(()->SceneScan.apply(p,chosen,split));
        };
        new AlertDialog.Builder(this).setTitle("Candidate cuts  ·  "+step+" ms samples")
            .setMultiChoiceItems(names,selected,(d,i,on)->selected[i]=on)
            .setPositiveButton("Split selected",(d,w)->apply.accept(true))
            .setNeutralButton("Add markers",(d,w)->apply.accept(false))
            .setNegativeButton("Cancel",null).show();
    }
    void transcribe(Clip clip,boolean french,boolean all){
        type.pick("Offline recognition",new String[]{
                SpeechPacks.ready(this,4)?"Whisper Small · enhanced":"Whisper Small · download 376 MB",
                "Quick · bundled Vosk"},mode->{
            if(mode==0)SpeechPacks.ensure(this,4,()->transcribe(clip,french,all,true));
            else transcribe(clip,french,all,false);
        });
    }
    void transcribe(Clip clip,boolean french,boolean all,boolean hq){
        List<Clip> targets=new ArrayList<>(),sources=new ArrayList<>();
        for(Clip c:p.cuts)if(!c.still()&&(all||c==clip)){targets.add(c);sources.add(c.copy());}
        if(targets.isEmpty()){toast("Add a video with speech");return;}
        pro.run((hq?"Whisper · ":"Quick captions · ")+(french?"French":"English"),(stop,status)->{
            List<List<Cue>> decoded=new ArrayList<>();
            try(org.vosk.Model model=new org.vosk.Model(Speech.install(this,french).getAbsolutePath());
                AccurateSpeech whisper=hq?new AccurateSpeech(this,french):null){
                for(Clip source:sources){
                    if(stop.get())return null;
                    try{
                        List<Cue> quick=Speech.recognize(this,source,model,stop);
                        decoded.add(hq?whisper.run(this,source,quick,stop):quick);
                    }
                    catch(Speech.NoAudio silent){decoded.add(Collections.emptyList());}
                    status.accept(100*decoded.size()/sources.size());
                }
            }
            return ()->{
                if(p.current()!=clip||!p.cuts.containsAll(targets))return;
                int count=decoded.stream().mapToInt(List::size).sum();
                if(count==0){toast("No speech detected");return;}
                change(()->{
                    for(int i=0;i<targets.size();i++)if(!decoded.get(i).isEmpty()){
                        Clip c=targets.get(i);c.cues.clear();c.cues.addAll(decoded.get(i));
                    }
                    p.burn=true;
                });
                toast(count+" captions generated");
            };
        });
    }
    void autoCaptions(Clip c){
            if(p.tracks.locks.contains(Tracks.TEXT)){toast("Unlock Titles before captioning");return;}
            ArrayList<String> labels=new ArrayList<>();
            if(!c.still())labels.add("This shot");
            labels.add("Full video timeline");
            if(p.music!=null||!p.audio.isEmpty())labels.add("Voiceover or audio track");
            type.pick("Transcribe",labels.toArray(new String[0]),scope->{
                String choice=labels.get(scope);
                if(choice.startsWith("Voiceover")){Transcript.chooseAudio(this);return;}
                type.pick("Replace captions where speech is found?",new String[]{"English (US)","Français"},
                    lang->transcribe(c,lang==1,choice.startsWith("Full")));
            });
    }
    void subtitlePanel(Clip c){
        full(side,"Auto captions  ·  Offline",()->autoCaptions(c),ACTIVE);
        if(p.cuts.stream().anyMatch(shot->!shot.cues.isEmpty())){
            LinearLayout words=row(side);
            button(words,"Find words",()->Transcript.search(this),BUTTON,1);
            if(!WordEdit.visible(c).isEmpty())button(words,"Edit speech",()->WordEdit.show(this,c),BUTTON,1);
        }
        if(!section("Transcript & subtitles"))return;
        full(side,p.burn?"Burn captions  ·  On":"Burn captions  ·  Off",()->change(()->p.burn=!p.burn),BUTTON);
        LinearLayout files=row(side);
        button(files,"Import SRT",()->pick(20),BUTTON,1);
        button(files,"Export SRT",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,p.name+".srt"),18),BUTTON,1);
        if(c.cues.isEmpty())return;
        if(!WordEdit.visible(c).isEmpty()){
            full(side,p.wordMode?"Display · one word":"Group timed words",()->type.pick("All timed captions",
                new String[]{"One word","Short · 3 words","Medium · 6 words","Full lines"},i->change(()->{
                    p.wordMode=i==0;if(p.wordMode)p.caption.highlight=0;
                    if(i!=0)for(Clip shot:p.cuts){
                        List<Cue> lines=Cue.regroup(shot.cues,new int[]{1,3,6,40}[i]);
                        shot.cues.clear();shot.cues.addAll(lines);
                    }
                })),BUTTON);
        }
        full(side,"Edit captions   ·   "+c.cues.size(),()->{
            String[] lines=new String[c.cues.size()];
            for(int i=0;i<lines.length;i++){Cue q=c.cues.get(i);lines[i]=Timeline.time(q.from)+"   "+q.text;}
            new AlertDialog.Builder(this).setTitle("Source time  ·  clear text to delete").setItems(lines,(d,i)->{
                Cue q=c.cues.get(i);
                input("Caption",q.text,s->change(()->{if(s.isEmpty())c.cues.remove(q);else if(!q.text.equals(s)){q.words.clear();q.text=s;}}));
            }).show();
        },BUTTON);
        full(side,"Clear shot captions",()->change(c.cues::clear),BUTTON);
    }
    void writeSrt(Uri uri){
        try(OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){
            stream.write(Cue.srt(p).getBytes(java.nio.charset.StandardCharsets.UTF_8));toast("Subtitles saved");
        }catch(Exception e){error("Could not save subtitles",e);}
    }
    void cutPanel(Clip c){
        int group=panels[page];
        if(group==3)full(side,"‹   Back to tools",()->{panels[page]=2;inspector(true);},ACTIVE);
        else group=tabs(c.still()?"Photo":"Clip","Motion","Tools");
        if(group==3){
        LinearLayout proRow=row(side);
        button(proRow,"Trim",()->pro.open(0),ACTIVE,1);button(proRow,"Keyframes",()->pro.open(1),ACTIVE,1);button(proRow,"Studio",()->pro.open(2),ACTIVE,1);

        if(!section("Tracks, angles & nesting"))return;
        full(side,"Track locks and ripple",()->p.tracks.panel(this),BUTTON);
        LinearLayout multicam=row(side);
        button(multicam,"Angles",suite::camera,ACTIVE,1);button(multicam,"Nest",suite::nest,BUTTON,1);
        if(!c.child.isEmpty()){
            full(side,"Expand nested cuts in a copy",()->Sequence.offer(this,c),BUTTON);
            full(side,"Refresh nested timeline",()->suite.bake(c.child,c),ACTIVE);
            full(side,"Open child project",()->{try{persist();open(c.child,Project.load(prefs.getString(c.child,"")));}catch(Exception ex){error("Child unavailable",ex);}},BUTTON);
        }
        full(side,"Captions",()->{type.captions=true;gotoPage(7);},BUTTON);
        return;
        }
        if(group==2){
        ClipPanel.tools(this,c);
        if(!section("Advanced edits"))return;
        full(side,"Trim, keyframes and studio tools",()->{panels[page]=3;inspector(true);},BUTTON);
        if(!c.still())full(side,"Auto highlights",()->type.pick("Pick active, well-lit sections",new String[]{"Up to 10 seconds","Up to 20 seconds","Up to 30 seconds"},i->scan(c,.39f,5*(i+1))),BUTTON);
        if(!c.still())full(side,"Detect scene cuts",()->new AlertDialog.Builder(this)
            .setTitle("Scene detection sensitivity")
            .setItems(new String[]{"High","Balanced","Strong cuts only"},(d,i)->scan(c,new float[]{.26f,.39f,.53f}[i],0))
            .show(),ACTIVE);
        if(!c.title.isEmpty())full(side,"Legacy title  ·  "+c.title,()->input("Title for this shot",c.title,s->change(()->c.title=s)),BUTTON);
        if(!c.title.isEmpty()){
            slider("Title height (%)",5,15,c.textSize,v->c.textSize=v);
            slider("Vertical position",5,95,c.textY,v->c.textY=v);
        }
        }else if(group==0){
        if(p.tracks.locks.contains(Tracks.MAIN)){
            full(side,"Main track locked  ·  Track controls",()->p.tracks.panel(this),ACTIVE);
            return;
        }
        ClipPanel.frame(this,c);
        return;
        }else{
        if(!c.keys.points.isEmpty()){
            full(side,"Edit motion keyframes",()->pro.open(1),ACTIVE);
            full(side,"Rotation and flips",()->{panels[page]=0;inspector(true);},BUTTON);
            full(side,c.still()?"Motion blur & animations":"Stabilize, track & reframe",()->Looks.open(this,3),BUTTON);
            return;
        }
        full(side,c.motion?"Pan and zoom  ·  On":"Add pan and zoom",()->change(()->{
            c.motion=!c.motion;if(c.motion){c.endZoom=Math.min(300,c.zoom+20);c.endPanX=c.panX;c.endPanY=c.panY;}
        }),c.motion?ACTIVE:BUTTON);
        full(side,c.still()?"Motion blur & animations":"Stabilize, track & reframe",()->Looks.open(this,3),ACTIVE);
        if(c.motion)hint(side,"Moves the composite, including overlays. Text layers stay fixed.");
        slider("Zoom (%)",100,300,c.zoom,v->c.zoom=v);
        slider("Horizontal position",-100,100,c.panX,v->c.panX=v);slider("Vertical position",-100,100,c.panY,v->c.panY=v);
        if(c.motion){
            slider("End zoom (%)",100,300,c.endZoom,v->c.endZoom=v);
            slider("End position X",-100,100,c.endPanX,v->c.endPanX=v);slider("End position Y",-100,100,c.endPanY,v->c.endPanY=v);
        }
        full(side,"Reset framing",()->change(()->{c.panX=c.panY=c.turn=0;c.fill=c.flipX=c.flipY=c.motion=false;c.zoom=100;}),BUTTON);
        }
        if(group==1)return;
        if(!c.still())full(side,c.flow?"Smooth motion  ·  On":"Smooth motion  ·  Off",()->change(()->c.flow=!c.flow),c.flow?ACTIVE:BUTTON);
        full(side,c.ai?"Upscale 2× on export  ·  On":"Upscale 2× on export  ·  Off",()->change(()->c.ai=!c.ai),c.ai?ACTIVE:BUTTON);
        if(c.ai)hint(side,"Every frame of this shot. Select a larger SDR output in Export. Maximum source edge 2048 px.");
        full(side,c.repair?"Remove object  ·  On":"Remove object  ·  Off",()->change(()->c.repair=!c.repair),c.repair?ACTIVE:BUTTON);
        if(c.repair){
            full(side,c.gan?"Export   ·   MI-GAN":"Export   ·   Fast fill",()->change(()->c.gan=!c.gan),c.gan?ACTIVE:BUTTON);
            if(c.gan)hint(side,"Preview shows fast fill. Export generates a new 512 px patch per frame. Test a short shot first.");
            hint(side,"Cover a small object with margin. The box travels between positions in source coordinates. Keep edges inside the image.");
            slider("Width (%)",2,60,c.rw,v->c.rw=v);slider("Height (%)",2,60,c.rh,v->c.rh=v);
            slider("Start X",-96,96,c.rx,v->c.rx=v);slider("Start Y",-96,96,c.ry,v->c.ry=v);
            full(side,"Hold this position",()->change(()->{c.ex=c.rx;c.ey=c.ry;}),BUTTON);
            slider("End X",-96,96,c.ex,v->c.ex=v);slider("End Y",-96,96,c.ey,v->c.ey=v);
        }
        if(c.ai||(c.repair&&c.gan))slider("Temporal stability (%)",0,100,c.stability,v->c.stability=v);
        if(c.endRate!=0||!c.still()&&c.out-c.in>=160){
            full(side,c.endRate==0?"＋   Speed ramp":"Remove ramp",()->change(()->{
                c.endRate=c.endRate==0?(c.speed==100?200:100):0;c.rampIn=c.in;c.rampOut=c.out;p.select(p.selected);
            }),c.endRate==0?BUTTON:ACTIVE);
            if(c.endRate!=0)slider("End speed (%)",25,400,c.endRate,v->{c.endRate=v;p.select(p.selected);});
        }
        header(side,"SOURCE RANGE");
        hint(side,Timeline.time(c.in)+" – "+Timeline.time(c.out));
        full(side,"Restore full length",()->change(()->{c.in=0;c.out=c.length;p.select(p.selected);}),BUTTON);
    }
    void importLut(Uri uri){
        Clip clip=p.current();if(clip==null||uri==null)return;
        showBusy("Reading 3D LUT…");
        io.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(bytes.size()+n>6000000)throw new IOException("LUT exceeds 6 MB");
                    bytes.write(buf,0,n);
                }
                int[] rgb=Cube.parse(new StringReader(bytes.toString("UTF-8")));
                File file=File.createTempFile("grade",".rgb",getFilesDir());Cube.store(rgb,file);
                ui.post(()->{if(isDestroyed())return;hideBusy();change(()->{clip.lut=file.getAbsolutePath();clip.amount=100;});});
            }catch(Exception e){ui.post(()->{if(!isDestroyed()){hideBusy();error("Unable to load LUT",e);preview();}});}
        });
    }
    void colorPanel(Clip c){
        int group=tabs("Grade","Looks","Nodes");
        if(group==0)full(side,"Auto enhance or match colors",()->AutoLook.offer(this),ACTIVE);
        if(group==1){
        full(side,c.lut.isEmpty()?"＋   Import 3D LUT (.cube)":"Replace 3D LUT",()->pick(17),BUTTON);
        if(!c.lut.isEmpty()){
            slider("LUT mix (%)",0,100,c.amount,v->c.amount=v);
            full(side,"Remove LUT",()->change(()->c.lut=""),BUTTON);
        }
        }
        if(group==2){
        add(side,new Nodes(this,c),MATCH_PARENT,88,0);
        LinearLayout manage=row(side);
        button(manage,(c.disabled&(1<<c.activeNode))!=0?"Enable":"Bypass",()->change(()->c.disabled^=1<<c.activeNode),BUTTON,1);
        button(manage,"Reset",()->change(()->Arrays.fill(c.grade,0)),BUTTON,1);
        if(c.nodes.size()>1)button(manage,"Delete",()->change(c::removeNode),BUTTON,1);
        LinearLayout copy=row(side);
        button(copy,"Copy",()->{copied=c.grade.clone();toast("Node copied");},BUTTON,1);
        button(copy,"Paste",()->{if(copied!=null)change(()->c.replaceGrade(copied));else toast("Copy a node first");},BUTTON,1);
        full(side,"Apply grade to all shots",()->change(()->{for(Clip other:p.cuts)other.copyTree(c);}),BUTTON);
        }
        if(group==1){
        full(side,"Library  ·  Color looks",()->library("Color"),ACTIVE);
        }
        LinearLayout main=box(false,0xff262626);add(dock,main,0,MATCH_PARENT,2);
        LinearLayout selector=row(main);
        String[] names={"Primaries","Curves","Qualifier","Window"};
        for(int i=0;i<4;i++){int n=i;TextView v=button(selector,names[i],()->{palette=n;inspector(false);},i==palette?ACTIVE:PANEL,1);v.setPadding(0,0,0,0);}
        LinearLayout scopes=box(false,BG);
        if(narrowHeight()||getResources().getConfiguration().screenWidthDp<610)add(side,scopes,MATCH_PARENT,205,0);
        else add(dock,scopes,0,MATCH_PARENT,1);
        String[] scopesList={"Histogram","Waveform","RGB parade","Vectorscope"};
        full(scopes,"Scopes    /    "+scopesList[scopeMode]+"  ▾",()->new AlertDialog.Builder(this).setItems(scopesList,(d,v)->{scopeMode=v;prefs.edit().putInt("scope",v).apply();inspector(false);}).show(),PANEL);
        scope=new Scope(this,scopeMode);add(scopes,scope,MATCH_PARENT,0,1);
        if(palette==0){
            LinearLayout bank=row(main);
            int size=Math.min(118,Math.max(52,(int)(dock.getLayoutParams().height/getResources().getDisplayMetrics().density)-100));
            String[] wheels={"Lift","Gamma","Gain","Offset"};
            for(int i=0;i<4;i++){
                LinearLayout column=box(false,0);add(bank,column,0,WRAP_CONTENT,1);
                int pos=SHADOW_X+2*i,lum=i==3?OFFSET:BLACK+i;
                TextView l=label(wheels[i]+"   "+c.grade[lum],11,TEXT);l.setGravity(Gravity.CENTER);
                l.setOnClickListener(v->change(()->{c.grade[pos]=c.grade[pos+1]=c.grade[lum]=0;}));add(column,l,MATCH_PARENT,21,0);
                add(column,new Wheel(this,c.grade,pos),MATCH_PARENT,size,0);
                SeekBar b=new SeekBar(this);b.setMax(200);b.setProgress(c.grade[lum]+100);b.setContentDescription(wheels[i]+" master");
                String wheel=wheels[i];
                b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    boolean tracking;public void onStartTrackingTouch(SeekBar s){tracking=true;beginSlider();}
                    public void onProgressChanged(SeekBar s,int v,boolean user){if(user){if(!tracking){pause();snapshot();}c.grade[lum]=v-100;l.setText(wheel+"   "+(v-100));if(!tracking)commitSlider();}}
                    public void onStopTrackingTouch(SeekBar s){tracking=false;endSlider();}
                });add(column,b,MATCH_PARENT,31,0);
            }
            header(side,"PRIMARY CONTROLS");
            String[] controls={"Exposure (50 = 1 stop)","Contrast","Saturation","Temperature","Tint"};
            for(int i=0;i<controls.length;i++){int k=i;slider(controls[i],-100,100,c.grade[i],v->c.grade[k]=v);}
            slider("Vignette",0,100,c.grade[VIGNETTE],v->c.grade[VIGNETTE]=v);
            slider("Node strength",0,100,100-c.grade[MIX],v->c.grade[MIX]=100-v);
        }else if(palette==1){
            add(main,new Curves(this,c.grade),MATCH_PARENT,0,1);
            header(side,"CHANNEL CURVES");
            LinearLayout channels=row(side);
            int[] bases={CURVE,RED,GREEN,BLUE};String[] labels={"RGB","R","G","B"};
            for(int i=0;i<4;i++){
                int base=bases[i];
                button(channels,labels[i],()->{curveBase=base;inspector(false);},curveBase==base?ACTIVE:BUTTON,1).setPadding(0,0,0,0);
            }
            hint(side,"Drag the quarter, middle and three-quarter points in the graph. The ends stay anchored at black and white.");
            full(side,"Reset curve",()->change(()->Arrays.fill(c.grade,curveBase,curveBase+3,0)),BUTTON);
        }else{
            ScrollView scroll=new ScrollView(this);LinearLayout params=box(false,PANEL);scroll.addView(params);add(main,scroll,MATCH_PARENT,0,1);
            LinearLayout restore=side;side=params;
            if(palette==2){
                slider("Hue center (degrees)",0,359,c.grade[HUE],v->c.grade[HUE]=v);
                slider("Hue range (0 disables)",0,180,c.grade[WIDTH],v->c.grade[WIDTH]=v);
                int[] g=c.grade;
                slider("Saturation min",0,100-g[SAT_CUT],g[SAT_MIN],v->g[SAT_MIN]=v);
                slider("Saturation max",g[SAT_MIN],100,100-g[SAT_CUT],v->g[SAT_CUT]=100-v);
                slider("Luma min",0,100-g[LUM_CUT],g[LUM_MIN],v->g[LUM_MIN]=v);
                slider("Luma max",g[LUM_MIN],100,100-g[LUM_CUT],v->g[LUM_CUT]=100-v);
                slider("Range feather",0,50,g[SOFT],v->g[SOFT]=v);
                full(side,g[INVERT]==0?"Invert qualifier":"Inverted qualifier",()->change(()->g[INVERT]=1-g[INVERT]),g[INVERT]==0?BUTTON:ACTIVE);
                full(side,"Clear selection",()->change(()->{g[WIDTH]=g[HUE]=0;Arrays.fill(g,SAT_MIN,INVERT+1,0);}),BUTTON);
            }else{
                LinearLayout choices=row(side);
                for(int w:new int[]{0,1,-1})button(choices,w==0?"Off":w==1?"Inside":"Outside",()->change(()->c.grade[WINDOW]=w),c.grade[WINDOW]==w?ACTIVE:BUTTON,1);
                slider("Center X",-100,100,c.grade[CX],v->c.grade[CX]=v);
                slider("Center Y",-100,100,c.grade[CY],v->c.grade[CY]=v);
                slider("Radius (%)",5,100,35+c.grade[RADIUS]/2,v->c.grade[RADIUS]=(v-35)*2);
            }
            side=restore;header(side,"SECONDARY CORRECTION");
            hint(side,"The selection limits this node. Use Primaries to adjust its color and brightness.");
            slider("Exposure",-100,100,c.grade[EXP],v->c.grade[EXP]=v);
            slider("Saturation",-100,100,c.grade[SAT],v->c.grade[SAT]=v);
        }
    }
    void channel(Clip c,String name){
        if(!section(name+" · EQ & dynamics"))return;
        suite.route(c);
        header(side,name+"    /    EQ + DYNAMICS");
        String[] stems={"Original","Speech","Residual"};
        full(side,"Neural separation  ·  "+stems[c.stem],()->new AlertDialog.Builder(this)
            .setTitle("Local DTLN  ·  16 kHz speech").setItems(stems,(d,i)->change(()->c.stem=i)).show(),c.stem==0?BUTTON:ACTIVE);
        if(c.stem!=0)hint(side,"Speech is mono. Residual subtracts the estimate. Music and voices may bleed through. Requires 16 kHz or higher.");
        slider("Dialogue focus (%)",0,100,c.voice,v->c.voice=v);
        hint(side,"Emphasizes centered speech and reduces wide stereo and low-level noise.");
        int[] v=c.strip;
        LinearLayout presets=row(side);
        button(presets,"Speech",()->change(()->System.arraycopy(new int[]{-4,3,2,18,2},0,v,0,5)),BUTTON,1);
        button(presets,"Reset",()->change(()->{Arrays.fill(v,0);c.voice=c.stem=0;}),BUTTON,1);
        slider("120 Hz (dB)",-12,12,v[0],x->v[0]=x);
        slider("1.2 kHz (dB)",-12,12,v[1],x->v[1]=x);
        slider("6.5 kHz (dB)",-12,12,v[2],x->v[2]=x);
        slider("Threshold (dBFS, 0 off)",-48,0,-v[3],x->v[3]=-x);
        slider("Ratio (1 bypass)",1,10,v[4]+1,x->v[4]=x-1);
        hint(side,"Linked peak compressor  ·  5 ms attack  ·  120 ms release");
    }
    void splitVoices(Clip clip){
        if(clip.speed!=100||clip.endRate!=0){toast("Separate before changing speed");return;}
        new AlertDialog.Builder(this).setTitle("Separate two speakers?")
            .setMessage("Creates two local mono tracks at the shot start and mutes the original. Check for speaker swaps after pauses. Tracks stay in place if you move the shot.")
            .setNegativeButton("Cancel",null).setPositiveButton("Separate",(dialog,which)->{
                long at=p.start(p.selected);
                pause();release();showBusy("Separating two speakers…");
                java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
                progress.setCancelable(true);progress.setCanceledOnTouchOutside(false);progress.setOnCancelListener(d->stop.set(true));
                Clip source=clip.copy();
                io.execute(()->{
                    try{
                        Clip[] stems=Speakers.run(this,source,stop,n->ui.post(()->{
                            if(!isDestroyed()&&busy&&!stop.get())progress.setMessage("Separating voices   "+n+"%   ·   Back to cancel");
                        }));
                        ui.post(()->{
                            if(isDestroyed())return;hideBusy();
                            if(stems==null||stop.get()||p.current()!=clip){preview();return;}
                            change(()->{clip.gain=0;for(Clip stem:stems)p.audio.add(new Bed(stem,at));audioLane=p.audio.size()-2;});
                        });
                    }catch(Exception|LinkageError e){ui.post(()->{if(!isDestroyed()){hideBusy();preview();error("Speaker separation failed",e);}});}
                });
            }).show();
    }
    int audioLane;
    void insertAudio(Clip c,long at){insertAudio(c,at,null);}
    void insertAudio(Clip c,long at,Clip detach){
        if(p.current()==null||c.out<=c.in){toast("Add a shot and a playable sound first");return;}
        if(p.tracks.locks.contains(Tracks.AUDIO)||detach!=null&&p.tracks.locks.contains(Tracks.MAIN)){
            toast("Unlock the audio and source tracks first");preview();return;
        }
        long length=c.out-c.in;
        // A stopped player can be on the very last millisecond. Back-time the sound there.
        long start=at>=p.total()-1?Math.max(0,p.total()-length):Math.max(0,at);
        Bed inserted=new Bed(c,start);
        change(()->{
            if(detach!=null)detach.gain=0;
            audioLane=p.audio.size();p.audio.add(inserted);p.seek(start);
            expanded=poolOpen=showInspector=studioTools=false;
            page=narrowHeight()?0:2;panels[2]=2;
        });
        if(!p.audio.contains(inserted))return;
        timeline.post(()->{if(p.audio.contains(inserted))timeline.reveal(inserted);});
        toast("A"+(audioLane+3)+" · "+c.name+(length>p.total()-start?" · Extend the timeline to hear the end":""));
    }
    void selectAudio(int index){
        if(index<0||index>=p.audio.size())return;
        audioLane=index;panels[2]=2;poolOpen=false;seek(p.audio.get(index).at);gotoPage(2);
        timeline.reveal(p.audio.get(index));
    }
    void chooseAudio(){
        String[] names=new String[p.audio.size()];
        for(int n=0;n<names.length;n++)names[n]="A"+(n+3)+"   "+p.audio.get(n).clip.name;
        type.pick("Audio tracks",names,this::selectAudio);
    }
    void trimAudio(Bed bed,int direction){
        long offset=p.cursor-bed.at;
        Clip clip=bed.clip;
        if(offset<40||clip.out-clip.in-offset<40){toast("Seek inside this audio track");return;}
        change(()->{
            long point=clip.in+offset;
            if(direction<0){bed.at=p.cursor;clip.in=point;}
            else if(direction>0)clip.out=point;
            else{
                Clip tail=clip.copy();tail.in=point;clip.out=point;
                audioLane=p.audio.size();p.audio.add(new Bed(tail,p.cursor));
            }
        });
    }
    void audioActions(){
        LinearLayout quick=row(side);
        new Icon(this,quick,Mark.PLUS,"Add audio",()->type.pick("Add audio",new String[]{"Import file","Sound library","Find beats"},i->{
            if(i==0)pick(16);else if(i==1)media.sounds();else pro.beats();
        }),ACTIVE,true);
        new Icon(this,quick,Mark.MIC,"Record",audioRecorder::open,PANEL,true);
        new Icon(this,quick,Mark.SPEECH,"Narrate",()->NeuralVoice.compose(this),PANEL,true);
    }
    void audioPanel(Clip c){
        int group=tabs("Clip","Music","Tracks","Mix");
        if(group==3){suite.mix();if(section("Bus routing"))Buses.panel(this,suite.group);return;}
        if(group==0){
        if(c.still()){
            hint(side,"This photo has no audio. Add a soundtrack or a voiceover.");
            audioActions();return;
        }
        full(side,"Extract audio",()->media.capture(false),BUTTON);
            full(side,"Voice tools",()->type.pick("Clip audio",new String[]{"Enhance voice","Remove noise","Studio dialogue","Reset voice processing","Balance or cut silence","Separate two speakers"},i->{
                if(i==4)Dialogue.offer(this,c);else if(i==5)splitVoices(c);else LocalTools.applyVoice(this,c,i);
            }),ACTIVE);
            slider("Clip fade in/out (ms)",0,3000,c.soundFade,v->c.soundFade=v);
            slider("Clip volume (%)",0,150,c.gain,v->c.gain=v);
            full(side,c.gain==0?"Restore audio":"Mute clip",()->change(()->c.gain=c.gain==0?100:0),BUTTON);
        channel(c,"A1");
        return;
        }
        if(group==2){
        audioActions();
        if(!p.audio.isEmpty()){
            audioLane=Math.max(0,Math.min(p.audio.size()-1,audioLane));
            Bed activeBed=p.audio.get(audioLane);
            full(side,"A"+(audioLane+3)+"   "+activeBed.clip.name+"    ▾",this::chooseAudio,ACTIVE);
            LinearLayout actions=row(side);
            icon(actions,Mark.TRIM_IN,"Trim audio start",()->trimAudio(activeBed,-1));
            icon(actions,Mark.SPLIT,"Split audio",()->trimAudio(activeBed,0));
            icon(actions,Mark.TRIM_OUT,"Trim audio end",()->trimAudio(activeBed,1));
            icon(actions,Mark.COPY,"Duplicate audio here",()->insertAudio(activeBed.clip.copy(),p.cursor));
            icon(actions,Mark.DELETE,"Delete audio",()->change(()->p.audio.remove(activeBed)));
        }
        for(int i=0;i<p.audio.size();i++){
            if(i!=audioLane)continue;
            Bed bed=p.audio.get(i);Clip song=bed.clip;
            LinearLayout position=row(side);
            button(position,"Go to start",()->seek(bed.at),BUTTON,1);
            button(position,"Move here",()->change(()->bed.at=Math.min(p.cursor,p.total()-1)),BUTTON,1);
            full(side,"Voice tools",()->type.pick(song.name,LocalTools.voiceNames,k->LocalTools.applyVoice(this,song,k)),BUTTON);
            slider("Level (%)",0,150,song.gain,v->song.gain=v);
            slider("Fade (ms)",0,5000,song.soundFade,v->song.soundFade=v);
            channel(song,"A"+(i+3));

        }
        return;
        }
        full(side,p.music==null?"＋  Choose music":"Replace music",()->pick(MUSIC),ACTIVE);
        if(p.music==null){hint(side,"Music plays once, starting at the beginning of the timeline. Move it to the playhead after importing.");return;}
        hint(side,p.music.name+"   ·   "+Timeline.time(p.musicStart));
        slider("Duck under captions (%)",0,100,p.duck,v->p.duck=v);
        slider("Music volume (%)",0,100,p.musicGain,v->p.musicGain=v);
        slider("Fade in and out (ms)",0,6000,p.musicFade,v->p.musicFade=v);
        channel(p.music,"A2");
        full(side,"Start at playhead",()->change(()->p.musicStart=p.cursor>=p.total()?0:p.cursor),BUTTON);
        full(side,"Start at zero",()->change(()->p.musicStart=0),BUTTON);
        full(side,"Remove music",()->change(()->p.music=null),BUTTON);
    }
    void delivery(){
        int group=tabs("Movie","Quality","Files","Still");
        if(group==2){
        full(side,"Batch export projects",deliver::batch,BUTTON);
        if(p.current()!=null)full(side,"Export EDL  ·  Video cuts",pro::export,BUTTON);
        if(p.current()!=null){
            full(side,"Export multitrack XML",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("application/xml").putExtra(Intent.EXTRA_TITLE,p.name+"-tracks.xml"),37),BUTTON);
            hint(side,"Offline V1 and overlay cuts, music and beds. Relink by name. No camera audio tracks, titles, grades or mix automation.");
            full(side,"Export timeline XML  ·  V1",()->suite.send(true),BUTTON);
            full(side,"Save project snapshot",()->suite.send(false),BUTTON);
        }
        full(side,"Open project snapshot",()->pick(24),BUTTON);
        full(side,"Read .prproj or .drp cuts",()->pick(26),BUTTON);
        hint(side,"Experimental. One contiguous sequence only. For Resolve, set FPS first. Match original filenames. Effects and audio edits are skipped.");
        full(side,"Import timeline XML  ·  V1",()->pick(25),BUTTON);
        hint(side,"Import source videos into the pool first. XML restores cuts only. Original clip sound follows the cuts.");
        hint(side,"Snapshots require this installation and the original media. XML carries video cuts only.");
        return;
        }
        if(group==0){
        hint(side,p.width()+" × "+p.height()+"   ·   "+(p.codec==0?"H.264":"H.265")+" / AAC\n"+Timeline.time(p.total())+(p.hdr?"   ·   Keep HDR":"   ·   SDR"));
        full(side,"Canvas & output format   ›",()->{PreferencesPanel menu=new PreferencesPanel(this);menu.show();menu.display(4);},BUTTON);
        full(side,"Export movie",this::export,ACCENT);
        if(!Cue.timeline(p).isEmpty()){
            full(side,p.burn?"Burn captions   ·   On":"Burn captions   ·   Off",()->change(()->p.burn=!p.burn),BUTTON);
            full(side,"Save subtitles (.srt)",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,p.name+".srt"),18),BUTTON);
        }
        return;
        }
        if(group==1){
        full(side,p.hdr?"Keep source HDR   ·   HEVC":"SDR   ·   Tap to preserve HDR",()->change(()->{
            p.hdr=!p.hdr;if(p.hdr)p.codec=1;p.monitor=false;p.patches=false;release();
        }),p.hdr?ACTIVE:BUTTON);
        if(p.hdr){
            hint(side,"Matching BT.2020 sources only. Disable SDR grades, overlays, captions and effects.");
            hdrControls();
            full(side,p.master?"HDR trim  ·  On":"HDR trim  ·  Off",()->change(()->p.master=!p.master),p.master?ACTIVE:BUTTON);
            if(p.master){
                slider("Exposure (EV × 100)",-300,300,p.ev,v->p.ev=v);
                slider("BT.2020 saturation (%)",0,200,p.chroma,v->p.chroma=v);
                slider("Peak (‰ of linear range)",10,1000,p.peak,v->p.peak=v);
                slider("Knee (% of peak)",10,99,p.knee,v->p.knee=v);
                hint(side,"PQ 100‰ = 1000 nits. HLG uses relative scene light. Verify on an HDR monitor.");
                full(side,"PQ  ·  1000 nit ceiling",()->change(()->{p.peak=100;p.knee=75;}),BUTTON);
            }
        }
        slider("Video Mb/s  ·  0 auto",0,80,p.mbps,v->p.mbps=v);
        hint(side,"Preview up to 720p. Export depends on available storage and the device encoder. Keep PrismCut open until it finishes.");
        full(side,"Export movie",this::export,ACCENT);return;
        }
        full(side,"AI upscale 4×   ·   ESRGAN",()->captureFrame(1),BUTTON);
        full(side,"Remove object   ·   Texture fill",()->captureFrame(2),BUTTON);
        hint(side,"4× uses a capture up to 1280 × 720 or the portrait equivalent. These tools create separate still images. They leave the movie unchanged.");
        full(side,"Save preview frame as PNG",this::captureFrame,BUTTON);
    }
    void discardPng(){
        if(stillPng!=null)stillPng.delete();stillPng=null;
        if(stillFrame!=null)stillFrame.recycle();stillFrame=null;
    }
    void savePng(Bitmap image){
        stillFrame=image;
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/png").putExtra(Intent.EXTRA_TITLE,p.name+"-"+p.cursor+".png"),PHOTO);}
        catch(Exception e){discardPng();error("Unable to select destination",e);preview();}
    }
    void upscale(Bitmap frame){
        Diagnostics.operation="4× ESRGAN";
        release();
        java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
        enlarging=stop;
        showBusy("4× ESRGAN  ·  Starting…");
        progress.setCancelable(true);progress.setCanceledOnTouchOutside(false);progress.setOnCancelListener(d->stop.set(true));
        AlertDialog dialog=progress;
        io.execute(()->{
            File tempPng=null;
            try{
                tempPng=File.createTempFile("enlarged",".png",getCacheDir());
                File out=tempPng;
                Enlarge.run(this,frame,out,stop,n->ui.post(()->{if(!isDestroyed()&&dialog.isShowing())dialog.setMessage("4× ESRGAN   "+n+"%   ·   Back to cancel");}));
                if(stop.get())out.delete();
                ui.post(()->{
                    if(isDestroyed()||isFinishing()){out.delete();return;}
                    enlarging=null;hideBusy();
                    if(stop.get()){out.delete();preview();return;}
                    stillPng=out;savePng(null);
                });
            }catch(Exception|LinkageError|OutOfMemoryError e){
                if(tempPng!=null)tempPng.delete();
                ui.post(()->{if(!isDestroyed()){enlarging=null;hideBusy();error("Unable to enlarge frame",e);preview();}});
            }finally{frame.recycle();}
        });
    }
    void repair(Bitmap frame){
        int w=frame.getWidth(),h=frame.getHeight();
        Rect selection=new Rect();
        View view=new View(this){
            final Paint brush=new Paint();final RectF dst=new RectF();int sx,sy;
            protected void onDraw(Canvas canvas){
                float scale=Math.min(getWidth()/(float)w,getHeight()/(float)h);
                dst.set(0,0,w*scale,h*scale);dst.offset((getWidth()-dst.width())/2,(getHeight()-dst.height())/2);
                canvas.drawBitmap(frame,null,dst,null);
                brush.setColor(0x99ff762d);
                canvas.drawRect(dst.left+selection.left*scale,dst.top+selection.top*scale,dst.left+selection.right*scale,dst.top+selection.bottom*scale,brush);
            }
            public boolean onTouchEvent(MotionEvent event){
                int x=Math.max(3,Math.min(w-3,(int)((event.getX()-dst.left)*w/dst.width())));
                int y=Math.max(3,Math.min(h-3,(int)((event.getY()-dst.top)*h/dst.height())));
                if(event.getAction()==MotionEvent.ACTION_DOWN){sx=x;sy=y;}
                selection.set(Math.min(sx,x),Math.min(sy,y),Math.max(sx,x),Math.max(sy,y));invalidate();return true;
            }
        };
        view.setMinimumHeight((int)(getResources().getDisplayMetrics().heightPixels*.48));
        new AlertDialog.Builder(this).setTitle("Drag over a small object  ·  Texture fill").setView(view)
            .setNegativeButton("Cancel",null).setPositiveButton("Fill and save PNG",(d,i)->{
                if(selection.isEmpty()||selection.width()*selection.height()>w*h/4){toast("Select up to a quarter of the frame");return;}
                showBusy("Synthesizing texture…");
                io.execute(()->{
                    try{
                    int[] rgb=new int[w*h];frame.getPixels(rgb,0,w,0,0,w,h);
                    PatchFill.apply(rgb,w,h,selection.left,selection.top,selection.right,selection.bottom);
                    frame.setPixels(rgb,0,w,0,0,w,h);
                    ui.post(()->{if(!isDestroyed()){hideBusy();savePng(frame);}});
                    }catch(Exception|OutOfMemoryError ex){
                        ui.post(()->{if(!isDestroyed()){hideBusy();error("Unable to repair frame",ex);}});
                    }
                });
            }).show();
    }
    void captureFrame(){captureFrame(0);}
    void captureFrame(int action){
        if(p.current()==null||busy||capturing)return;
        if(uiPending||activeDrags>0){
            if(activeDrags==0){ui.removeCallbacks(redraw);redraw.run();}
            toast("Wait for the updated frame, then capture again");return;
        }
        if(player==null||player.getPlaybackState()!=Player.STATE_READY||player.getPlayerError()!=null){
            toast("Wait for playback to be ready before saving a frame");return;
        }
        if(p.monitor){toast("Switch to SDR preview to save a PNG");return;}
        pause();Diagnostics.operation="Capture frame";
        if(screen.getWidth()<8||screen.getHeight()<8||!screen.getHolder().getSurface().isValid()){
            toast("Wait for a visible preview frame");return;
        }
        try{
            int[] size=Limits.capture(screen.getWidth(),screen.getHeight(),action==1);
            Bitmap frame=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);
            capturing=true;
            PixelCopy.request(screen,frame,code->{
                capturing=false;
                if(!active||isDestroyed()||isFinishing()||busy||code!=PixelCopy.SUCCESS){
                    frame.recycle();if(active&&code!=PixelCopy.SUCCESS)toast("Wait for a preview frame");return;
                }
                if(action==1)upscale(frame);else if(action==2)repair(frame);else savePng(frame);
            },ui);
        }catch(Exception|OutOfMemoryError e){capturing=false;error("Capture failed",e);}
    }
    void toggleMonitor(){
        if(!p.monitor)try{
            int t=Hdr.validate(this,p);
            Display.HdrCapabilities caps=getWindowManager().getDefaultDisplay().getHdrCapabilities();
            int need=t==MediaFormat.COLOR_TRANSFER_HLG?Display.HdrCapabilities.HDR_TYPE_HLG:Display.HdrCapabilities.HDR_TYPE_HDR10;
            if(caps==null||!Arrays.stream(caps.getSupportedHdrTypes()).anyMatch(x->x==need))
                throw new IOException("The current display does not advertise the required HDR format.");
        }catch(Exception e){error("HDR preview unavailable",e);return;}
        release();p.response=null;p.monitor=!p.monitor;p.patches=false;preview();inspector(false);
    }
    void hdrControls(){
        full(side,p.monitor?"Monitor   ·   HDR requested":"Monitor   ·   SDR",this::toggleMonitor,p.monitor?ACTIVE:BUTTON);
        if(p.monitor){
            hint(side,"Use a meter. Hardware tone mapping can affect output. RGB gains affect monitoring only and reset on project reload.");
            full(side,p.patches?"Show video":"Show reference patches",()->{p.patches=!p.patches;preview();inspector(false);},p.patches?ACTIVE:BUTTON);
            if(p.patches)hint(side,"PQ targets from left to right — 0, 100, 203, 400, 1000 nits before gains. HLG uses 0, 1, 2.03, 4, 10% scene light.");
            slider("Monitor R (‰)",750,1250,p.red,v->p.red=v);
            slider("Monitor G (‰)",750,1250,p.green,v->p.green=v);
            slider("Monitor B (‰)",750,1250,p.blue,v->p.blue=v);
            full(side,"Balance from meter readings",suite::balance,ACTIVE);
            full(side,p.response==null?"Fit PQ response from meter":"PQ correction active · clear",()->{
                if(p.response==null)Response.enter(this);else{p.response=null;preview();inspector(false);}
            },p.response==null?BUTTON:ACTIVE);
            hint(side,"Reset before measuring all five patches. Verify again with the meter. Preview only.");
            full(side,"PQ monitor profile",()->Response.profiles(this),BUTTON);
            full(side,"Check measured PQ output",()->Response.check(this),BUTTON);
            full(side,"Reset monitor",()->{p.response=null;p.red=p.green=p.blue=1000;preview();inspector(false);},BUTTON);
        }
        full(side,p.metadata?"PQ metadata   ·   On":"PQ metadata   ·   Off",()->change(()->p.metadata=!p.metadata),p.metadata?ACTIVE:BUTTON);
        if(p.metadata){
            hint(side,"Enter measured values. MP4 mdcv and clli tags only. No HEVC SEI rewrite. MaxFALL must not exceed MaxCLL.");
            full(side,p.p3?"Display   ·   P3 D65":"Display   ·   BT.2020 D65",()->change(()->p.p3=!p.p3),BUTTON);
            slider("Display peak (nits)",100,10000,p.nits,v->p.nits=v);
            slider("Black (0.0001 nit)",0,1000,p.black,v->p.black=v);
            slider("MaxCLL (nits)",1,10000,p.cll,v->p.cll=v);
            slider("MaxFALL (nits)",1,10000,p.fall,v->p.fall=v);
        }
    }
    void export(){
        if(p.current()==null){toast("Add a clip first");return;}
        pause();persist();
        if(page!=3||panels[3]>1){panels[3]=0;gotoPage(3);return;}
        if(p.hdr)try{Hdr.validate(this,p);}catch(Exception e){error("HDR export unavailable",e);return;}
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("video/mp4").putExtra(Intent.EXTRA_TITLE,p.name+".mp4"),SAVE);
    }
    void showBusy(String message){
        busy=true;getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("PrismCut").setMessage(message).setCancelable(false);
        if(encoder!=null)builder.setNegativeButton("Cancel render",(d,i)->{
            if(encoder!=null){cancelEncoder();hideBusy();preview();toast("Render cancelled");}
        });
        progress=builder.create();progress.show();
    }
    void hideBusy(){
        busy=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(progress!=null){progress.dismiss();progress=null;}
    }
    void saveFrame(Uri to){
        Bitmap bitmap=stillFrame;stillFrame=null;
        File png=stillPng;stillPng=null;
        if(bitmap==null&&png==null){toast("Capture the frame again");return;}
        showBusy("Saving frame…");
        io.execute(()->{
            try{
                try(OutputStream out=getContentResolver().openOutputStream(to,"wt")){
                    if(out==null)throw new IOException("Cannot open destination");
                    if(png!=null)try(InputStream in=new FileInputStream(png)){
                        byte[] block=new byte[65536];for(int n;(n=in.read(block))>0;)out.write(block,0,n);
                    }else if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Cannot write PNG");
                }
                ui.post(()->{if(!isDestroyed()){hideBusy();preview();toast("Frame saved");}});
            }catch(Exception|OutOfMemoryError e){ui.post(()->{if(!isDestroyed()){hideBusy();preview();error("Save failed",e);}});}
            finally{if(png!=null)png.delete();if(bitmap!=null)bitmap.recycle();}
        });
    }
    boolean preparingExport;
    void render(Uri to){render(to,p,null);}
    void render(Uri to,Project source,Runnable done){render(to,source,done,-1);}
    void render(Uri to,Project source,Runnable done,int bus){render(to,source,done,bus,null);}
    void render(Uri to,Project source,Runnable done,int bus,String batchName){
        boolean linked=GifSearch.linked(source);
        if(linked||AudioLane.needed(source)||AudioLane.photoMix(source)||bus==-1&&PhotoAudio.supports(source)){
            release();preparingExport=true;showBusy(linked?"Connecting to GIPHY…":"Preparing audio…");
            String json=source.save();long ticket=generation;
            progress.setCancelable(true);progress.setCanceledOnTouchOutside(false);
            progress.setOnCancelListener(d->{preparingExport=false;release();hideBusy();preview();});
            io.execute(()->{
                try{
                    Project graph=linked?GifSearch.resolve(this,json):Project.load(json);
                    if(bus==-1&&PhotoAudio.supports(graph)){
                        File audio=File.createTempFile("photo-mix-",".mp4",getCacheDir());
                        try{
                            boolean hasAudio=PhotoAudio.encode(this,graph,audio,()->generation!=ticket,n->ui.post(()->{
                                if(ticket==generation&&progress!=null)progress.setMessage("Mixing narration and music · "+n+"%");
                            }));
                            ui.post(()->{
                                if(isDestroyed()||generation!=ticket){audio.delete();return;}
                                preparingExport=false;hideBusy();
                                if(hasAudio){retry=new SplitExport();retry.audio=audio;}else audio.delete();
                                renderPass(to,graph,done,bus,batchName,Render.PICTURE_ONLY);
                            });
                            return;
                        }catch(Exception failed){audio.delete();throw failed;}
                    }
                    audioCache.prepare(this,graph,ticket);
                    ui.post(()->{if(!isDestroyed()&&ticket==generation){preparingExport=false;hideBusy();renderReady(to,graph,done,bus,batchName);}});
                }catch(Exception ex){ui.post(()->{if(!isDestroyed()&&ticket==generation){
                    preparingExport=false;hideBusy();error(linked?"Could not prepare linked media":"Could not prepare the audio mix",ex);preview();
                }});}
            });return;
        }
        renderReady(to,source,done,bus,batchName);
    }
    void renderReady(Uri to,Project source,Runnable done,int bus,String batchName){
        if(source.studio.liveMix&&(bus<0||bus==4)&&!Submix.supported(source)){
            toast("Live group effects bypassed. Turn off live submix before exporting.");return;
        }
        renderPass(to,source,done,bus,batchName,bus);
    }
    void renderPass(Uri to,Project source,Runnable done,int bus,String batchName,int pass){
        Diagnostics.operation=pass==Render.PICTURE_ONLY?"Picture encoding":pass>=0?"Audio encoding":"Video export";release();temp=null;
        try{
            final int expected=source.hdr?Hdr.validate(this,source):0;
            final byte[] tags=source.hdr&&source.metadata?Mastering.boxes(source.p3,source.nits,source.black,source.cll,source.fall):null;
            temp=File.createTempFile("render-",".mp4",getCacheDir());
            Transformer.Builder builder=new Transformer.Builder(this).setMaxDelayBetweenMuxerSamplesMs(45000L);
            if(source.mbps>0)builder.setEncoderFactory(new DefaultEncoderFactory.Builder(this)
                .setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(source.mbps*1000000).build()).build());
            Transformer[] handle=new Transformer[1];
            encoder=handle[0]=builder.setVideoMimeType(source.codec==1?MimeTypes.VIDEO_H265:MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(new Transformer.Listener(){
                    public void onCompleted(Composition graph,ExportResult result){
                        if(encoder!=handle[0]||isDestroyed())return;
                        SplitExport split=retry;retry=null;
                        if(split!=null)split.video=temp;
                        encoder=null;progress.getButton(AlertDialog.BUTTON_NEGATIVE).setVisibility(View.GONE);
                        progress.setMessage(split==null?"Writing MP4…":"Combining audio and video…");File encoded=temp;
                        io.execute(()->{
                            File movie=encoded;
                            try{
                                if(split!=null){
                                    movie=File.createTempFile("joined-",".mp4",getCacheDir());
                                    split.join(movie);
                                }
                                if(expected!=0)Hdr.verify(movie,expected);
                                if(tags!=null){Mastering.apply(movie,tags);Hdr.verify(movie,expected);}
                                Uri dest=batchName==null?to:deliver.create(to,batchName);
                                try(InputStream in=new FileInputStream(movie);OutputStream out=getContentResolver().openOutputStream(dest,"wt")){
                                    if(out==null)throw new IOException("No writable destination");
                                    byte[] buf=new byte[131072];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                                }
                                movie.delete();ui.post(()->{if(!isDestroyed()){hideBusy();preview();if(done!=null)done.run();else if(bus>=0)toast("Audio saved");else media.saved(to);}});
                            }catch(Exception e){movie.delete();ui.post(()->{if(!isDestroyed()){hideBusy();preview();error("Could not finish MP4",e);}});}finally{if(split!=null)split.clear();}
                        });
                    }
                    public void onError(Composition graph,ExportResult result,ExportException ex){
                        if(encoder!=handle[0]||isDestroyed())return;
                        failed(ex);
                    }
                }).build();
            String stage=pass==Render.PICTURE_ONLY?"Encoding picture":batchName==null?"Rendering":batchName;
            showBusy(stage+"…");
            Transformer current=encoder;
            encoder.start(Render.graph(this,source,false,false,pass),temp.getAbsolutePath());
            ui.postDelayed(new Runnable(){
                public void run(){
                    if(encoder!=current||isDestroyed())return;
                    ProgressHolder state=new ProgressHolder();
                    try{if(current.getProgress(state)==Transformer.PROGRESS_STATE_AVAILABLE&&encoder==current&&progress!=null)progress.setMessage(state.progress>=100?stage+" · Finishing…":stage+"   "+state.progress+"%");}
                    catch(IllegalStateException ex){if(encoder==current)failed(ex);return;}
                    ui.postDelayed(this,450);
                }
            },450);
        }catch(Exception e){failed(e);}
    }
    void cancelEncoder(){
        Transformer activeEncoder=encoder;encoder=null;
        try{if(activeEncoder!=null)activeEncoder.cancel();}
        catch(RuntimeException ex){android.util.Log.w("PrismCut","Stopping encoder",ex);}
        finally{if(temp!=null)temp.delete();temp=null;clearRetry();}
    }
    void failed(Exception e){
        if(isDestroyed())return;
        cancelEncoder();hideBusy();preview();error("Export stopped · "+Diagnostics.operation,e);
    }
}
