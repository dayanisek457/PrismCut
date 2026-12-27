package studio.prismcut;
import android.app.*;
import android.content.*;
import android.widget.*;
import android.view.View;
import static studio.prismcut.Editor.*;

final class RecordPanel {
    final Switch camera,mic,prompt;
    final EditText script;
    final AlertDialog dialog;
    final TextView next;
    final Editor e;
    final LinearLayout body;
    Switch toggle(String text,boolean value){
        Switch v=new Switch(e);v.setText(text);v.setTextColor(TEXT);v.setChecked(value);
        v.setPadding(e.dp(12),0,e.dp(12),0);e.add(body,v,-1,50,0);return v;
    }
    void update(){
        boolean video=camera.isChecked(),audio=mic.isChecked();
        if(!audio)prompt.setChecked(false);
        prompt.setEnabled(audio);prompt.setAlpha(audio?1:.4f);
        script.setVisibility(prompt.isChecked()?View.VISIBLE:View.GONE);
        next.setText(video?(audio?"Open camera":"Open silent camera"):audio?"Record audio":"Choose camera or mic");
        next.setEnabled(video||audio);next.setAlpha(video||audio?1:.45f);
    }
    RecordPanel(Editor editor,int destination,boolean video){
        e=editor;e.pause();body=e.box(false,PANEL);
        ScrollView scroll=new ScrollView(e);scroll.addView(body);
        camera=toggle("Camera",video);mic=toggle("Microphone",true);prompt=toggle("Teleprompter",false);
        script=new EditText(e);script.setHint("Write or paste your script");script.setTextColor(TEXT);script.setHintTextColor(MUTED);
        script.setText(e.audioRecorder.script);script.setGravity(android.view.Gravity.TOP);e.add(body,script,-1,130,0);
        dialog=new AlertDialog.Builder(e).setTitle("Record").setView(scroll).setNegativeButton("Cancel",null).create();
        next=e.button(e.row(body),"Continue",()->{
            String text=prompt.isChecked()?script.getText().toString().trim():"";
            if(prompt.isChecked()&&text.isEmpty()){script.setError("Enter a script");return;}
            if(text.length()>24000){script.setError("Limit the script to 24,000 characters");return;}
            dialog.dismiss();
            if(camera.isChecked()){
                e.release();
                Intent intent=new Intent(e,Recorder.class).putExtra("mic",mic.isChecked()).putExtra("script",text);
                e.startActivityForResult(intent,destination==3?45:destination==0?43:destination==2?40:39);
            }else{
                e.audioRecorder.script=text;e.audioRecorder.prepare();
            }
        },ACCENT,1);
        LinearLayout row=e.row(body);
        if(e.p.current()!=null)e.button(row,"Voiceover",()->{dialog.dismiss();e.mic.begin();},BUTTON,1);
        e.button(row,"Saved audio",()->{dialog.dismiss();e.audioRecorder.saved();},BUTTON,1);
        for(Switch s:new Switch[]{camera,mic,prompt})s.setOnCheckedChangeListener((v,on)->update());
        update();dialog.show();
    }
}
