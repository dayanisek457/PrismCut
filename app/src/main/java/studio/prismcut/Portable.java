package studio.prismcut;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import java.security.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import studio.prismcut.Project.Clip;

/** Explicit SAF transfers. Only generated file names are used on disk. */
final class Portable {
    final Editor e;
    Portable(Editor editor){e=editor;}
    static final int SAVE=151,OPEN=152,EDITS=153;
    void menu(){
        e.type.pick("Drive & desktop",new String[]{"Save portable ZIP","Restore ZIP as new project","Apply browser cuts to a copy","Show this device’s transfer code"},i->{
            if(i==0){
                if(e.p.current()==null){e.toast("Add footage first");return;}
                new AlertDialog.Builder(e).setTitle("Save to Drive or files")
                    .setMessage("Choose Google Drive in the Android file picker if installed. This unencrypted ZIP includes full originals, unused pool media, audio and text. Share only with permission. Keep the device transfer code separately for Android restore.\n\nOn desktop, extract your ZIP and open Edit.html locally. Send the downloaded cuts file back to this project. Changes do not sync automatically.")
                    .setPositiveButton("Choose location",(d,n)->e.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"PrismCut-"+System.currentTimeMillis()+".zip"),SAVE))
                    .setNegativeButton("Cancel",null).show();
            }else if(i==3)showKey();
            else e.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),i==1?OPEN:EDITS);
        });
    }
    String key(){
        android.content.SharedPreferences prefs=e.getSharedPreferences("transfer",0);
        String code=prefs.getString("code",null);
        if(code==null){byte[] b=new byte[18];new SecureRandom().nextBytes(b);code=Base64.getUrlEncoder().withoutPadding().encodeToString(b);prefs.edit().putString("code",code).apply();}
        return code;
    }
    void showKey(){
        TextView t=e.label(key(),15,Editor.TEXT);t.setTextIsSelectable(true);t.setSingleLine(false);
        new AlertDialog.Builder(e).setTitle("Android transfer code").setMessage("Keep this private. Use it only to restore your own archives on a second device. The code verifies your project and does not encrypt the ZIP.").setView(t).setPositiveButton("Done",null).show();
    }
    void result(int request,Uri uri){
        if(uri==null)return;
        if(request==OPEN){
            EditText field=new EditText(e);field.setSingleLine();field.setHint("Blank for this device");
            new AlertDialog.Builder(e).setTitle("Restore your own archive").setMessage("For a different device, enter the original device’s transfer code. Use only a trusted archive.").setView(field)
                .setPositiveButton("Restore",(d,i)->{String code=field.getText().toString().trim();run(request,uri,code.isEmpty()?key():code);}).setNegativeButton("Cancel",null).show();
        }else run(request,uri,key());
    }
    void run(int request,Uri uri,String code){
        e.pro.run(request==SAVE?"Writing project archive":"Opening project",(stop,progress)->{
            if(request==SAVE){
                try(OutputStream out=e.getContentResolver().openOutputStream(uri,"w")){
                    if(out==null)throw new IOException("Destination unavailable");
                    write(out,Project.load(e.p.save()),code,stop,progress);
                }
                return ()->{e.toast("Archive written · Check Drive upload status");showKey();};
            }
            Project next;
            try(InputStream in=e.getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("File unavailable");
                next=request==OPEN?restore(in,e.getFilesDir(),code,stop,progress):apply(e.p,new JSONObject(new String(read(in,2000000),UTF_8)));
            }
            return ()->e.pro.save(next);
        });
    }
    interface Link {String map(String value,boolean file)throws Exception;}
    static void link(Project p,Link fn)throws Exception{
        List<Clip> sources=new ArrayList<>(p.cuts);sources.addAll(p.bin);
        if(p.music!=null)sources.add(p.music);
        for(Bed b:p.audio)sources.add(b.clip);
        for(Layer l:p.layers){
            sources.add(l.clip);
            for(Map.Entry<int[],String> a:l.plates.entrySet())if(!a.getValue().isEmpty())a.setValue(fn.map(a.getValue(),false));
        }
        for(Clip c:sources){
            if(!GifSearch.linked(c))c.uri=fn.map(c.uri,false);
            c.child="";
            if(!c.lut.isEmpty())c.lut=fn.map(c.lut,true);
        }
        List<Title> titles=new ArrayList<>(p.titles);titles.add(p.caption);
        for(Title t:titles)if(!t.file.isEmpty())t.file=fn.map(t.file,true);
    }
    static String extension(String mime){
        return switch(mime){case "image/jpeg"->"jpg";case "image/png"->"png";case "image/webp"->"webp";case "video/webm"->"webm";case "video/quicktime"->"mov";case "video/mp4"->"mp4";case "audio/wav"->"wav";default->"bin";};
    }
    static String identity(Project p)throws Exception{
        JSONArray list=new JSONArray();
        for(Clip c:p.cuts)list.put(new JSONArray().put(c.name).put(c.in).put(c.out).put(c.length).put(c.speed).put(c.endRate));
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(list.toString().getBytes(UTF_8)));
    }
    static JSONObject desktop(Project p)throws Exception{
        JSONArray list=new JSONArray();int i=0;
        for(Clip c:p.cuts)list.put(new JSONObject().put("id",i++).put("name",c.name).put("path",c.uri).put("photo",c.still())
            .put("start",c.in).put("end",c.out).put("fixed",c.speed!=100||c.endRate!=0));
        return new JSONObject().put("source",identity(p)).put("cuts",list);
    }
    static Project apply(Project p,JSONObject edits)throws Exception{
        if(!identity(p).equals(edits.getString("source")))throw new IOException("Open the matching original project first");
        if(p.tracks.locks.contains(Tracks.MAIN))throw new IOException("Unlock V1 first");
        JSONArray cuts=edits.getJSONArray("cuts");
        if(cuts.length()<1||cuts.length()>p.cuts.size())throw new IOException("Invalid edit list");
        Project next=Project.load(p.save());next.cuts.clear();HashSet<Integer> used=new HashSet<>();
        for(int i=0;i<cuts.length();i++){
            JSONObject row=cuts.getJSONObject(i);int id=row.getInt("id");
            if(id<0||id>=p.cuts.size()||!used.add(id))throw new IOException("Invalid shot");
            Clip c=p.cuts.get(id).copy();long a=row.getLong("start"),b=row.getLong("end");
            if(a<c.in||b>c.out||a>=b||((c.speed!=100||c.endRate!=0)&&(a!=c.in||b!=c.out)))throw new IOException("Invalid trim");
            c.in=a;c.out=b;next.cuts.add(c);
        }
        next.name+=" · Browser cut";next.seek(0);return next;
    }
    static byte[] read(InputStream in,int max)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[16384];
        for(int n;(n=in.read(buf))!=-1;){if(b.size()+n>max)throw new IOException("File too large");b.write(buf,0,n);}return b.toByteArray();
    }
    static String stream(InputStream in,OutputStream out,AtomicBoolean stop,File dir)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[131072];long size=0;
        for(int n;(n=in.read(buf))!=-1;){
            if(stop.get())throw new InterruptedIOException();
            if(dir!=null&&size%16777216<n&&dir.getUsableSpace()<64000000)throw new IOException("Insufficient storage");
            md.update(buf,0,n);out.write(buf,0,n);size+=n;
        }
        if(size==0)throw new IOException("Empty media file");
        return Base64.getEncoder().encodeToString(md.digest());
    }
    static void put(ZipOutputStream zip,String path,byte[] content)throws Exception{
        zip.putNextEntry(new ZipEntry(path));zip.write(content);zip.closeEntry();
    }
    void write(OutputStream out,Project p,String code,AtomicBoolean stop,IntConsumer progress)throws Exception{
        LinkedHashMap<String,String> media=new LinkedHashMap<>();Map<String,String> ext=new HashMap<>();
        for(Clip c:p.cuts)ext.put(c.uri,extension(c.mime));
        link(p,(v,file)->media.computeIfAbsent(v,key->"media/"+media.size()+"."+ext.getOrDefault(key,"bin")));
        if(media.size()>2000)throw new IOException("Too many sources");
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(out))){
            zip.setLevel(1);JSONObject hashes=new JSONObject();
            for(Map.Entry<String,String> item:media.entrySet()){
                zip.putNextEntry(new ZipEntry(item.getValue()));
                Uri from=item.getKey().startsWith("/")?Uri.fromFile(new File(item.getKey())):Uri.parse(item.getKey());
                try(InputStream in=e.getContentResolver().openInputStream(from)){
                    if(in==null)throw new IOException("Relink unavailable media");
                    hashes.put(item.getValue(),stream(in,zip,stop,null));
                }
                zip.closeEntry();progress.accept(98*hashes.length()/media.size());
            }
            String html;
            try(InputStream in=e.getAssets().open("desktop.html")){html=new String(read(in,500000),UTF_8);}
            put(zip,"Edit.html",html.replace("__CUTS__",desktop(p).toString().replace("<","\\u003c")).getBytes(UTF_8));
            byte[] data=new JSONObject().put("files",hashes).put("project",p.save()).toString().getBytes(UTF_8);
            if(data.length>16000000)throw new IOException("Project metadata too large");
            put(zip,"project.json",data);put(zip,"signature",Exchange.tag(code.getBytes(UTF_8),data));
        }
    }
    static Project restore(InputStream input,File dir,String code,AtomicBoolean stop,IntConsumer progress)throws Exception{
        Map<String,File> files=new HashMap<>();Map<String,String> hashes=new HashMap<>();boolean complete=false;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))){
            byte[] data=null,tag=null;
            for(ZipEntry item;(item=zip.getNextEntry())!=null;){
                String path=item.getName();
                if(path.equals("project.json"))data=read(zip,16000000);
                else if(path.equals("signature"))tag=read(zip,32);
                else if(path.equals("Edit.html"))read(zip,16000000);
                else{
                    if(!path.matches("media/[0-9]{1,4}[.][a-z0-9]{3,4}")||files.size()>=2000||files.containsKey(path))throw new IOException("Unexpected archive entry");
                    File file=File.createTempFile("portable",path.substring(path.indexOf('.')),dir);files.put(path,file);
                    try(OutputStream out=new FileOutputStream(file)){hashes.put(path,stream(zip,out,stop,dir));}
                    progress.accept(Math.min(95,files.size()));
                }
            }
            if(data==null||tag==null||!MessageDigest.isEqual(tag,Exchange.tag(code.getBytes(UTF_8),data)))throw new IOException("Wrong transfer code or changed archive");
            JSONObject manifest=new JSONObject(new String(data,UTF_8)),expected=manifest.getJSONObject("files");
            if(expected.length()!=files.size())throw new IOException("Incomplete archive");
            for(String path:files.keySet())if(!hashes.get(path).equals(expected.getString(path)))throw new IOException("Damaged media");
            Project p=Project.load(manifest.getString("project"));
            link(p,(v,file)->{
                File f=files.get(v);if(f==null)throw new IOException("Missing media");
                return file?f.getAbsolutePath():f.toURI().toASCIIString();
            });
            p.name+=" · Restored";complete=true;return p;
        }finally{if(!complete)for(File f:files.values())f.delete();}
    }
}
