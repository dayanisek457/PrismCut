package studio.prismcut;

import android.app.AlertDialog;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import static studio.prismcut.Editor.*;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** Catalog queries stay local. Visible family names request small subsets. Only selections fetch full fonts. */
final class FontShelf {
    record Family(String name,String group,String tags,int rank,int weight) {
        boolean matches(String query){
            for(String term:query.toLowerCase(Locale.ROOT).trim().split("\\s+"))
                if(!tags.contains(term))return false;
            return true;
        }
    }
    static List<Family> parse(String json)throws Exception{
        JSONArray a=new JSONObject(json).getJSONArray("familyMetadataList");
        ArrayList<Family> out=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            JSONObject f=a.getJSONObject(i);
            String n=f.getString("family"),g=f.getString("category");
            if(!f.optBoolean("isOpenSource",true)||n.contains("/")||n.contains("\\"))continue;
            int weight=400,best=10000;
            for(Iterator<String> it=f.getJSONObject("fonts").keys();it.hasNext();){
                String k=it.next();if(!k.matches("[1-9][0-9]{1,2}"))continue;
                int w=Integer.parseInt(k);
                if(Math.abs(w-400)<best){weight=w;best=Math.abs(w-400);}
            }
            if(best==10000)continue;
            String tags=n+" "+g+" "+f.optString("classifications")+" "+f.optString("subsets")+" "+f.optString("designers");
            out.add(new Family(n,g,tags.toLowerCase(Locale.ROOT),f.optInt("popularity",99999),weight));
        }
        if(out.isEmpty())throw new IOException();
        out.sort(Comparator.comparingInt(Family::rank));return out;
    }
    static byte[] fetch(String url,int limit)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setRequestProperty("User-Agent","PrismCut/0.25");c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(8000);c.setReadTimeout(15000);
        try{
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] b=new byte[16384];
                for(int n;(n=in.read(b))!=-1;){if(data.size()+n>limit)throw new IOException();data.write(b,0,n);}
                return data.toByteArray();
            }
        }finally{c.disconnect();}
    }
    static String source(String css)throws IOException{
        Matcher m=Pattern.compile("url\\((https://fonts[.]gstatic[.]com/(?:s/[a-zA-Z0-9_./-]+[.]ttf|l/font[?]kit=[a-zA-Z0-9_&=%.~-]+))\\)").matcher(css);
        if(!m.find())throw new IOException();return m.group(1);
    }
    final Editor e;
    final Title title;
    final File dir;
    final ArrayList<Family> results=new ArrayList<>();
    List<Family> all=Collections.emptyList();
    String group="All";
    EditText query;
    TextView sample,status,apply;
    AlertDialog dialog;
    File ready;
    volatile int request;
    FontShelf(Editor e,Title t){this.e=e;title=t;dir=new File(e.getFilesDir(),"GoogleFonts");}
    File file(Family f){return new File(dir,f.name+".ttf");}
    // Keep name-only subsets out of the user's saved full fonts.
    final java.util.concurrent.ExecutorService workers=java.util.concurrent.Executors.newFixedThreadPool(3);
    final android.util.LruCache<String,Typeface> faces=new android.util.LruCache<>(48);
    final Set<String> loading=new HashSet<>();
    ListView list;
    final Runnable populate=()->{
        if(dialog==null||!dialog.isShowing())return;
        for(int i=0;i<list.getChildCount();i++){
            Object tag=list.getChildAt(i).getTag();
            if(tag instanceof Family f&&faces.get(f.name)==null&&loading.add(f.name)){
                workers.execute(()->loadName(f));
            }
        }
    };
    static String css(Family f)throws IOException{
        return "https://fonts.googleapis.com/css2?family="+URLEncoder.encode(f.name,"UTF-8")+(f.weight==400?"":":wght@"+f.weight);
    }
    void loadName(Family f){
        File tmp=null;
        try{
            File full=file(f),cache=new File(e.getCacheDir(),"typeSamples");
            cache.mkdirs();
            File target=full.isFile()?full:new File(cache,f.name+".ttf");
            if(!target.isFile()){
                String url=css(f)+"&text="+URLEncoder.encode(f.name,"UTF-8");
                String src=source(new String(fetch(url,262144),"UTF-8"));
                tmp=File.createTempFile("face",".part",cache);
                java.nio.file.Files.write(tmp.toPath(),fetch(src,524288));
                if(new Typeface.Builder(tmp).build()==null||!tmp.renameTo(target))throw new IOException();
                File[] files=cache.listFiles((d,n)->n.endsWith(".ttf"));
                if(files!=null&&files.length>180){
                    Arrays.sort(files,Comparator.comparingLong(File::lastModified));
                    for(int i=0;i<files.length-150;i++)files[i].delete();
                }
            }
            Typeface face=new Typeface.Builder(target).build();
            if(face!=null)faces.put(f.name,face);
        }catch(Exception ignored){
            // The plain name remains searchable if the network is unavailable.
        }finally{
            if(tmp!=null)tmp.delete();
            e.ui.post(()->{
                loading.remove(f.name);
                if(!dialog.isShowing())return;
                for(int n=0;n<list.getChildCount();n++){
                    View row=list.getChildAt(n);
                    if(row.getTag()==f)bind((LinearLayout)row,f,true);
                }
            });
        }
    }
    void bind(LinearLayout row,Family f,boolean done){
        Typeface face=faces.get(f.name);
        TextView name=(TextView)row.getChildAt(0),info=(TextView)row.getChildAt(1);
        row.setTag(f);name.setTypeface(face==null?Typeface.DEFAULT:face);name.setText(f.name);
        info.setText(file(f).isFile()?"Saved":face==null?(done?"Tap to load":"…"):f.group);
    }
    final BaseAdapter adapter=new BaseAdapter(){
        public int getCount(){return results.size();}
        public Family getItem(int i){return results.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View recycled,ViewGroup parent){
            Family f=getItem(i);
            LinearLayout row=(LinearLayout)recycled;
            if(row==null){
                row=e.box(true,PANEL);
                TextView name=e.label("",23,TEXT);
                name.setAutoSizeTextTypeUniformWithConfiguration(13,23,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                e.add(row,name,0,58,1);e.add(row,e.label("",11,MUTED),94,58,0);
            }
            bind(row,f,false);
            e.ui.removeCallbacks(populate);e.ui.postDelayed(populate,120);
            return row;
        }
    };
    void filter(){
        results.clear();
        String q=query.getText().toString();
        for(Family f:all)if((group.equals("All")||group.equals(f.group)||group.equals("Saved")&&file(f).isFile())&&f.matches(q))results.add(f);
        adapter.notifyDataSetChanged();
        if(ready==null&&!all.isEmpty())status.setText(results.size()+" families  ·  Tap to download & preview");
    }
    void show(){
        LinearLayout l=e.box(false,PANEL);
        query=new EditText(e);query.setHint("Google Fonts · name, style or script");query.setSingleLine();query.setTextColor(TEXT);query.setHintTextColor(MUTED);
        e.add(l,query,MATCH_PARENT,50,0);
        HorizontalScrollView bar=new HorizontalScrollView(e);LinearLayout chips=e.box(true,PANEL);bar.addView(chips);e.add(l,bar,MATCH_PARENT,44,0);
        for(String g:new String[]{"All","Saved","Sans Serif","Serif","Display","Handwriting","Monospace"}){
            TextView v=e.btn(chips,g,()->{});v.setTextColor(g.equals(group)?ACCENT:TEXT);
            v.setOnClickListener(x->{group=g;for(int i=0;i<chips.getChildCount();i++)((TextView)chips.getChildAt(i)).setTextColor(TEXT);v.setTextColor(ACCENT);filter();});
        }
        sample=e.label(title.text,26,TEXT);sample.setGravity(Gravity.CENTER);e.add(l,sample,MATCH_PARENT,56,0);
        status=e.label("Loading Google Fonts…",12,MUTED);e.add(l,status,MATCH_PARENT,30,0);
        list=new ListView(e);list.setAdapter(adapter);e.add(l,list,MATCH_PARENT,0,1);
        list.setOnItemClickListener((p,v,i,id)->{query.clearFocus();
            e.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
            preview(results.get(i));});
        LinearLayout row=e.row(l);
        e.button(row,"Close",()->dialog.dismiss(),BUTTON,1);
        apply=e.button(row,"Apply",()->{
            if(ready!=null&&title==e.type.current()){
                e.type.amend(()->{title.file=ready.getAbsolutePath();title.bold=title.italic=false;});dialog.dismiss();
            }
        },ACCENT,1);apply.setEnabled(false);apply.setAlpha(.4f);
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter();}
            public void afterTextChanged(Editable s){}
        });
        dialog=new AlertDialog.Builder(e).setView(l).show();
        dialog.getWindow().setLayout(Math.min(e.dp(590),(int)(e.getResources().getDisplayMetrics().widthPixels*.96)),MATCH_PARENT);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.setOnDismissListener(d->{request++;e.ui.removeCallbacks(populate);workers.shutdownNow();});
        e.io.execute(this::catalog);
    }
    void publish(List<Family> list){
        e.ui.post(()->{if(dialog.isShowing()){all=list;filter();}});
    }
    void catalog(){
        dir.mkdirs();File cache=new File(dir,"index.json");boolean cached=false;
        try{
            publish(parse(new String(java.nio.file.Files.readAllBytes(cache.toPath()),"UTF-8")));cached=true;
            if(System.currentTimeMillis()-cache.lastModified()<86400000L)return;
        }catch(Exception ignored){}
        try{
            byte[] data=fetch("https://fonts.google.com/metadata/fonts",8388608);
            publish(parse(new String(data,"UTF-8")));
            File tmp=new File(dir,"index.tmp");java.nio.file.Files.write(tmp.toPath(),data);tmp.renameTo(cache);
        }catch(Exception ex){
            if(!cached)e.ui.post(()->{status.setText("Catalog unavailable · Tap to retry");status.setOnClickListener(v->{
                status.setOnClickListener(null);status.setText("Loading…");e.io.execute(this::catalog);
            });});
        }
    }
    void preview(Family f){
        int id=++request;ready=null;apply.setEnabled(false);apply.setAlpha(.4f);
        status.setText("Loading "+f.name+"…");
        e.io.execute(()->{
            if(id!=request)return;
            File dest=file(f),tmp=new File(dir,"preview.tmp");
            try{
                if(!dest.isFile()){
                    String url=css(f);
                    String src=source(new String(fetch(url,262144),"UTF-8"));
                    java.nio.file.Files.write(tmp.toPath(),fetch(src,24*1024*1024));
                    if(new Typeface.Builder(tmp).build()==null)throw new IOException();
                    if(!tmp.renameTo(dest))throw new IOException();
                }
                Typeface face=Typeface.createFromFile(dest);
                e.ui.post(()->{
                    if(id!=request||!dialog.isShowing())return;
                    faces.put(f.name,face);ready=dest;sample.setTypeface(face);status.setText(f.name+"  ·  Saved offline");
                    apply.setEnabled(true);apply.setAlpha(1);adapter.notifyDataSetChanged();
                });
            }catch(Exception ex){
                tmp.delete();e.ui.post(()->{if(request==id)status.setText("Unavailable · Try another family or retry");});
            }
        });
    }
}
