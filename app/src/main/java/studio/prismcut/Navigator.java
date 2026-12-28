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
        search.setTextColor(TEXT);search.setSingleLine();search.setTextSize(16);
        e.add(head,search,0,48,1);e.button(head,"Close",dialog::dismiss,BUTTON,0);
        ScrollView scroll=new ScrollView(e);list=e.box(false,BG);scroll.addView(list);e.add(shell,scroll,-1,0,1);
        route("MEDIA","Stock","pexels pixabay giphy gif illustration vector video photo",Mark.PHOTO,()->new Stock(e,false).show());
        route("MEDIA","Sounds","freesound music songs mp3",Mark.AUDIO,()->new Freesound(e).show());
        route("MEDIA","Media pool","files footage",Mark.MEDIA,()->{e.poolOpen=true;e.showInspector=e.studioTools=false;e.gotoPage(0);});
        route("EDIT","Mask","shape feather circle overlay",Mark.LAYERS,()->{
            if(Looks.selected(e)!=null){e.panels[5]=2;page(5);}else Looks.open(e,1);
        });
        route("EDIT","Retouch","skin opacity noise smoothing",Mark.PHOTO,()->Looks.open(e,0));
        route("EDIT","Relight","light shadow warmth",Mark.FX,()->Looks.open(e,2));
        route("EDIT","Motion","motion blur stabilize stabilization camera tracking auto reframe",Mark.KEY,()->Looks.open(e,3));
        route("EDIT","Order","layer overlay bring forward backward front back reorder",Mark.LAYERS,()->{e.panels[5]=0;page(5);});
        route("EDIT","Fit","zoom timeline",Mark.OUT,()->e.timeline.zoomBy(1/e.timeline.zoom));
        route("EDIT","Captions","subtitles transcribe",Mark.TEXT,()->{e.type.captions=true;e.type.tab=0;page(7);});
        route("EDIT","Color","grade grading wheels lut",Mark.COLOR,()->page(1));
        route("EDIT","Photo","image editor",Mark.PHOTO,()->page(4));
        route("EDIT","Effects","filters library",Mark.FX,()->e.library("Effects"));
        route("EDIT","Transitions","library fade",Mark.COMPARE,()->e.library("Transitions"));
        route("EDIT","B-roll","cutaway overlay",Mark.LAYERS,()->e.library("B-roll"));
        route("EDIT","Replace","swap entire main clip media",Mark.MEDIA,()->{if(e.p.current()!=null&&LocalTools.editable(e,Tracks.MAIN))e.pick(44);else if(e.p.current()==null)e.toast("Choose a clip first");});
        route("EDIT","Tracks","lock unlock ripple video audio titles",Mark.LAYERS,()->e.p.tracks.panel(e));
        route("EDIT","Subtitles","import srt captions",Mark.TEXT,()->{if(e.p.current()!=null)e.pick(20);else e.toast("Add a clip first");});
        route("PROJECT","Home","projects history restore autosave",Mark.HOME,e::projects);
        route("PROJECT","Settings","keys preferences",Mark.PANEL,()->new PreferencesPanel(e).show());
        route("PROJECT","Drive","desktop cloud backup",Mark.EXPORT,()->new Portable(e).menu());
        route("STUDIO","Advanced","advanced editing studio tools",Mark.PRECISION,()->{e.poolOpen=e.showInspector=e.studioTools=false;e.pro.open(2);});
        route("STUDIO","Toolbar","studio toolbar",Mark.CUT,()->{e.poolOpen=e.showInspector=false;e.studioTools=true;e.gotoPage(0);});
        route("STUDIO","Record","camera teleprompter audio microphone voice",Mark.AUDIO,e.audioRecorder::open);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter(s.toString());scroll.scrollTo(0,0);}
        });
        filter("");dialog.setContentView(shell);
        Window w=dialog.getWindow();w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        w.setLayout(Math.min(m.widthPixels,e.dp(560)),Math.min(e.dp(504),(int)(m.heightPixels*.88)));
    }
    void filter(String s){
        list.removeAllViews();String previous="",q=CreativeHub.normalize(s);
        String[] parts=q.split("\\s+");
        LinearLayout row=null;
        outer:for(Route r:routes){
            String keywords=CreativeHub.normalize(r.category+" "+r.name+" "+r.tags);
            for(String part:parts)if(!keywords.contains(part))continue outer;
            if(!previous.equals(r.category)){
                e.header(list,r.category);previous=r.category;row=null;
            }
            if(row==null||row.getChildCount()==3)row=e.row(list);
            new Icon(e,row,r.mark,r.name,()->{dialog.dismiss();r.run.run();},PANEL,true);
        }
        if(!q.isEmpty())e.full(list,"Search Library for “"+s.trim()+"”",()->{
            dialog.dismiss();CreativeHub hub=new CreativeHub(e,"All");hub.show();hub.query.setText(s.trim());
        },ACTIVE);
    }
}
