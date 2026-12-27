package studio.prismcut;
import android.app.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import com.k2fsa.sherpa.onnx.*;

final class NeuralVoice {
    static void choose(Editor e,String text,long at){
        int saved=e.prefs.getInt("voice",0);
        String[] choices=new String[5];
        for(int i=0;i<4;i++)choices[i]=(i==saved?"✓  ":"")+SpeechPacks.voices[i]+(SpeechPacks.ready(e,i)?"  ·  Installed":"  ↓");
        choices[4]="Android system voices";
        e.type.pick("Narration · Piper ONNX",choices,id->{
            if(id==4){e.media.androidVoice(text,at);return;}
            SpeechPacks.ensure(e,id,()->{
                e.prefs.edit().putInt("voice",id).apply();
                e.type.pick(SpeechPacks.voices[id],new String[]{"Natural speed","Slower · 0.85×","Faster · 1.15×"},i->
                    generate(e,text,at,id,new float[]{1,.85f,1.15f}[i]));
            });
        });
    }
    static void compose(Editor e){
        e.pause();EditText input=new EditText(e);input.setHint("Write or paste narration");input.setMinLines(3);input.setMaxLines(8);
        new AlertDialog.Builder(e).setTitle("Voice script").setView(input).setNegativeButton("Cancel",null)
            .setPositiveButton("Choose voice",(d,i)->e.media.speak(input.getText().toString(),Math.min(e.p.cursor,e.p.total()-1))).show();
    }
    static void generate(Editor e,String text,long at,int id,float speed){
        e.pro.run("Piper ONNX · "+SpeechPacks.voices[id],(stop,progress)->{
            File d=SpeechPacks.dir(e,id);
            OfflineTtsVitsModelConfig v=new OfflineTtsVitsModelConfig();
            v.setModel(new File(d,SpeechPacks.ids[id]+".onnx").getAbsolutePath());
            v.setTokens(new File(d,"tokens.txt").getAbsolutePath());
            v.setDataDir(new File(d,"espeak-ng-data").getAbsolutePath());
            OfflineTtsModelConfig model=new OfflineTtsModelConfig();model.setVits(v);model.setNumThreads(3);
            OfflineTtsConfig config=new OfflineTtsConfig();config.setModel(model);
            File wav=File.createTempFile("piper",".wav",e.getFilesDir());
            boolean ok=false;
            try{
                OfflineTts voice=new OfflineTts(null,config);
                try{
                    SpeechPacks.check(stop);
                    GeneratedAudio audio=voice.generate(text.trim(),0,speed);
                    SpeechPacks.check(stop);
                    if(audio.getSamples().length==0||!audio.save(wav.getAbsolutePath()))throw new IOException("No audio returned by Piper");
                    Project.Clip c=new Project.Clip();c.uri=Uri.fromFile(wav).toString();c.mime="audio/wav";
                    c.name="Piper · "+SpeechPacks.voices[id];c.length=c.out=1000L*audio.getSamples().length/audio.getSampleRate();
                    ok=true;
                    return ()->e.change(()->{e.page=2;e.panels[2]=2;e.audioLane=e.p.audio.size();e.p.audio.add(new Bed(c,at));e.toast(c.name);});
                }finally{voice.release();}
            }finally{if(!ok)wav.delete();}
        });
    }
}
