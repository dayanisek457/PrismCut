package studio.prismcut;
import android.app.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import static studio.prismcut.Editor.*;

/** Only public CC0 previews. The API token is never attached to a media URL. */
final class Freesound {
    static final String NAME="Freesound";
    static final String[] types={"All","Effects","Music","Loops"};
    static final String[] filters={"","-tag:music","tag:music","tag:loop"};
    static final String[] lengths={"Any length","Up to 5s","5–30s","30s or more"};
    static final String[] durations={"","duration:[0 TO 5]","duration:[5 TO 30]","duration:[30 TO *]"};
    final Editor e;
    Runnable onInsert=()->{};
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    AlertDialog dialog;
    LinearLayout list,bar;
    EditText query;
    ScrollView scroll;
    int type,length;
    volatile int generation;
    Freesound(Editor editor){e=editor;}
    static String url(String query,int type,int length,int page)throws IOException{
        String filter="license:\"Creative Commons 0\"";
        if(type>0)filter+=" "+filters[type];
        if(length>0)filter+=" "+durations[length];
        return "https://freesound.org/apiv2/search/?query="+URLEncoder.encode(query,"UTF-8")+
            "&filter="+URLEncoder.encode(filter,"UTF-8")+"&page_size=20&page="+page+
            "&fields=id,name,username,duration,license,previews,url";
    }
    record Sound(String title,String creator,String url,String source,double seconds){}
    static Sound parse(JSONObject item){
        String license=item.optString("license","");
        if(!license.equalsIgnoreCase("Creative Commons 0")&&!license.matches("https?://creativecommons[.]org/publicdomain/zero/1[.]0/?"))return null;
        String url=Stock.first(item.optJSONObject("previews"),"preview-hq-mp3","preview-lq-mp3");
        if(!(url.startsWith("https://cdn.freesound.org/")||url.startsWith("https://freesound.org/")))return null;
        return new Sound(item.optString("name","Untitled"),item.optString("username","Unknown"),url,
            item.optString("url",""),item.optDouble("duration",0));
    }
    void show(){
        e.pause();LinearLayout body=e.box(false,BG);
        LinearLayout head=e.row(body);
        e.button(head,"‹",()->dialog.dismiss(),BUTTON,0).setContentDescription("Back");
        e.add(head,e.label(NAME,20,TEXT),0,48,1);
        e.button(head,"API key",this::connect,BUTTON,0);
        LinearLayout search=e.row(body);
        query=new EditText(e);query.setHint("Search sounds and music");query.setHintTextColor(MUTED);
        query.setTextColor(TEXT);query.setTextSize(15);query.setSingleLine();query.setImeOptions(3);
        query.setOnEditorActionListener((v,a,event)->{if(a!=3)return false;search(1);return true;});
        e.add(search,query,0,50,1);e.button(search,"Search",()->search(1),ACTIVE,0);
        bar=e.row(body);controls();
        list=e.box(false,BG);scroll=new ScrollView(e);scroll.addView(list);e.add(body,scroll,-1,0,1);
        dialog=new AlertDialog.Builder(e).setView(body).create();
        dialog.setOnDismissListener(d->{generation++;worker.shutdownNow();});
        dialog.show();android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        dialog.getWindow().setLayout(Math.min(e.dp(620),m.widthPixels),(int)(m.heightPixels*.87));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        start();
    }
    void start(){
        e.hint(list,"CC0 results only. Preview a track or add its MP3 preview at the playhead. Tap the creator to check the source.");
        if(!Stock.prefs(e,NAME).contains("secret"))e.full(list,"Connect Freesound",this::connect,ACTIVE);
        LinearLayout topics=e.row(list);
        for(String topic:new String[]{"Whoosh","Rain","Piano"})e.button(topics,topic,()->{query.setText(topic);search(1);},PANEL,1);
    }
    void controls(){
        bar.removeAllViews();
        e.button(bar,types[type]+" ▾",()->e.type.pick("Category",types,i->{type=i;controls();search(1);}),BUTTON,1);
        e.button(bar,lengths[length]+" ▾",()->e.type.pick("Duration",lengths,i->{length=i;controls();search(1);}),BUTTON,1);
    }
    void connect(){Stock.key(e,NAME,()->search(1));}
    void search(int page){
        int id=++generation;
        list.removeAllViews();scroll.scrollTo(0,0);
        String q=query.getText().toString().trim();
        if(q.isEmpty()){start();return;}
        e.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        if(!Stock.prefs(e,NAME).contains("secret")){e.full(list,"Connect Freesound",this::connect,ACTIVE);return;}
        e.hint(list,"Searching Freesound…");
        int kind=type,len=length;
        worker.execute(()->{
            if(id!=generation)return;
            try{
                String secret=AgentKey.read(Stock.prefs(e,NAME),"PrismCut."+NAME);
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                Stock.fetch(url(q,kind,len,page),"Token "+Stock.normalize(secret),data,2000000,new AtomicBoolean(),n->{});
                JSONObject result=new JSONObject(data.toString("UTF-8"));
                JSONArray items=result.getJSONArray("results");
                List<Sound> sounds=new ArrayList<>();
                for(int n=0;n<items.length();n++){
                    JSONObject o=items.optJSONObject(n);if(o==null)continue;
                    Sound s=parse(o);if(s!=null)sounds.add(s);
                }
                boolean more=!result.isNull("next");
                e.ui.post(()->{
                    if(id!=generation||e.isDestroyed())return;
                    list.removeAllViews();
                    if(sounds.isEmpty())e.hint(list,"No CC0 previews on this page. Try another term or duration.");
                    for(Sound s:sounds)card(s);
                    LinearLayout nav=e.row(list);
                    if(page>1)e.button(nav,"Previous",()->search(page-1),BUTTON,1);
                    if(more)e.button(nav,"Next  ›",()->search(page+1),BUTTON,1);
                });
            }catch(Exception ex){e.ui.post(()->{
                if(id!=generation||e.isDestroyed())return;
                list.removeAllViews();e.hint(list,Stock.error(ex,NAME));e.full(list,"Retry",()->search(page),ACTIVE);
            });}
        });
    }
    void card(Sound s){
        LinearLayout row=e.row(list);row.setGravity(Gravity.CENTER_VERTICAL);
        e.button(row,"▶",()->new StreamPreview(e,s.title,s.url,s.url,false,()->add(s)),ACTIVE,0).setContentDescription("Preview "+s.title);
        LinearLayout info=e.box(false,PANEL);e.add(row,info,0,62,1);
        e.add(info,e.label(s.title,14,TEXT),-1,31,0);
        e.add(info,e.label(String.format(Locale.ROOT,"%.1fs · CC0 · %s ↗",s.seconds,s.creator),12,MUTED),-1,26,0);
        info.setOnClickListener(v->Stock.link(e,s.source));
        e.button(row,"＋",()->add(s),BUTTON,0).setContentDescription("Add MP3 preview at playhead");
    }
    void add(Sound s){
        if(e.p.current()==null){e.toast("Add a video or photo first");return;}
        if(!LocalTools.editable(e,Tracks.AUDIO))return;
        long at=e.p.cursor;onInsert.run();dialog.dismiss();
        e.pro.run("Adding Freesound MP3 preview",(stop,progress)->{
            File f=File.createTempFile("freesound",".mp3",e.getFilesDir());
            try{
                try(OutputStream out=new FileOutputStream(f)){Stock.fetch(s.url,null,out,32000000,stop,progress);}
                Project.Clip c=e.read(Uri.fromFile(f),true);c.mime="audio/mpeg";c.name=s.title+" · "+s.creator+" · CC0";
                if(stop.get()){f.delete();return null;}
                return ()->e.insertAudio(c,at);
            }catch(Exception ex){f.delete();throw new IOException("Unable to add this preview. Check storage and the 32 MB limit.");}
        });
    }
}
