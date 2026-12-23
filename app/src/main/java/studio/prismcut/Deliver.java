package studio.prismcut;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import androidx.media3.common.*;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.*;
import java.util.*;
import java.io.*;
import studio.prismcut.Project.Clip;

/** Serial foreground exports and original-source preview proxies. */
final class Deliver {
    final Editor e;
    final ArrayDeque<Project> queue=new ArrayDeque<>();
    int total;
    Deliver(Editor e){this.e=e;}
    static String label(Project q,int index){
        String name=q.name.replaceAll("[^\\p{L}\\p{N} ._-]","_").trim();
        if(name.isEmpty())name="Timeline";
        return String.format(Locale.ROOT,"%02d - %s.mp4",index,name.substring(0,Math.min(70,name.length())));
    }
    void batch(){
        e.pause();e.persist();queue.clear();
        List<String> names=new ArrayList<>(),ids=new ArrayList<>();
        for(String id:new TreeSet<>(e.prefs.getAll().keySet()))if(id.startsWith("film"))try{
            Project p=Project.load(e.prefs.getString(id,""));
            if(p.total()>0){names.add(p.name+" · "+Timeline.time(p.total()));ids.add(id);}
        }catch(Exception ignored){}
        boolean[] checked=new boolean[ids.size()];
        new AlertDialog.Builder(e).setTitle("Batch MP4 · keep PrismCut open")
            .setMultiChoiceItems(names.toArray(new String[0]),checked,(d,i,on)->checked[i]=on)
            .setNegativeButton("Cancel",null).setPositiveButton("Choose folder",(d,k)->{
                try{
                    for(int i=0;i<checked.length;i++)if(checked[i]){
                        Project p=Project.load(e.prefs.getString(ids.get(i),""));
                        if(p.studio.liveMix&&!Submix.supported(p))throw new IOException("Unsupported live mix in "+p.name);
                        queue.add(p);
                    }
                    if(queue.isEmpty()){e.toast("Choose a timeline");return;}
                    total=queue.size();e.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION),36);
                }catch(Exception ex){queue.clear();e.error("Batch unavailable",ex);}
            }).show();
    }
    void next(Uri tree){
        if(tree==null||queue.isEmpty()){e.toast("No queued projects");return;}
        Project source=queue.remove();
        int index=total-queue.size();
        e.render(tree,source,()->{
            if(queue.isEmpty())e.toast("Saved "+total+" movies");else next(tree);
        },-1,label(source,index));
    }
    Uri create(Uri tree,String name)throws Exception{
        Uri parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
        Uri file=DocumentsContract.createDocument(e.getContentResolver(),parent,"video/mp4",name);
        if(file==null)throw new IOException("Unable to create "+name);
        return file;
    }
    String key(Clip c){return "proxy:"+c.uri+"#"+c.length;}
    File lookup(Clip c){
        String name=e.prefs.getString(key(c),"");
        if(!name.matches("proxy[-0-9]+[.]mp4"))return null;
        File f=new File(e.getCacheDir(),name);return f.isFile()&&f.length()>0?f:null;
    }
    Clip preview(Clip original){
        if(original.still()||e.p.hdr||!e.prefs.getBoolean("useProxy",true))return original;
        File f=lookup(original);if(f==null)return original;
        Clip copy=original.copy();copy.uri=Uri.fromFile(f).toString();copy.mime="video/mp4";return copy;
    }
    void panel(Clip c){
        File file=lookup(c);
        if(file==null)e.full(e.side,"Generate 540p proxy",()->proxy(c),Editor.BUTTON);
        else{
            boolean enabled=e.prefs.getBoolean("useProxy",true);
            e.full(e.side,enabled?"Preview · proxies enabled":"Preview · originals",()->{
                e.prefs.edit().putBoolean("useProxy",!enabled).apply();e.preview();e.inspector(false);
            },Editor.ACTIVE);
            e.full(e.side,"Remove cached proxy",()->{e.release();file.delete();e.prefs.edit().remove(key(c)).apply();e.preview();e.inspector(false);},Editor.BUTTON);
        }
        e.hint(e.side,"Full source · V1 preview only. Movie exports use originals. Keep originals accessible.");
    }
    void proxy(Clip c){
        if(e.p.hdr||c.still()){e.toast("Use SDR video");return;}
        e.pause();e.release();e.temp=null;
        try{
            File f=File.createTempFile("proxy",".mp4",e.getCacheDir());e.temp=f;
            EditedMediaItem item=new EditedMediaItem.Builder(Render.source(c,0,c.length))
                .setDurationUs(c.length*1000).setEffects(new Effects(Collections.emptyList(),
                    Collections.singletonList(Presentation.createForHeight(540)))).build();
            e.encoder=new Transformer.Builder(e).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(new Transformer.Listener(){
                    public void onCompleted(Composition graph,ExportResult r){
                        if(e.isDestroyed()||e.encoder==null||e.temp!=f)return;
                        try{
                            Clip proxy=e.read(Uri.fromFile(f),false);
                            if(Math.abs(proxy.length-c.length)>100)throw new IOException("Duration mismatch");
                            e.encoder=null;e.temp=null;e.hideBusy();
                            e.prefs.edit().putString(key(c),f.getName()).putBoolean("useProxy",true).apply();
                            e.preview();e.inspector(false);e.toast("Proxy ready");
                        }catch(Exception ex){e.failed(ex);}
                    }
                    public void onError(Composition g,ExportResult r,ExportException ex){if(e.temp==f)e.failed(ex);}
                }).build();
            e.showBusy("Generating 540p proxy…");e.encoder.start(item,f.getAbsolutePath());
        }catch(Exception ex){e.failed(ex);}
    }
}
