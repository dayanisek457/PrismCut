package studio.prismcut;
import android.app.*;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
/** Explicit start/stop, foreground only, no microphone access on launch. */
final class Voiceover {
    final Editor e;
    MediaRecorder recorder;
    File file;
    AlertDialog dialog;
    long at,start;
    Voiceover(Editor e){this.e=e;}
    void begin(){
        if(e.p.current()==null||recorder!=null)return;
        if(e.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            e.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},54);return;
        }
        e.pause();
        if(e.p.total()-e.p.cursor<500){e.toast("Leave at least half a second on the timeline");return;}
        new AlertDialog.Builder(e).setTitle("Record from "+Timeline.time(e.p.cursor))
            .setMessage("Use headphones to avoid recording the preview. Recording stops when you leave the app.")
            .setPositiveButton("Record",(d,k)->start()).setNegativeButton("Cancel",null).show();
    }
    void start(){
        try{
            at=e.p.cursor;file=File.createTempFile("voiceover",".m4a",e.getFilesDir());
            recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);recorder.setAudioEncodingBitRate(128000);recorder.setOutputFile(file.getPath());
            recorder.setOnErrorListener((m,a,b)->{if(recorder==m){stop(false);e.toast("Recording interrupted");}});
            recorder.prepare();recorder.start();start=SystemClock.elapsedRealtime();
            dialog=new AlertDialog.Builder(e).setTitle("Recording").setMessage("").setCancelable(false)
                .setPositiveButton("Keep",(d,k)->stop(true)).setNegativeButton("Discard",(d,k)->stop(false)).show();
            e.toggle();e.ui.post(tick);
        }catch(Exception ex){stop(false);e.error("Microphone unavailable",ex);}
    }
    final Runnable tick=new Runnable(){public void run(){
        if(recorder==null)return;
        long ms=SystemClock.elapsedRealtime()-start;
        if(at+ms>=e.p.total()){stop(true);return;}
        dialog.setMessage(Timeline.time(ms));e.ui.postDelayed(this,100);
    }};
    void stop(boolean keep){
        if(recorder==null)return;
        MediaRecorder old=recorder;recorder=null;e.ui.removeCallbacks(tick);
        if(dialog!=null)dialog.dismiss();dialog=null;e.pause();
        try{old.stop();}catch(RuntimeException ex){if(keep)e.toast("Recording too short");keep=false;}finally{old.release();}
        if(!keep){file.delete();return;}
        android.media.MediaMetadataRetriever m=new android.media.MediaMetadataRetriever();
        try{
            m.setDataSource(file.getPath());
            Project.Clip c=new Project.Clip();c.uri=Uri.fromFile(file).toString();c.mime="audio/mp4";c.name="Voiceover";
            c.length=c.out=Long.parseLong(m.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
            if(c.out<=0)throw new IOException("Empty audio");
            e.change(()->{e.audioLane=e.p.audio.size();e.p.audio.add(new Bed(c,at));e.p.seek(at);});
        }catch(Exception ex){e.error("Recording failed",ex);}finally{try{m.release();}catch(Exception ignored){}}
    }
}
