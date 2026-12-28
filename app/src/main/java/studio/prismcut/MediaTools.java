package studio.prismcut;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.speech.tts.*;
import java.util.*;
import java.io.*;
import studio.prismcut.Project.Clip;

/** Offline shot and soundtrack tools. Generated media stays private to this editor. */
final class MediaTools {
    final Editor e;
    TextToSpeech engine;
    Runnable timeout;
    MediaTools(Editor e){this.e=e;}
    void capture(boolean freeze){
        Clip source=e.p.current();
        if(source==null||source.still()){e.toast("Select a video first");return;}
        if(!freeze&&(source.speed!=100||source.endRate!=0)){e.toast("Extract before changing speed");return;}
        long at=e.p.start(e.p.selected);
        long time=Math.min(source.out-1,source.sourceAt(e.p.cursor-at));
        e.pause();e.release();e.showBusy(freeze?"Reading frame…":"Checking audio…");
        e.io.execute(()->{
            MediaMetadataRetriever m=new MediaMetadataRetriever();
            try{
                m.setDataSource(e,Uri.parse(source.uri));
                Clip copy=source.copy();
                if(freeze){
                    Bitmap frame=m.getScaledFrameAtTime(time*1000,MediaMetadataRetriever.OPTION_CLOSEST,3840,3840);
                    if(frame==null)throw new IOException("No frame at this position");
                    File file=File.createTempFile("frame",".png",e.getFilesDir());
                    try(OutputStream s=new FileOutputStream(file)){
                        if(!frame.compress(Bitmap.CompressFormat.PNG,100,s))throw new IOException("Could not save frame");
                    }finally{frame.recycle();}
                    copy.uri=Uri.fromFile(file).toString();copy.mime="image/png";copy.name="Freeze · "+source.name;
                    copy.in=0;copy.out=copy.length=2000;copy.speed=100;copy.endRate=0;copy.flow=false;copy.fade=0;
                    copy.cues.clear();copy.motionMode=0;
                }else{
                    if(!"yes".equals(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))throw new IOException("No audio in this video");
                    copy.name="Audio · "+source.name;if(copy.gain==0)copy.gain=100;
                }
                e.ui.post(()->{
                    if(e.isDestroyed())return;e.hideBusy();
                    if(e.p.current()!=source){e.preview();return;}
                    if(freeze)e.change(()->{e.p.bin.add(copy);e.p.insert(copy,false);e.page=0;e.showInspector=true;});
                    else e.insertAudio(copy,at,source);
                });
            }catch(Exception|OutOfMemoryError ex){fail(ex);}finally{try{m.release();}catch(Exception ignored){}}
        });
    }
    void fail(Throwable ex){
        e.ui.post(()->{if(!e.isDestroyed()){e.hideBusy();e.preview();e.error("Media operation failed",ex);}});
    }
    static final String[] sounds={"Pop","Two-tone chime","Whoosh","Bass hit","Click","Riser",
        "Bubble","Air brake","Flash","Lock snap","Radar ping","Tape stop","Reverse hit","Power on","Key tap","Low rumble"};
    void sounds(){e.library("Sounds");}
    void sound(int i){
            if(!LocalTools.editable(e,Tracks.AUDIO))return;
            long at=Math.min(e.p.cursor,e.p.total()-1);
            e.showBusy("Creating sound…");
            e.io.execute(()->{
                try{
                    int n=new int[]{4000,16000,10800,12800,1200,24000,3000,16400,6200,3800,15600,9200,11400,5400,1750,26400}[i];Random noise=new Random(1);
                    File file=File.createTempFile("effect",".wav",e.getFilesDir());
                    try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
                        out.write(Speakers.header(n*2));double lp=0;
                        for(int j=0;j<n;j++){
                            double x=(double)j/n,t=j/16000.0,phase=2*Math.PI*t;
                            lp+=.32*(noise.nextDouble()*2-1-lp);
                            double sample=switch(i){
                                case 0->Math.sin(phase*(450+700*x))*Math.exp(-6*x);
                                case 1->(Math.sin(phase*660)+Math.sin(phase*990))*.45*Math.exp(-4*x);
                                case 2->lp*Math.sin(x*Math.PI);
                                case 3->Math.sin(phase*55+6*(1-Math.exp(-60*x)))*Math.exp(-6*x);
                                case 4->lp*Math.exp(-14*x);
                                case 6->Math.sin(phase*(220+580*x*x))*Math.sin(Math.PI*x)*.68;
                                case 7->lp*Math.exp(-3*x)*(1+.2*Math.sin(phase*13));
                                case 8->(lp*.5+Math.sin(phase*3200)*.25)*Math.exp(-9*x);
                                case 9->lp*(Math.exp(-46*x)+Math.exp(-52*Math.abs(x-.42)));
                                case 10->Math.sin(phase*1320)*Math.exp(-5*x)*.58;
                                case 11->Math.sin(phase*(490-230*x))*(1-x)*.64;
                                case 12->(Math.sin(phase*82)*.54+lp*.46)*x*x*x;
                                case 13->Math.sin(phase*(270+800*x))*Math.sin(x*Math.PI)*.52;
                                case 14->(.58*lp+.42*Math.sin(phase*275))*Math.exp(-19*x);
                                case 15->(Math.sin(phase*44)*.35+Math.sin(phase*51)*.28+lp*.15)*Math.sin(Math.PI*x);
                                default->Math.sin(phase*(120+240*x))*x*.6;
                            };
                            int v=(int)(22000*sample*Math.min(1,Math.min(j,n-j)/64.0));out.write(v);out.write(v>>8);
                        }
                    }
                    attach(file,sounds[i],at);
                }catch(Exception ex){fail(ex);}
            });
    }
    void attach(File file,String name,long at)throws Exception{
        Clip clip=new Clip();clip.uri=Uri.fromFile(file).toString();clip.mime="audio/wav";clip.name=name;
        MediaMetadataRetriever m=new MediaMetadataRetriever();
        try{
            m.setDataSource(file.getAbsolutePath());clip.length=clip.out=Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        }finally{m.release();}
        if(clip.out<=0)throw new IOException("Empty output");
        e.ui.post(()->{if(e.isDestroyed())return;e.hideBusy();e.insertAudio(clip,at);});
    }
    void close(){
        if(timeout!=null)e.ui.removeCallbacks(timeout);
        TextToSpeech old=engine;engine=null;if(old!=null){old.stop();old.shutdown();}
    }
    void speak(String text,long at){
        if(text.trim().isEmpty()||at>=e.p.total()){e.toast("Enter text inside the timeline");return;}
        if(text.length()>1200){e.toast("Split narration into sections of up to 1,200 characters");return;}
        e.pause();close();NeuralVoice.choose(e,text,at);
    }
    void androidVoice(String text,long at){
        e.pause();close();e.showBusy("Looking for installed offline voices…");
        timeout=()->{close();e.hideBusy();e.toast("Speech engine timed out");};
        e.ui.postDelayed(timeout,20000);
        try{
            engine=new TextToSpeech(e,result->e.ui.post(()->{
                if(e.isDestroyed()||engine==null)return;
                e.ui.removeCallbacks(timeout);e.hideBusy();
                ArrayList<Voice> voices=new ArrayList<>();
                try{
                    Set<Voice> all=result==TextToSpeech.SUCCESS?engine.getVoices():null;
                    if(all!=null)for(Voice v:all)if(!v.isNetworkConnectionRequired()&&!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))voices.add(v);
                }catch(RuntimeException ignored){}
                if(voices.isEmpty()){close();e.toast("Install an offline voice in Android speech settings");return;}
                voices.sort(Comparator.comparing(v->v.getLocale().getDisplayName()));
                new AlertDialog.Builder(e).setTitle("Offline voice")
                    .setItems(voices.stream().map(v->v.getLocale().getDisplayName()+" · "+v.getName()).toArray(String[]::new),
                        (d,i)->synthesize(voices.get(i),text,at)).setOnCancelListener(d->close()).show();
            }));
        }catch(RuntimeException ex){close();e.hideBusy();e.error("Speech unavailable",ex);}
    }
    void synthesize(Voice voice,String text,long at){
        e.showBusy("Synthesizing narration…");
        try{
            TextToSpeech active=engine;
            File wav=File.createTempFile("narration",".wav",e.getFilesDir());
            if(engine.setVoice(voice)!=TextToSpeech.SUCCESS)throw new IOException("Voice unavailable");
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){}
                public void onDone(String id){finish(true);}
                public void onError(String id){finish(false);}
                void finish(boolean ok){
                    e.ui.post(()->{
                        if(e.isDestroyed()||engine!=active)return;close();
                        if(!ok){wav.delete();e.hideBusy();e.toast("Voice synthesis failed");return;}
                        e.io.execute(()->{try{attach(wav,"Narration · "+voice.getLocale().getLanguage(),at);}catch(Exception ex){fail(ex);}});
                    });
                }
            });
            e.ui.postDelayed(timeout,90000);
            if(engine.synthesizeToFile(text,new android.os.Bundle(),wav,"voice")!=TextToSpeech.SUCCESS)throw new IOException("Voice engine rejected this text");
        }catch(Exception ex){close();e.hideBusy();e.error("Speech unavailable",ex);}
    }
    void saved(Uri uri){
        new AlertDialog.Builder(e).setTitle("Movie saved").setPositiveButton("Done",null).setNeutralButton("Share",(d,k)->{
            Intent send=new Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM,uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newRawUri("Movie",uri));
            try{e.startActivity(Intent.createChooser(send,"Share movie"));}catch(RuntimeException ex){e.error("Unable to share",ex);}
        }).show();
    }
}
