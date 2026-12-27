package studio.prismcut;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import org.json.*;
import static android.view.ViewGroup.LayoutParams.*;
import static studio.prismcut.Editor.*;

final class Stock {
    static final String[] names={"Pexels","Pixabay"}, shapes={"Any shape","Landscape","Portrait","Square"};
    static final String[] lengths={"Any length","Under 15s","15–60s","Over 60s"};
    final Editor e;
    final ExecutorService pool=Executors.newFixedThreadPool(3);
    LinearLayout list,filters;
    AlertDialog dialog;
    EditText query;
    ScrollView scroll;
    int provider,shape,length,page=1;
    volatile int generation;
    boolean video,overlay;
    String last="";
    Stock(Editor editor,boolean layer){e=editor;overlay=layer;provider=e.prefs.getInt("stockProvider",0);}
    static SharedPreferences prefs(Editor e,String name){return e.getSharedPreferences("stock."+name,0);}
    static void link(Editor e,String url){
        if(!trusted(url))return;
        try{e.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ex){e.toast("No browser available");}
    }
    static void key(Editor e,String name,Runnable done){
        SharedPreferences p=prefs(e,name);
        String alias="PrismCut."+name;
        EditText field=new EditText(e);field.setSingleLine();field.setInputType(129);
        field.setHint(p.contains("secret")?"Replace saved key":"Paste API key");
        AlertDialog.Builder b=new AlertDialog.Builder(e).setTitle(name+" API key").setView(field)
            .setNeutralButton("Get key",(d,i)->link(e,name.equals(names[0])?"https://www.pexels.com/api/":"https://pixabay.com/api/docs/"))
            .setPositiveButton("Save",(d,i)->{
                String value=field.getText().toString().trim();if(value.isEmpty())return;
                try{AgentKey.save(p,value,alias);done.run();}catch(Exception ex){e.toast("Could not save key");}
            });
        if(p.contains("secret"))b.setNegativeButton("Forget",(d,i)->{AgentKey.forget(p,alias);done.run();});
        b.show();
    }
    void show(){
        e.pause();
        LinearLayout shell=e.box(false,BG);
        LinearLayout bar=e.row(shell);
        query=new EditText(e);query.setHint("Search stock");query.setHintTextColor(0xff929baa);query.setSingleLine();query.setTextColor(TEXT);
        query.setImeOptions(3);query.setOnEditorActionListener((v,a,event)->{if(a!=3)return false;search(1);return true;});
        e.add(bar,query,0,50,1);e.button(bar,"Search",()->search(1),ACTIVE,0);
        filters=e.row(shell);controls();
        list=e.box(false,BG);scroll=new ScrollView(e);scroll.addView(list);e.add(shell,scroll,MATCH_PARENT,0,1);
        dialog=new AlertDialog.Builder(e).setView(shell).create();
        dialog.setOnDismissListener(d->{generation++;pool.shutdownNow();});
        dialog.show();android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        dialog.getWindow().setLayout(Math.min(e.dp(620),(int)(m.widthPixels*.97)),(int)(m.heightPixels*.87));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        e.hint(list,"Enter a topic, then tap a result to choose where to insert it.");
        e.full(list,"Manage API keys",()->e.type.pick("Service",names,i->key(e,names[i],()->{})),BUTTON);
    }
    void chip(String text,Runnable run){
        TextView v=e.button(filters,text,run,BUTTON,1);v.setPadding(0,0,0,0);v.setTextSize(12);
    }
    void controls(){
        filters.removeAllViews();
        chip(names[provider],()->{provider=1-provider;e.prefs.edit().putInt("stockProvider",provider).apply();refresh();});
        chip(video?"Videos":"Photos",()->{video=!video;refresh();});
        chip(shapes[shape],()->e.type.pick("Orientation",shapes,i->{shape=i;refresh();}));
        if(video)chip(lengths[length],()->e.type.pick("Duration",lengths,i->{length=i;refresh();}));
    }
    void refresh(){controls();search(1);}
    static boolean trusted(String url){
        try{
            URL u=new URL(url);String h=u.getHost();
            return u.getProtocol().equals("https")&&u.getUserInfo()==null&&u.getPort()==-1&&
                (h.equals("pexels.com")||h.endsWith(".pexels.com")||h.equals("pixabay.com")||h.endsWith(".pixabay.com"));
        }catch(Exception x){return false;}
    }
    static void fetch(String url,String token,OutputStream out,int limit,AtomicBoolean stop,IntConsumer progress)throws Exception{
        fetch(url,token,out,limit,stop,progress,3);
    }
    static void fetch(String url,String token,OutputStream out,int limit,AtomicBoolean stop,IntConsumer progress,int redirects)throws Exception{
        if(!trusted(url)||stop.get())throw new IOException();
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);
        if(token!=null)c.setRequestProperty("Authorization",token);
        try{
            int code=c.getResponseCode();
            if((code==301||code==302||code==307||code==308)&&redirects>0&&token==null&&!url.contains("&key=")){
                String location=c.getHeaderField("Location");
                if(location==null)throw new IOException();
                fetch(new URL(c.getURL(),location).toString(),null,out,limit,stop,progress,redirects-1);
                return;
            }
            if(code!=200)throw new IOException("HTTP "+code);
            long size=c.getContentLengthLong(),n=0;
            if(size>limit)throw new IOException("Too large");
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[65536];int old=-1;
                for(int r;(r=in.read(buf))!=-1;){
                    if(stop.get()||Thread.currentThread().isInterrupted()||(n+=r)>limit)throw new IOException();
                    out.write(buf,0,r);
                    if(size>0&&n*100/size!=old)progress.accept(old=(int)(n*100/size));
                }
            }
            if(n==0||size>0&&n!=size)throw new IOException();
        }finally{c.disconnect();}
    }
    static class Hit{
        String src,thumb,author,link;int width,height,seconds;
        Hit(JSONObject o,boolean px,boolean video)throws Exception{
            seconds=o.optInt("duration");width=o.optInt("width",o.optInt("imageWidth"));height=o.optInt("height",o.optInt("imageHeight"));
            link=o.getString(px?"url":"pageURL");
            author=px?(video?o.getJSONObject("user").getString("name"):o.getString("photographer")):o.getString("user");
            if(px&&video){
                thumb=o.getString("image");JSONArray files=o.getJSONArray("video_files");int best=Integer.MAX_VALUE;
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.getJSONObject(i);
                    if(!"video/mp4".equals(f.optString("file_type")))continue;
                    int d=Math.abs(1920-Math.max(f.optInt("width"),f.optInt("height")));
                    if(d<best){best=d;src=f.getString("link");width=f.optInt("width");height=f.optInt("height");}
                }
            }else if(px){
                JSONObject s=o.getJSONObject("src");thumb=s.getString("small");src=s.getString("large2x");
            }else if(video){
                JSONObject sizes=o.getJSONObject("videos");
                for(String k:new String[]{"medium","small","large","tiny"}){
                    JSONObject f=sizes.optJSONObject(k);if(f==null||f.optString("url").isEmpty())continue;
                    src=f.getString("url");thumb=sizes.optJSONObject("tiny")!=null?sizes.getJSONObject("tiny").optString("thumbnail"):f.optString("thumbnail");
                    width=f.getInt("width");height=f.getInt("height");break;
                }
            }else{thumb=o.getString("previewURL");src=o.getString("largeImageURL");}
        }
        boolean matches(int shape,int length){
            return trusted(src)&&(shape==0||shape==(width>height?1:width<height?2:3))&&
                (length==0||length==(seconds<15?1:seconds<=60?2:3));
        }
    }
    JSONObject results(String name,String url)throws Exception{
        File dir=new File(e.getCacheDir(),"stock");dir.mkdirs();
        File file=new File(dir,UUID.nameUUIDFromBytes(url.getBytes("UTF-8"))+".json");
        File[] cache=dir.listFiles();
        if(cache!=null)for(File f:cache)if(System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
        if(file.isFile())return new JSONObject(new String(java.nio.file.Files.readAllBytes(file.toPath()),"UTF-8"));
        String secret=AgentKey.read(prefs(e,name),"PrismCut."+name);
        boolean px=name.equals(names[0]);ByteArrayOutputStream data=new ByteArrayOutputStream();
        fetch(px?url:url+"&key="+Uri.encode(secret),px?secret:null,data,4000000,new AtomicBoolean(),n->{});
        JSONObject result=new JSONObject(data.toString("UTF-8"));
        File temp=File.createTempFile("query",".tmp",dir);
        try{java.nio.file.Files.write(temp.toPath(),data.toByteArray());temp.renameTo(file);}finally{temp.delete();}
        return result;
    }
    void search(int number){
        int id=++generation;list.removeAllViews();scroll.scrollTo(0,0);
        String q=query.getText().toString().trim(),name=names[provider];
        if(q.isEmpty()){e.hint(list,"Enter a search term");return;}
        android.view.inputmethod.InputMethodManager keyboard=e.getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(query.getWindowToken(),0);
        if(!prefs(e,name).contains("secret")){e.full(list,"Connect "+name,()->key(e,name,()->search(1)),ACTIVE);return;}
        page=q.equals(last)?number:1;last=q;
        boolean px=provider==0,v=video;
        int orientation=shape,duration=v?length:0,p=page;
        String url=(px?"https://api.pexels.com/"+(v?"videos/search":"v1/search")+"?query=":
            "https://pixabay.com/api/"+(v?"videos/":"")+"?safesearch=true&q=")+Uri.encode(q)+"&per_page=20&page="+p+
            (px&&orientation!=0?"&orientation="+shapes[orientation].toLowerCase(Locale.ROOT):
            !px&&!v&&(orientation==1||orientation==2)?"&orientation="+(orientation==1?"horizontal":"vertical"):"");
        e.hint(list,"Searching "+name+"…");
        pool.execute(()->{
            try{
                JSONObject o=results(name,url);JSONArray hits=o.getJSONArray(px?(v?"videos":"photos"):"hits");
                List<Hit> show=new ArrayList<>();
                for(int i=0;i<hits.length();i++)try{
                    Hit h=new Hit(hits.getJSONObject(i),px,v);if(h.matches(orientation,duration))show.add(h);
                }catch(Exception ignored){}
                boolean more=p*20<o.optInt(px?"total_results":"totalHits");
                e.ui.post(()->{
                    if(id!=generation||e.isDestroyed())return;list.removeAllViews();
                    if(show.isEmpty())e.hint(list,"No matches on this page. Try another page or widen filters.");
                    for(Hit h:show)card(h,id,name,v);
                    LinearLayout nav=e.row(list);
                    if(p>1)e.button(nav,"Previous",()->search(p-1),BUTTON,1);
                    if(more)e.button(nav,"Next  ›",()->search(p+1),BUTTON,1);
                });
            }catch(Exception ex){e.ui.post(()->{
                if(id!=generation||e.isDestroyed())return;list.removeAllViews();
                e.hint(list,"Search failed. Check your connection, API key and quota.");
                e.full(list,"Manage "+name,()->key(e,name,()->search(1)),BUTTON);
            });}
        });
    }
    void card(Hit h,int id,String name,boolean v){
        LinearLayout row=e.row(list);ImageView img=new ImageView(e);img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        e.add(row,img,94,68,0);
        TextView info=e.label(name+"  ·  "+h.author+"\n"+(v?h.seconds+"s  ·  ":"")+h.width+" × "+h.height,13,TEXT);
        info.setSingleLine(false);e.add(row,info,0,68,1);
        row.setOnClickListener(x->{
            boolean layers=e.p.current()!=null&&e.p.total()-e.p.cursor>=80;
            e.type.pick(name+"  ·  "+h.author,layers?new String[]{overlay?"Overlay":"Insert at playhead",overlay?"Insert at playhead":"Overlay","View source"}:
                new String[]{"Insert at playhead","View source"},i->{
                    if(i==(layers?2:1)){link(e,h.link);return;}
                    dialog.dismiss();download(h,name,v,layers&&(i==0?overlay:!overlay));
                });
        });
        pool.execute(()->{
            if(id!=generation)return;
            try{
                ByteArrayOutputStream b=new ByteArrayOutputStream();fetch(h.thumb,null,b,4000000,new AtomicBoolean(),n->{});
                byte[] bytes=b.toByteArray();BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);opts.inJustDecodeBounds=false;opts.inSampleSize=1;
                while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>480)opts.inSampleSize*=2;
                Bitmap bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                e.ui.post(()->{if(id==generation)img.setImageBitmap(bmp);});
            }catch(Exception ignored){}
        });
    }
    void download(Hit h,String name,boolean v,boolean layer){
        e.pro.run("Downloading from "+name,(stop,progress)->{
            File f=File.createTempFile("stock",v?".mp4":".jpg",e.getFilesDir());
            try{
                try(OutputStream out=new FileOutputStream(f)){fetch(h.src,null,out,512*1024*1024,stop,progress);}
                if(!v){BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                    BitmapFactory.decodeFile(f.getPath(),opt);if(opt.outWidth<=0)throw new IOException();}
                Project.Clip c=e.read(Uri.fromFile(f),false);c.name=name+" · "+h.author;
                if(stop.get()){f.delete();return null;}
                return ()->e.acceptMedia(c,layer);
            }catch(Exception x){f.delete();throw new IOException("Check connection, free storage and 512 MB clip limit.");}
        });
    }
}
