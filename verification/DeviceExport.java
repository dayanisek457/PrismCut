package studio.prismcut;

import android.app.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.*;
import android.net.Uri;
import android.os.Bundle;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Run only on a disposable emulator with an empty app profile. Exercises the real render path. */
public final class DeviceExport extends Instrumentation {
    @Override public void onCreate(Bundle args){start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Editor editor=(Editor)startActivitySync(new Intent(getTargetContext(),Editor.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            File dir=editor.getFilesDir(),image=new File(dir,"test.jpg"),audio=new File(dir,"piper-test.wav");
            Bitmap still=Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888);
            still.eraseColor(0xff875537);
            try(FileOutputStream out=new FileOutputStream(image)){still.compress(Bitmap.CompressFormat.JPEG,90,out);}
            still.recycle();
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(audio)))){
                out.write(Speakers.header(16000));
                for(int i=0;i<8000;i++)out.writeShort(Short.reverseBytes((short)(8000*Math.sin(i*.17))));
            }
            Project p=new Project();
            p.name="Export regression";p.resolution=360;p.fps=24;
            Project.Clip clip=editor.read(Uri.fromFile(image),false);
            clip.out=clip.length=1000;
            for(int i=0;i<3;i++)p.append(clip);
            p.cuts.get(1).transition=17;p.cuts.get(1).fade=150;
            p.titles.add(new Title("Export",0,1100));
            p.titles.add(new Title("Test",500,1750));
            p.audio.add(new Bed(editor.read(Uri.fromFile(audio),true),1200));p.seek(0);
            File file=new File(dir,"export-test.mp4");
            CountDownLatch done=new CountDownLatch(1);
            runOnMainSync(()->{
                if(editor.dashboard.dialog!=null)editor.dashboard.dialog.dismiss();
                editor.p=p;editor.refresh();
                editor.render(Uri.fromFile(file),p,done::countDown);
            });
            AtomicBoolean busy=new AtomicBoolean(true);
            for(int n=0;n<150&&!done.await(1,TimeUnit.SECONDS);n++){
                runOnMainSync(()->busy.set(editor.busy));
                if(!busy.get())break;
            }
            if(done.getCount()!=0)throw new IOException("No completed MP4 during "+Diagnostics.operation);
            MediaExtractor reader=new MediaExtractor();
            try{
                reader.setDataSource(file.getAbsolutePath());
                boolean sound=false,picture=false;
                for(int i=0;i<reader.getTrackCount();i++){
                    MediaFormat track=reader.getTrackFormat(i);
                    String type=track.getString(MediaFormat.KEY_MIME);
                    long duration=track.getLong(MediaFormat.KEY_DURATION);
                    result.putLong(type,duration);
                    if(Math.abs(duration-3000000)>120000)throw new IOException("Wrong duration for "+type);
                    sound|=type.startsWith("audio/");picture|=type.startsWith("video/");
                }
                if(!sound||!picture)throw new IOException("Missing track");
            }finally{reader.release();}
            result.putString("result","PASS");finish(Activity.RESULT_OK,result);
        }catch(Throwable failure){
            result.putString("failure",android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
