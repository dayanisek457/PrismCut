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
    static final String[] names={"Pexels","Pixabay","GIPHY"}, shapes={"Any shape","Landscape","Portrait","Square"};
    static final String[] lengths={"Any length","Under 15s","15–60s","Over 60s"};
    final Editor e;
    Runnable onInsert=()->{};
    final ExecutorService pool=Executors.newFixedThreadPool(3);
    LinearLayout list,filters;
    AlertDialog dialog;
    EditText query;
    ScrollView scroll;
    int provider,shape,length,page=1;
    volatile int generation;
    boolean video,overlay;
    int destination=-1,imageType;
    static final String[] types={"Photos","Illustrations","Vectors","Videos"};
    static String pixabayType(int type){return new String[]{"photo","illustration","vector"}[type];}
    String last="";
    Stock(Editor editor,boolean layer){e=editor;overlay=layer;provider=e.prefs.getInt("stockProvider",0);}
    static SharedPreferences prefs(Editor e,String name){return e.getSharedPreferences("stock."+name,0);}
    static void link(Editor e,String url){
        if(!trusted(url))return;
        try{e.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ex){e.toast("No browser available");}
    }
    static String normalize(String value){
        return value.trim().replaceFirst("(?i)^authorization:\\s*","").replaceFirst("(?i)^(bearer|token)\\s+","").replaceAll("[\\s\\u200b\\ufeff]+","");
    }
    static String error(Exception ex,String service){
        String msg=String.valueOf(ex.getMessage());
        if(ex instanceof IllegalArgumentException)return "Stored key contains invalid characters. Paste the key again.";
        if(msg.equals("HTTP 401"))return service+" returned 401. Check the key and service access.";
        if(msg.equals("HTTP 403"))return service+" denied access (403). Check account access and network.";
        if(msg.equals("HTTP 429"))return service+" rate limit reached. Try later.";
        if(msg.startsWith("HTTP "))return service+" returned "+msg+". Try another search.";
        if(ex instanceof java.net.SocketTimeoutException)return "Connection timed out. Retry the search.";
        if(ex instanceof JSONException)return service+" returned an unexpected response.";
        if(ex instanceof java.security.GeneralSecurityException)return "Could not read the saved key. Save it again.";
        return "Cannot reach "+service+". Check your connection and retry.";
    }
    static void key(Editor e,String name,Runnable done){
        if(name.equals("Pexels")){Pexels.setup(e,done);return;}
        SharedPreferences p=prefs(e,name);
        String alias="PrismCut."+name;
        EditText field=new EditText(e);field.setSingleLine();field.setInputType(129);
        field.setHint(p.contains("secret")?"Replace saved key":"Paste API key");
        AlertDialog.Builder b=new AlertDialog.Builder(e).setTitle(name+" API key").setView(field)
            .setNeutralButton("Get key",(d,i)->link(e,name.equals("Freesound")?"https://freesound.org/apiv2/apply":name.equals("GIPHY")?"https://developers.giphy.com/dashboard/":"https://pixabay.com/api/docs/"))
            .setPositiveButton("Save",(d,i)->{
                String value=normalize(field.getText().toString());if(value.isEmpty())return;
                try{AgentKey.save(p,value,alias);done.run();}catch(Exception ex){e.toast("Could not save key");}
            });
        if(p.contains("secret"))b.setNegativeButton("Forget",(d,i)->{AgentKey.forget(p,alias);done.run();});
        b.show();
    }
    void show(){
        e.pause();
        LinearLayout shell=e.box(false,BG);
        LinearLayout bar=e.row(shell);
        e.button(bar,"‹",()->dialog.dismiss(),BUTTON,0).setContentDescription("Back");
        query=new EditText(e);query.setHint("Search stock");query.setHintTextColor(0xff929baa);query.setSingleLine();query.setTextColor(TEXT);
        query.setImeOptions(3);query.setOnEditorActionListener((v,a,event)->{if(a!=3)return false;search(1);return true;});
        e.add(bar,query,0,50,1);e.button(bar,"Search",()->search(1),ACTIVE,0);
        filters=e.row(shell);controls();
        list=e.box(false,BG);scroll=new ScrollView(e);scroll.addView(list);e.add(shell,scroll,MATCH_PARENT,0,1);
        dialog=new AlertDialog.Builder(e).setView(shell).create();
        dialog.setOnDismissListener(d->{generation++;pool.shutdownNow();});
        dialog.show();android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        dialog.getWindow().setLayout(Math.min(e.dp(920),(int)(m.widthPixels*.97)),(int)(m.heightPixels*.87));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        landing();
    }
    void landing(){
        if(provider==2)e.hint(list,"Powered by GIPHY · Linked GIFs require internet for playback and export. Use only material you have permission to publish.");
        else e.hint(list,"Choose a service and media type. Preview videos before adding them.");
        LinearLayout topics=e.row(list);
        for(String topic:new String[]{"Nature","Travel","City"})e.button(topics,topic,()->{query.setText(topic);search(1);},PANEL,1);
        e.full(list,"Manage API keys",()->e.type.pick("Service",names,i->key(e,names[i],()->{})),BUTTON);
    }
    void chip(String text,Runnable run){
        TextView v=e.button(filters,text,run,BUTTON,1);v.setPadding(0,0,0,0);v.setTextSize(12);
    }
    void controls(){
        filters.removeAllViews();
        chip(names[provider]+" ▾",()->e.type.pick("Stock library",new String[]{"Pexels","Pixabay","GIPHY · GIFs"},i->{
            if(provider==i)return;
            provider=i;imageType=0;video=false;shape=length=0;
            e.prefs.edit().putInt("stockProvider",provider).apply();
            generation++;controls();list.removeAllViews();landing();
        }));
        if(provider==2){
            chip("Powered by GIPHY",()->link(e,"https://giphy.com/"));return;
        }
        if(provider==1)chip(types[video?3:imageType]+" ▾",()->e.type.pick("Media type",types,i->{video=i==3;imageType=video?0:i;refresh();}));
        else
        chip(video?"Videos":"Photos",()->{video=!video;refresh();});
        chip(shapes[shape],()->e.type.pick("Orientation",shapes,i->{shape=i;refresh();}));
        if(video)chip(lengths[length],()->e.type.pick("Duration",lengths,i->{length=i;refresh();}));
    }
    void refresh(){controls();if(query.length()>0)search(1);}
    static boolean trusted(String url){
        try{
            URL u=new URL(url);String h=u.getHost().toLowerCase(Locale.ROOT);
            return u.getProtocol().equals("https")&&u.getUserInfo()==null&&u.getPort()==-1&&
                (h.equals("pexels.com")||h.endsWith(".pexels.com")||h.equals("pixabay.com")||h.endsWith(".pixabay.com")||
                 h.equals("giphy.com")||h.endsWith(".giphy.com")||h.equals("freesound.org")||h.equals("cdn.freesound.org")||h.equals("player.vimeo.com")||
                 h.endsWith(".vimeocdn.com")||h.equals("vod-progressive.akamaized.net"));
        }catch(Exception x){return false;}
    }
    static void fetch(String url,String token,OutputStream out,int limit,AtomicBoolean stop,IntConsumer progress)throws Exception{
        fetch(url,token,out,limit,stop,progress,3);
    }
    static void fetch(String url,String token,OutputStream out,int limit,AtomicBoolean stop,IntConsumer progress,int redirects)throws Exception{
        if(!trusted(url)||stop.get())throw new IOException();
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setUseCaches(false);c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent","PrismCut/0.25 (Android)");
        if(token!=null){
            String host=c.getURL().getHost();
            if(!host.equals("api.pexels.com")&&!host.equals("freesound.org"))throw new IOException();
            c.setRequestProperty("Authorization",token);
            c.setRequestProperty("Accept","application/json");
        }
        try{
            int code=c.getResponseCode();
            if(code>=301&&code<=308&&token!=null&&redirects>0){
                String location=c.getHeaderField("Location");
                if(location!=null){
                    URL next=new URL(c.getURL(),location);
                    if(next.getHost().equals(c.getURL().getHost())){
                        fetch(next.toString(),token,out,limit,stop,progress,redirects-1);return;
                    }
                }
            }
            if((code==301||code==302||code==307||code==308)&&redirects>0&&token==null&&!url.contains("&key=")&&!url.contains("&api_key=")){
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
            if(n==0||size>0&&n!=size&&c.getContentEncoding()==null)throw new IOException();
        }finally{c.disconnect();}
    }
    static String first(JSONObject data,String... keys){
        if(data!=null)for(String key:keys){
            String url=data.optString(key,"");
            if(trusted(url))return url;
        }
        return "";
    }
    static class Hit{
        String id="",src="",preview="",thumb="",author,link;int width,height,seconds;
        Hit(){}
        Hit(JSONObject o,boolean px,boolean video)throws Exception{
            seconds=o.optInt("duration");width=o.optInt("width",o.optInt("imageWidth"));height=o.optInt("height",o.optInt("imageHeight"));
            link=o.optString(px?"url":"pageURL");
            JSONObject user=o.optJSONObject("user");
            author=px?(video?(user==null?"Pexels":user.optString("name","Pexels")):o.optString("photographer","Pexels")):o.optString("user","Pixabay");
            if(px&&video){
                thumb=first(o,"image");
                JSONArray pics=o.optJSONArray("video_pictures");
                if(thumb.isEmpty()&&pics!=null)thumb=first(pics.optJSONObject(0),"picture");
                JSONArray files=o.getJSONArray("video_files");
                int best=Integer.MAX_VALUE,small=Integer.MAX_VALUE;
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.optJSONObject(i);String url=first(f,"link");
                    if(url.isEmpty())continue;
                    String mime=f.optString("file_type","").toLowerCase(Locale.ROOT);
                    if(!mime.startsWith("video/mp4")&&!(mime.isEmpty()&&new URL(url).getPath().endsWith(".mp4")))continue;
                    int w=f.optInt("width",o.optInt("width")),h=f.optInt("height",o.optInt("height"));
                    int d=Math.abs(1920-Math.max(w,h)),sd=Math.abs(640-Math.max(w,h));
                    if(d<best){best=d;src=url;width=w;height=h;}
                    if(sd<small){small=sd;preview=url;}
                }
            }else if(px){
                JSONObject s=o.getJSONObject("src");thumb=first(s,"medium","small","large","original");src=first(s,"large2x","original","large","medium");
            }else if(video){
                JSONObject sizes=o.getJSONObject("videos");
                for(String k:new String[]{"medium","small","large","tiny"}){
                    JSONObject f=sizes.optJSONObject(k);String url=first(f,"url");if(url.isEmpty())continue;
                    if(src.isEmpty()){src=url;width=f.optInt("width");height=f.optInt("height");}
                    if(thumb.isEmpty())thumb=first(f,"thumbnail");
                    if(k.equals("tiny")||k.equals("small"))preview=url;
                }
            }else{thumb=first(o,"webformatURL","previewURL");src=first(o,"largeImageURL","webformatURL");}
            if(preview.isEmpty())preview=src;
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
        if(file.isFile()&&System.currentTimeMillis()-file.lastModified()<(name.equals("Pexels")?1800000L:86400000L)){
            try{return new JSONObject(new String(java.nio.file.Files.readAllBytes(file.toPath()),"UTF-8"));}
            catch(Exception corrupt){file.delete();}
        }
        String secret=AgentKey.read(prefs(e,name),"PrismCut."+name);
        boolean px=name.equals(names[0]);ByteArrayOutputStream data=new ByteArrayOutputStream();
        try{if(px)Pexels.request(url,secret,data);else fetch(url+"&key="+Uri.encode(secret),null,data,8000000,new AtomicBoolean(),n->{});}
        catch(IOException ex){
            if(!px||!url.contains("/v1/videos/")||!"HTTP 404".equals(ex.getMessage()))throw ex;
            data.reset();Pexels.request(url.replace("/v1/videos/","/videos/"),secret,data);
        }
        JSONObject result=new JSONObject(data.toString("UTF-8"));
        if(!result.has(px?(url.contains("/videos/")?"videos":"photos"):"hits"))throw new JSONException("No results array");
        try{
        File temp=File.createTempFile("query",".tmp",dir);
        try{java.nio.file.Files.write(temp.toPath(),data.toByteArray());temp.renameTo(file);}finally{temp.delete();}
        }catch(IOException ignored){}
        return result;
    }
    void search(int number){
        int id=++generation;list.removeAllViews();scroll.scrollTo(0,0);
        String q=query.getText().toString().trim(),name=names[provider];
        if(q.isEmpty()){e.hint(list,"Enter a search term");e.full(list,"Manage "+name,()->key(e,name,()->{}),BUTTON);return;}
        android.view.inputmethod.InputMethodManager keyboard=e.getSystemService(android.view.inputmethod.InputMethodManager.class);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(query.getWindowToken(),0);
        if(!prefs(e,name).contains("secret")){e.full(list,"Connect "+name,()->key(e,name,()->search(1)),ACTIVE);return;}
        page=q.equals(last)?number:1;last=q;
        boolean px=provider==0,gif=provider==2,v=video||gif;
        int orientation=shape,duration=v?length:0,p=page;
        String url=(px?"https://api.pexels.com/v1/"+(v?"videos/search":"search")+"?query=":
            "https://pixabay.com/api/"+(v?"videos/":"")+"?safesearch=true&q=")+Uri.encode(q)+"&per_page=20&page="+p+(!px&&!v?"&image_type="+pixabayType(imageType):"")+
            (px&&orientation!=0?"&orientation="+shapes[orientation].toLowerCase(Locale.ROOT):
            !px&&!v&&(orientation==1||orientation==2)?"&orientation="+(orientation==1?"horizontal":"vertical"):"");
        e.hint(list,"Searching "+name+"…");
        pool.execute(()->{
            if(id!=generation)return;
            try{
                JSONObject o=gif?GifSearch.search(e,q,p):results(name,url);JSONArray hits=o.getJSONArray(gif?"data":px?(v?"videos":"photos"):"hits");
                List<Hit> show=new ArrayList<>();boolean supported=false;
                for(int i=0;i<hits.length();i++)try{
                    if(gif){show.add(GifSearch.gif(hits.getJSONObject(i)));supported=true;continue;}
                    Hit h=new Hit(hits.getJSONObject(i),px,v);if(h.matches(0,0))supported=true;if(h.matches(orientation,duration))show.add(h);
                }catch(Exception ignored){}
                boolean unsupported=!supported&&hits.length()>0;
                boolean more=gif?p<=249&&p*20<o.getJSONObject("pagination").optInt("total_count"):p*20<o.optInt(px?"total_results":"totalHits");
                e.ui.post(()->{
                    if(id!=generation||e.isDestroyed())return;list.removeAllViews();
                    if(unsupported)e.hint(list,"This page has no supported media files. Try the next page.");
                    else if(show.isEmpty())e.hint(list,"No matches on this page. Try another page or widen filters.");
                    cards(show,id,name,v);
                    LinearLayout nav=e.row(list);
                    if(p>1)e.button(nav,"Previous",()->search(p-1),BUTTON,1);
                    if(more)e.button(nav,"Next  ›",()->search(p+1),BUTTON,1);
                });
            }catch(Exception ex){e.ui.post(()->{
                if(id!=generation||e.isDestroyed())return;list.removeAllViews();
                e.hint(list,error(ex,name));
                e.full(list,"Retry",()->search(p),ACTIVE);
                e.full(list,"Manage "+name,()->key(e,name,()->search(1)),BUTTON);
            });}
        });
    }
    void cards(List<Hit> hits,int id,String name,boolean v){
        int columns=Math.max(2,Math.min(4,e.getResources().getConfiguration().screenWidthDp/205));
        LinearLayout row=null;
        for(int i=0;i<hits.size();i++){
            if(i%columns==0)row=e.row(list);
            card(row,hits.get(i),id,name,v);
        }
        if(row!=null)for(int n=row.getChildCount();n<columns;n++)e.add(row,new View(e),0,1,1);
    }
    void card(LinearLayout row,Hit h,int id,String name,boolean v){
        LinearLayout tile=e.box(false,PANEL);e.add(row,tile,0,WRAP_CONTENT,1);
        int gap=e.dp(4);((LinearLayout.LayoutParams)tile.getLayoutParams()).setMargins(gap,gap,gap,gap);
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(PANEL);bg.setCornerRadius(e.dp(12));tile.setBackground(bg);tile.setClipToOutline(true);
        ImageView img=new ImageView(e);img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackgroundColor(0xff303135);img.setContentDescription(h.author);
        e.add(tile,img,-1,e.phone()?130:164,0);
        e.add(tile,e.label(h.author,14,TEXT),-1,26,0);
        boolean gif=name.equals("GIPHY");
        e.add(tile,e.label((gif?"GIF · ":v?h.seconds+"s · ":"")+h.width+" × "+h.height,12,MUTED),-1,22,0);
        Runnable insert=()->{
            if(gif){
                boolean layers=e.p.current()!=null&&e.p.total()-e.p.cursor>=80;
                if(destination>=0){onInsert.run();dialog.dismiss();GifSearch.insert(e,h,destination);return;}
                e.type.pick("Linked GIF · Internet required",layers?new String[]{"Insert at playhead","Overlay","View source"}:new String[]{"Insert at playhead","View source"},i->{
                    if(i==(layers?2:1)){link(e,h.link);return;}
                    onInsert.run();dialog.dismiss();GifSearch.insert(e,h,i==0?1:2);
                });return;
            }
            if(destination>=0){
                onInsert.run();dialog.dismiss();download(h,name,v,destination==2);return;
            }
            boolean layers=e.p.current()!=null&&e.p.total()-e.p.cursor>=80;
            e.type.pick(name+"  ·  "+h.author,layers?new String[]{overlay?"Overlay":"Insert at playhead",overlay?"Insert at playhead":"Overlay","View source"}:
                new String[]{"Insert at playhead","View source"},i->{
                    if(i==(layers?2:1)){link(e,h.link);return;}
                    onInsert.run();dialog.dismiss();download(h,name,v,layers&&(i==0?overlay:!overlay));
                });
        };
        Runnable tap=v&&!h.src.isEmpty()?()->new StreamPreview(e,h.author,h.preview,h.src,true,insert,gif):insert;
        tile.setOnClickListener(x->tap.run());
        LinearLayout actions=e.row(tile);
        if(v)e.button(actions,"▶ Preview",tap,ACTIVE,1).setPadding(0,0,0,0);
        e.button(actions,v?"＋":"Add image",insert,BUTTON,v?0:1).setContentDescription("Add "+h.author);
        if((gif||destination>=0)&&trusted(h.link)){
            infoSource(tile,h);
        }
        if(h.thumb.isEmpty())return;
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
    void infoSource(LinearLayout tile,Hit h){
        View author=tile.getChildAt(1);
        author.setOnClickListener(v->link(e,h.link));
        author.setContentDescription("View source · "+h.author);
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
                return ()->e.acceptTarget(c,destination>=0?destination:layer?2:1);
            }catch(Exception x){f.delete();throw new IOException("Check connection, free storage and 512 MB clip limit.");}
        });
    }
}
