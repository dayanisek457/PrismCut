package studio.prismcut;
import android.app.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.*;
import java.text.SimpleDateFormat;
import static java.nio.charset.StandardCharsets.UTF_8;
import static studio.prismcut.Editor.*;

/** Revision writes and reads share one queue even across activity recreation. */
final class ProjectHome {
    static final ExecutorService queue=Executors.newSingleThreadExecutor();
    static final int KEEP=150;
    final Editor e;
    Dialog dialog;
    LinearLayout list;
    ProjectHome(Editor e){this.e=e;}
    static File[] versions(File folder){
        File[] entries=folder.listFiles(f->f.getName().matches("[0-9]+[.]gz"));
        if(entries==null)return new File[0];
        Arrays.sort(entries,(a,b)->Long.compare(stamp(b),stamp(a)));return entries;
    }
    static long stamp(File f){return Long.parseLong(f.getName().split("[.]")[0]);}
    static String read(File file)throws IOException{
        try(InputStream in=new GZIPInputStream(new FileInputStream(file));ByteArrayOutputStream data=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];for(int n;(n=in.read(buf))!=-1;)data.write(buf,0,n);
            return new String(data.toByteArray(),UTF_8);
        }
    }
    static void append(File dir,String data,long now)throws IOException{
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create revision folder");
        File[] files=versions(dir);
        if(files.length>0){
            try{if(read(files[0]).equals(data))return;}catch(IOException damaged){/* Keep writing fresh snapshots. */}
            now=Math.max(now,stamp(files[0])+1);
        }
        File tmp=new File(dir,"writing.tmp");
        try(FileOutputStream raw=new FileOutputStream(tmp);GZIPOutputStream out=new GZIPOutputStream(raw)){
            out.write(data.getBytes(UTF_8));out.finish();raw.getFD().sync();
        }
        if(!tmp.renameTo(new File(dir,now+".gz")))throw new IOException("Cannot store revision");
        for(int i=KEEP-1;i<files.length;i++)files[i].delete();
    }
    File folder(String id){return new File(e.getFilesDir(),"versions/"+id);}
    void save(String id,String data){
        String previous=e.prefs.getString(id,null);
        long now=System.currentTimeMillis();
        boolean same=previous!=null&&previous.replaceFirst("\"cursor\":[0-9]+","").equals(data.replaceFirst("\"cursor\":[0-9]+",""));
        android.content.SharedPreferences.Editor pref=e.prefs.edit().putString("current",id).putString(id,data);
        if(!same)pref.putLong("modified."+id,now);
        pref.apply();
        File dir=folder(id);
        if(same&&dir.isDirectory())return;
        queue.execute(()->{
            try{
                if(previous!=null&&versions(dir).length==0&&!same)append(dir,previous,now-1);
                append(dir,data,now);
            }catch(Exception ex){e.ui.post(()->{if(!e.isDestroyed())e.toast("Version history unavailable · Check storage");});}
        });
    }
    String date(long t){return new SimpleDateFormat("MMM d · HH:mm:ss",Locale.getDefault()).format(new Date(t));}
    void card(String name,String details,Runnable action){
        LinearLayout l=e.box(false,PANEL);l.setBackground(e.workspace.surface(PANEL));
        e.add(l,e.label(name,16,TEXT),-1,e.phone()?30:34,0);e.add(l,e.label(details,12,MUTED),-1,e.phone()?23:27,0);
        l.setFocusable(true);l.setOnClickListener(v->action.run());e.add(list,l,-1,e.phone()?55:63,0);e.add(list,new View(e),-1,7,0);
    }
    void show(){
        e.pause();e.persist();
        if(dialog!=null&&dialog.isShowing())return;
        dialog=new Dialog(e,android.R.style.Theme_Material_NoActionBar);
        ScrollView scroll=new ScrollView(e);scroll.setBackgroundColor(BG);
        list=e.box(false,BG);scroll.addView(list);
        int pad=e.dp(e.phone()?12:16);list.setPadding(pad,pad,pad,pad);
        dialog.setContentView(scroll);dialog.show();dialog.getWindow().setLayout(-1,-1);
        LinearLayout bar=e.row(list);
        e.add(bar,e.label("PrismCut",25,TEXT),0,e.phone()?48:58,1);
        e.add(bar,e.label(Workspace.names[e.workspace.mode],13,ACCENT),-2,38,0);
        e.workspace.enter(list);
        e.button(bar,"Settings",()->{dialog.dismiss();new PreferencesPanel(e).show();},BUTTON,0);
        e.header(list,"CURRENT PROJECT");
        card(e.p.name,"Continue editing   ·   "+Timeline.time(e.p.total()),dialog::dismiss);
        LinearLayout actions=e.row(list);
        e.button(actions,"＋ New project",()->{dialog.dismiss();e.input("Name your project","Untitled film",s->{
            Project p=new Project();if(!s.isEmpty())p.name=s;e.pro.save(p);
        });},ACCENT,1);
        e.button(actions,"Formats",()->{dialog.dismiss();e.library("Formats");},BUTTON,1);
        e.header(list,"PROJECT TOOLS");
        e.full(list,"Version history  ›",()->history(e.key,0),ACTIVE);
        LinearLayout links=e.row(list);
        e.button(links,"Drive & desktop",()->{dialog.dismiss();new Portable(e).menu();},BUTTON,1);
        e.button(links,"Rename",()->{dialog.dismiss();e.input("Project name",e.p.name,s->{if(!s.isEmpty()){e.p.name=s;e.persist();e.navigation();}show();});},BUTTON,1);
        e.header(list,"RECENT PROJECTS");
        ArrayList<String> ids=new ArrayList<>();
        for(String id:e.prefs.getAll().keySet())if(id.startsWith("film")&&!id.equals(e.key))ids.add(id);
        ids.sort((a,b)->Long.compare(e.prefs.getLong("modified."+b,0),e.prefs.getLong("modified."+a,0)));
        if(ids.isEmpty())e.hint(list,"Your other projects will appear here. Tap Home in the editor to come back.");
        for(String id:ids)try{
            Project p=Project.load(e.prefs.getString(id,""));long t=e.prefs.getLong("modified."+id,0);
            card(p.name,Timeline.time(p.total())+"   ·   "+p.cuts.size()+" shots"+(t==0?"":"   ·   "+date(t)),()->{dialog.dismiss();e.open(id,p);});
        }catch(Exception ignored){card("Unreadable project","View previous versions",()->history(id,0));}
    }
    void history(String id,int start){
        File dir=folder(id);
        queue.execute(()->{
            File[] files=versions(dir);
            e.ui.post(()->{
                if(e.isDestroyed()||!dialog.isShowing())return;
                list.removeAllViews();e.full(list,"‹  Home",()->{dialog.dismiss();show();},BUTTON);
                e.add(list,e.label("Version history",22,TEXT),-1,52,0);
                e.hint(list,"The last "+KEEP+" saved edits are kept on this device. Restore opens a separate copy. Keep the original media available.");
                for(int i=start;i<Math.min(files.length,start+25);i++){
                    File f=files[i];
                    card(date(stamp(f)),(i==0?"Latest saved version":"Earlier edit "+i)+"    ›",()->restore(f));
                }
                if(files.length>start+25)e.full(list,"Older versions",()->history(id,start+25),BUTTON);
                if(start>0)e.full(list,"Newer versions",()->history(id,start-25),BUTTON);
                list.getParent().requestLayout();((View)list.getParent()).scrollTo(0,0);
            });
        });
    }
    void restore(File f){
        queue.execute(()->{
            try{
                Project p=Project.load(read(f));
                e.ui.post(()->{
                    if(e.isDestroyed()||!dialog.isShowing())return;
                    new AlertDialog.Builder(e).setTitle(p.name).setMessage(date(stamp(f))+"\n"+p.cuts.size()+" shots · "+p.layers.size()+" overlays · "+p.titles.size()+" titles\n"+Timeline.time(p.total()))
                        .setNegativeButton("Cancel",null).setPositiveButton("Restore copy",(d,i)->{dialog.dismiss();p.name+=" · Restored";e.pro.save(p);}).show();
                });
            }catch(Exception ex){e.ui.post(()->{if(!e.isDestroyed())e.error("Unable to restore",ex);});}
        });
    }
}
