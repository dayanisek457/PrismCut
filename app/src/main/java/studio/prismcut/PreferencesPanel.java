package studio.prismcut;
import android.app.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import static android.view.ViewGroup.LayoutParams.*;
import static studio.prismcut.Editor.*;

/** A single settings surface with explicit device and project scopes. */
final class PreferencesPanel {
    final Editor e;
    final LinearLayout list;
    final ScrollView scroll;
    final TextView title,back,done;
    final AlertDialog dialog;
    int page;
    final String[] names={"Settings","Timeline","Preview & color","Gemini","Canvas & export","Audio & captions","Tracks & layers","Help","Editing defaults","Stock media & sounds"};
    PreferencesPanel(Editor e){
        this.e=e;
        LinearLayout shell=e.box(false,BG);
        LinearLayout bar=e.row(shell);
        back=e.button(bar,"‹ Back",()->display(0),ACTIVE,0);
        title=e.label("Settings",17,TEXT);e.add(bar,title,0,48,1);
        title.setGravity(Gravity.CENTER_VERTICAL);title.setTextSize(e.phone()?16:18);
        done=e.button(bar,"Done",this::close,ACTIVE,0);
        list=e.box(false,BG);list.setPadding(e.dp(12),0,e.dp(12),e.dp(12));
        scroll=new ScrollView(e);scroll.addView(list);e.add(shell,scroll,MATCH_PARENT,0,1);
        dialog=new AlertDialog.Builder(e).setView(shell).create();
        dialog.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK||page==0)return false;
            if(event.getAction()==KeyEvent.ACTION_UP)display(0);return true;
        });
    }
    void close(){dialog.dismiss();}
    void show(){
        e.pause();display(0);dialog.show();
        dialog.getWindow().setLayout(Math.min(e.dp(490),(int)(e.getResources().getDisplayMetrics().widthPixels*.95)),Math.min(e.dp(660),(int)(e.getResources().getDisplayMetrics().heightPixels*.83)));
    }
    void line(String label,String value,Runnable run){
        LinearLayout row=e.row(list);row.setBackground(e.workspace.surface(PANEL));
        e.add(row,e.label(label,15,TEXT),0,e.phone()?44:52,1);
        TextView detail=e.label(value+"  ›",13,ACCENT);
        detail.setMaxWidth(Math.min(e.dp(210),(int)(e.getResources().getDisplayMetrics().widthPixels*.42)));
        e.add(row,detail,WRAP_CONTENT,e.phone()?44:52,0);
        row.setOnClickListener(v->run.run());row.setFocusable(true);
        e.add(list,new View(e),MATCH_PARENT,1,0);
    }
    void group(int id,String info){line(names[id],info,()->display(id));}
    void toggle(String name,boolean value,Runnable action){
        Switch sw=new Switch(e);sw.setText(name);sw.setTextSize(e.phone()?13:14);sw.setTextColor(TEXT);sw.setChecked(value);
        sw.setPadding(e.dp(9),0,e.dp(9),0);sw.setBackgroundColor(PANEL);e.add(list,sw,MATCH_PARENT,e.phone()?44:52,0);
        sw.setOnCheckedChangeListener((b,x)->{action.run();display(page);});
    }
    void pref(String label,String key,boolean fallback,Runnable action){
        boolean on=e.prefs.getBoolean(key,fallback);
        toggle(label,on,()->{e.prefs.edit().putBoolean(key,!on).apply();action.run();});
    }
    void choice(String label,String[] values,int index,IntConsumer apply){
        int selected=Math.min(values.length-1,Math.max(0,index));
        line(label,values[selected],()->new AlertDialog.Builder(e).setTitle(label)
            .setSingleChoiceItems(values,selected,(d,k)->{d.dismiss();apply.accept(k);display(page);}).show());
    }
    void destination(int target,int tab){
        if(e.p.current()==null){new AlertDialog.Builder(e).setTitle("Add a clip first").setMessage("This tool works on media in your timeline.").setNegativeButton("Back",null).setPositiveButton("Add media",(d,i)->{close();e.sources();}).show();return;}
        if(target==8&&(e.p.current().still()||e.p.hdr)){e.toast("Select an SDR video for proxy preview");return;}
        close();e.showInspector=e.poolOpen=e.studioTools=e.expanded=false;
        e.panels[target]=tab;
        if(target==7){e.type.captions=true;e.type.tab=0;}
        if(target==8)e.pro.open(3);else e.gotoPage(target);
    }
    void project(Runnable r){e.snapshot();r.run();e.applyEdit();}
    void display(int id){
        for(TextView v:new TextView[]{back,done}){
            v.setBackground(e.workspace.surface(ACTIVE));v.setTextColor(e.workspace.accent());
        }
        int previous=page==id?scroll.getScrollY():0;
        page=id;title.setText(names[id]);back.setVisibility(id==0?View.GONE:View.VISIBLE);
        list.removeAllViews();scroll.post(()->scroll.scrollTo(0,previous));
        Project p=e.p;
        if(id==0){
            e.workspace.settings(list,()->{display(0);e.workspace.enter(list);});
            e.header(list,"ON THIS DEVICE");
            group(1,"Gestures");group(8,"Text & transitions");group(2,"Playback");group(3,"Model & key");group(9,"API keys");
            e.header(list,"CURRENT PROJECT");
            group(4,p.resolution+"p");group(5,"Mix & text");group(6,"Locks");
            e.header(list,"SUPPORT");group(7,"Guide & logs");
        }else if(id==9){
            for(String provider:new String[]{"Pexels","Pixabay","GIPHY","Freesound"})line(provider,Stock.prefs(e,provider).contains("secret")?"Saved":"Connect",
                ()->Stock.key(e,provider,()->display(9)));
            e.hint(list,"Keys are encrypted on this device. Searches go to the selected service. Downloaded clips stay available offline.");
        }else if(id==1){
            pref("Snap to cuts and markers","snap",false,()->e.pro.snap=e.prefs.getBoolean("snap",false));
            pref("Momentum when panning","inertia",true,()->e.timeline.inertia.forceFinished(true));
            pref("Animate menus","uiMotion",true,()->{});
            pref("Haptic feedback","vibrate",true,()->{});
            choice("Double tap zoom",new String[]{"2×","4×","8×"},e.prefs.getInt("magnify",1),k->e.prefs.edit().putInt("magnify",k).apply());
            pref("Show advanced sections by default","details",false,()->{e.sections.clear();e.inspector(false);});
        }else if(id==8){
            choice("Title template",Title.styles,e.prefs.getInt("template",0),k->e.prefs.edit().putInt("template",k).apply());
            choice("Title duration",new String[]{"1 s","2 s","3 s","5 s","10 s"},e.prefs.getInt("titleLength",2),k->e.prefs.edit().putInt("titleLength",k).apply());
            choice("Transition duration",new String[]{"150 ms","250 ms","350 ms","500 ms","1 s"},e.prefs.getInt("edgeLength",2),k->e.prefs.edit().putInt("edgeLength",k).apply());
            e.hint(list,"Used for new titles and transitions. Existing edits keep their timing.");
        }else if(id==2){
            pref("Use available proxies","useProxy",true,()->{e.preview();e.inspector(false);});
            pref("Manual grade preview","manualGrade",false,()->{if(e.uiPending)e.redraw.run();e.inspector(false);});
            choice("Color scope",new String[]{"Histogram","Waveform","RGB parade","Vectorscope"},e.scopeMode,k->{e.prefs.edit().putInt("scope",k).apply();e.scopeMode=k;e.inspector(false);});
            line("Proxy manager",p.current()==null?"Add video":p.current().still()||p.hdr?"SDR video only":"",()->destination(8,0));
        }else if(id==3){
            var prefs=e.getSharedPreferences("agent",0);
            e.hint(list,"Model · "+prefs.getString("model","Choose a model"));
            line("Model and API key",prefs.contains("secret")?"Saved":"Set up",()->{close();new Director(e).open(true);});
            choice("Max requests per run",Director.budgets,prefs.getInt("budget",4),k->prefs.edit().putInt("budget",k).apply());
            e.hint(list,"Google receives your instructions and tool data. Footage stays local. API usage may cost money.");
            if(prefs.contains("secret"))line("Forget saved key","",()->{AgentKey.forget(prefs);display(3);});
        }else if(id==4){
            choice("Aspect ratio",AgentPlan.ratios.toArray(new String[0]),p.shape,k->project(()->p.shape=k));
            choice("Resolution",new String[]{"720p","1080p","4K"},p.resolution==720?0:p.resolution==1080?1:2,k->project(()->p.resolution=new int[]{720,1080,2160}[k]));
            choice("Frame rate limit",new String[]{"Auto","24","25","30","50","60"},Arrays.asList(0,24,25,30,50,60).indexOf(p.fps),k->project(()->p.fps=new int[]{0,24,25,30,50,60}[k]));
            choice("Video codec",new String[]{"H.264","H.265"},p.codec,k->project(()->{p.codec=k;if(k==0)p.hdr=p.monitor=p.patches=false;}));
            line("HDR and bitrate","",()->destination(3,1));
        }else if(id==5){
            toggle("Burn subtitles into video",p.burn,()->project(()->p.burn=!p.burn));
            toggle("One word at a time",p.wordMode,()->project(()->{p.wordMode=!p.wordMode;if(p.wordMode)p.caption.highlight=0;}));
            line("Mixer and routing","",()->destination(2,3));
            line("Offline speech","Models",()->{
                String[] packs=SpeechPacks.voices.clone();
                for(int i=0;i<packs.length;i++)packs[i]+=SpeechPacks.ready(e,i)?"  ✓":"  ↓ "+SpeechPacks.mb[i]+" MB";
                e.type.pick("Download for offline use",packs,i->SpeechPacks.ensure(e,i,()->e.toast(SpeechPacks.voices[i]+" ready")));
            });
            line("Caption style","",()->destination(7,0));
        }else if(id==6){
            toggle("Ripple unlocked tracks",p.tracks.ripple,()->project(()->p.tracks.ripple=!p.tracks.ripple));
            toggle("Show overlays",!p.hideLayers,()->project(()->p.hideLayers=!p.hideLayers));
            line("Track locks",p.tracks.locks.size()+" locked",()->{close();p.tracks.panel(e);});
        }else{
            e.hint(list,"Pinch or double tap to zoom. Flick to pan. Hold a main clip to trim or duplicate. In Layers, drag an overlay on its track. Tap the active workspace again to return to Edit.");
            line("Local diagnostics","0.29.0",()->{close();e.diagnostics();});
        }
    }
}
