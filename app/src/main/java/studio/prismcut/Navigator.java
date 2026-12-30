package studio.prismcut;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import studio.prismcut.Icon.Mark;
import static studio.prismcut.Editor.*;

/** A searchable sheet keeps less frequent destinations off the editing toolbar. */
final class Navigator {
    final Editor e;
    final Dialog dialog;
    final LinearLayout list;
    final EditText search;
    final ScrollView scroll;
    final LinearLayout tabs;
    static final String[] groups={"Edit","Media","Timeline","Project"};
    String current=groups[0];
    record Route(String category,String name,String tags,Mark mark,Runnable run){}
    final List<Route> routes=new ArrayList<>();
    void route(String group,String title,String tags,Mark mark,Runnable action){
        routes.add(new Route(group,title,tags,mark,action));
    }
    void page(int page){e.poolOpen=e.showInspector=e.studioTools=false;e.gotoPage(page);}
    Navigator(Editor editor){
        e=editor;e.pause();
        dialog=new Dialog(e,android.R.style.Theme_Material_NoActionBar);
        LinearLayout shell=e.box(false,BG);int pad=e.dp(12);shell.setPadding(pad,pad,pad,pad);
        LinearLayout head=e.row(shell);
        search=new EditText(e);search.setHint("Find a tool");search.setHintTextColor(MUTED);
        search.setTextColor(TEXT);search.setSingleLine();search.setTextSize(e.phone()?14:16);
        e.add(head,search,0,48,1);e.button(head,"Close",dialog::dismiss,BUTTON,0);
        tabs=e.row(shell);
        scroll=new ScrollView(e);list=e.box(false,BG);scroll.addView(list);e.add(shell,scroll,-1,0,1);
        route("Edit","Auto","quick actions offline smart mask smart reframe isolate subject",Mark.BOLT,e::quick);
        route("Edit","Photo","image editor still rotate duration flip zoom fill fit png",Mark.MEDIA,()->page(4));
        route("Edit","Color","grade grading wheels lut contrast saturation curves enhance",Mark.COLOR,()->page(1));
        route("Edit","Effects","filters library",Mark.FX,()->e.library("Effects"));
        route("Edit","Mask","shape feather circle overlay",Mark.MASK,()->{
            if(Looks.selected(e)!=null){e.panels[5]=2;page(5);}else Looks.open(e,1);
        });
        route("Edit","Retouch","skin opacity noise smoothing",Mark.PHOTO,()->Looks.open(e,0));
        route("Edit","Relight","light shadow warmth",Mark.LIGHT,()->Looks.open(e,2));
        route("Edit","Motion","motion blur stabilize stabilization camera tracking auto reframe",Mark.KEY,()->Looks.open(e,3));
        route("Edit","Transitions","library fade",Mark.COMPARE,()->e.library("Transitions"));
        route("Media","B-roll","cutaway overlay",Mark.LAYERS,()->e.library("B-roll"));
        route("Media","Media pool","files footage",Mark.MEDIA,()->{e.poolOpen=true;e.showInspector=e.studioTools=false;e.gotoPage(0);});
        route("Media","Stock media","pexels pixabay giphy gif illustration vector video photo",Mark.PHOTO,()->new Stock(e,false).show());
        route("Media","Sounds","freesound music songs mp3",Mark.AUDIO,()->new Freesound(e).show());
        route("Media","Record","camera teleprompter audio microphone voice",Mark.MIC,e.audioRecorder::open);
        route("Media","Auto captions","subtitles transcribe",Mark.SPEECH,()->{e.type.captions=true;e.type.tab=0;page(7);});
        route("Media","Import SRT","import srt captions subtitles",Mark.TEXT,()->{if(e.p.current()!=null)e.pick(20);else e.toast("Add a clip first");});
        route("Timeline","Layers","overlays",Mark.LAYERS,()->page(5));
        route("Timeline","Replace clip","swap entire main clip media",Mark.MEDIA,()->{if(e.p.current()!=null&&LocalTools.editable(e,Tracks.MAIN))e.pick(44);else if(e.p.current()==null)e.toast("Choose a clip first");});
        route("Timeline","Layer order","layer overlay bring forward backward front back reorder",Mark.LAYERS,()->{e.panels[5]=0;page(5);});
        route("Timeline","Fit timeline","zoom timeline",Mark.OUT,()->e.timeline.zoomBy(1/e.timeline.zoom));
        route("Timeline","Track locks","lock unlock ripple video audio titles",Mark.LAYERS,()->e.p.tracks.panel(e));
        route("Timeline","Pro toolbar","studio toolbar trim split duplicate",Mark.CUT,()->{e.poolOpen=e.showInspector=false;e.studioTools=true;e.gotoPage(0);});
        route("Timeline","Studio","advanced editing studio tools keyframes",Mark.PRECISION,()->{e.poolOpen=e.showInspector=e.studioTools=false;e.pro.open(2);});
        route("Project","Gemini","assistant agent",Mark.AGENT,e::agent);
        route("Project","Projects","projects history restore autosave",Mark.HOME,e::projects);
        route("Project","Drive backup","desktop cloud backup",Mark.EXPORT,()->new Portable(e).menu());
        route("Project","Settings","keys preferences workspace lite balanced studio",Mark.ADJUST,()->new PreferencesPanel(e).show());
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter(s.toString());scroll.scrollTo(0,0);}
        });
        filter("");dialog.setContentView(shell);
        Window w=dialog.getWindow();w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();e.workspace.enter(shell);android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        w.setLayout(Math.min(m.widthPixels,e.dp(560)),Math.min(e.dp(e.phone()?300:360),(int)(m.heightPixels*.88)));
    }
    void filter(String s){
        list.removeAllViews();String previous="",q=CreativeHub.normalize(s);
        tabs.setVisibility(q.isEmpty()?View.VISIBLE:View.GONE);
        if(q.isEmpty()){
            tabs.removeAllViews();
            for(String category:groups){
                TextView tab=e.button(tabs,category,()->{current=category;filter("");scroll.scrollTo(0,0);e.workspace.enter(list);},
                    current.equals(category)?ACTIVE:BG,1);
                tab.setSelected(current.equals(category));tab.setPadding(0,0,0,0);
            }
        }
        String[] parts=q.split("\\s+");
        LinearLayout row=null;
        outer:for(Route r:routes){
            if(q.isEmpty()&&!current.equals(r.category))continue;
            String keywords=CreativeHub.normalize(r.category+" "+r.name+" "+r.tags);
            for(String part:parts)if(!keywords.contains(part))continue outer;
            if(!q.isEmpty()&&!previous.equals(r.category)){
                e.header(list,r.category);previous=r.category;row=null;
            }
            if(row==null||row.getChildCount()==3){
                row=e.row(list);row.setPadding(0,e.dp(6),0,0);
            }
            Icon tile=new Icon(e,row,r.mark,r.name,()->{dialog.dismiss();r.run.run();},PANEL,true);
            tile.getLayoutParams().height=e.dp(e.phone()?50:60);
        }
        if(!q.isEmpty())e.full(list,"Search Library for “"+s.trim()+"”",()->{
            dialog.dismiss();CreativeHub hub=new CreativeHub(e,"All");hub.show();hub.query.setText(s.trim());
        },ACTIVE);
    }
}
