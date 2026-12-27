package studio.prismcut;
import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.*;
import java.io.*;
import java.util.*;

final class AudioRecorder {
    final Editor e;
    MediaRecorder mic;
    MediaPlayer player;
    File take;
    AlertDialog dialog;
    long start,paused;
    TextView timer;
    ProgressBar level;
    AudioRecorder(Editor e){this.e=e;}
    File folder(){File d=new File(e.getFilesDir(),"takes");d.mkdirs();return d;}
    void open(){
        e.pause();
        ArrayList<String> actions=new ArrayList<>();actions.add("Record audio");
        if(e.p.current()!=null)actions.add("Voiceover with timeline playback");
        int offset=actions.size();
        File[] files=folder().listFiles((dir,n)->n.endsWith(".m4a"));
        if(files!=null){
            Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
            for(File f:files)actions.add("♫   "+android.text.format.DateFormat.format("dd MMM yyyy · HH:mm:ss",f.lastModified()));
        }
        new AlertDialog.Builder(e).setTitle("Audio recorder").setItems(actions.toArray(new String[0]),(d,i)->{
            if(i==0)prepare();else if(i<offset)e.mic.begin();else review(files[i-offset]);
        }).show();
    }
    void prepare(){
        if(e.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
            e.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},55);return;
        }
        new AlertDialog.Builder(e).setTitle("Record microphone").setMessage("48 kHz mono AAC · 192 kbps\nRecord independently of the timeline. Leaving PrismCut stops and saves the take.")
            .setPositiveButton("Start recording",(d,i)->start()).setNegativeButton("Cancel",null).show();
    }
    void start(){
        if(mic!=null)return;
        try{
            take=File.createTempFile("take",".part",folder());mic=new MediaRecorder();
            mic.setAudioSource(MediaRecorder.AudioSource.MIC);mic.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mic.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);mic.setAudioChannels(1);mic.setAudioSamplingRate(48000);
            mic.setAudioEncodingBitRate(192000);mic.setOutputFile(take.getPath());
            mic.setOnErrorListener((m,a,b)->{if(mic==m){stop(false);e.toast("Recording interrupted");}});
            mic.prepare();mic.start();start=SystemClock.elapsedRealtime();paused=0;
            LinearLayout panel=e.box(false,Editor.BG);timer=e.label("",22,Editor.TEXT);timer.setGravity(android.view.Gravity.CENTER);
            e.add(panel,timer,-1,60,0);level=new ProgressBar(e,null,android.R.attr.progressBarStyleHorizontal);
            level.setMax(32767);e.add(panel,level,-1,12,0);
            dialog=new AlertDialog.Builder(e).setTitle("Microphone").setView(panel).setCancelable(false)
                .setPositiveButton("Stop",(d,i)->stop(true)).setNeutralButton("Pause",null).show();
            Button toggle=dialog.getButton(-3);toggle.setOnClickListener(v->{
                if(mic==null)return;
                try{
                    if(paused==0){mic.pause();paused=SystemClock.elapsedRealtime();toggle.setText("Resume");}
                    else{mic.resume();start+=SystemClock.elapsedRealtime()-paused;paused=0;toggle.setText("Pause");}
                }catch(RuntimeException ex){stop(true);}
            });tick.run();
        }catch(Exception ex){if(mic!=null){mic.release();mic=null;}if(take!=null)take.delete();e.error("Cannot open microphone",ex);}
    }
    final Runnable tick=new Runnable(){public void run(){
        if(mic==null)return;
        timer.setText((paused==0?"●  ":"Paused  ")+Timeline.time((paused==0?SystemClock.elapsedRealtime():paused)-start));
        try{level.setProgress(paused==0?mic.getMaxAmplitude():0);}catch(RuntimeException ignored){}
        e.ui.postDelayed(this,85);
    }};
    void stop(boolean show){
        silence();if(mic==null)return;
        e.ui.removeCallbacks(tick);if(dialog!=null)dialog.dismiss();dialog=null;
        MediaRecorder m=mic;mic=null;
        try{m.stop();}catch(RuntimeException ex){take.delete();e.toast("Could not save this take");return;}finally{m.release();}
        File f=new File(folder(),take.getName().replace(".part",".m4a"));
        if(!take.renameTo(f)){e.toast("Cannot save recording");return;}
        if(show)review(f);
    }
    void silence(){if(player!=null){player.release();player=null;}}
    void review(File file){
        AlertDialog d=new AlertDialog.Builder(e).setTitle("Audio take").setMessage("Saved in Add → Audio recorder")
            .setPositiveButton("Play",null).setNeutralButton("Options",(a,i)->options(file))
            .setNegativeButton("Done",null).setOnDismissListener(a->silence()).show();
        Button play=d.getButton(-1);play.setOnClickListener(v->{
            if(player!=null){silence();play.setText("Play");return;}
            try{
                player=new MediaPlayer();player.setDataSource(file.getPath());player.prepare();
                player.setOnCompletionListener(m->{if(player==m){silence();play.setText("Play");}});
                player.start();play.setText("Stop");
            }catch(Exception ex){silence();e.error("Playback failed",ex);}
        });
    }
    void options(File file){
        boolean insert=e.p.current()!=null&&e.p.cursor<e.p.total();
        e.type.pick("Audio take",insert?new String[]{"Insert at playhead","Save M4A to device","Delete take"}:
            new String[]{"Save M4A to device","Delete take"},choice->{
            switch(choice+(insert?0:1)){
                case 0:
                    if(e.p.tracks.locks.contains(Tracks.AUDIO)){e.toast("Audio tracks locked");return;}
                    long at=e.p.cursor;
                    e.pro.run("Inserting audio",(cancel,progress)->{
                        File copy=File.createTempFile("audio",".m4a",e.getFilesDir());
                        try{
                            java.nio.file.Files.copy(file.toPath(),copy.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }catch(IOException ex){copy.delete();throw ex;}
                        Project.Clip c=e.read(Uri.fromFile(copy),true);c.name="Microphone";
                        return ()->e.change(()->{e.audioLane=e.p.audio.size();e.p.audio.add(new Bed(c,at));e.page=2;e.panels[2]=2;});
                    });break;
                case 1:
                    e.prefs.edit().putString("saveTake",file.getName()).apply();
                    e.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/mp4")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Recording-"+file.lastModified()+".m4a"),41);break;
                case 2:
                    new AlertDialog.Builder(e).setTitle("Delete recording?").setMessage("Inserted copies will stay in their projects.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,i)->{if(!file.delete())e.toast("Cannot delete recording");}).show();
            }
        });
    }
    void save(Uri uri){
        String name=e.prefs.getString("saveTake","");
        if(uri==null||!name.matches("take[0-9]+[.]m4a"))return;
        e.pro.run("Saving audio",(stop,progress)->{
            try(InputStream in=new FileInputStream(new File(folder(),name));OutputStream out=e.getContentResolver().openOutputStream(uri,"wt")){
                byte[] buf=new byte[65536];for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
            }
            return ()->e.toast("Audio saved");
        });
    }
}
