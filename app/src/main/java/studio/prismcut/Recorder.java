package studio.prismcut;
import android.app.*;
import android.content.Intent;
import android.hardware.Camera;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import static android.view.ViewGroup.LayoutParams.*;

@SuppressWarnings("deprecation")
public final class Recorder extends Activity implements SurfaceHolder.Callback {
    SurfaceView screen;
    Camera camera;
    MediaRecorder writer;
    int id,rotation,speed=32;
    File file;
    Button record,lens,prompt;
    ScrollView paper;
    TextView words,time;
    boolean active,ready,hold,withMic;
    long start,last;
    float offset;
    int dp(int d){return Math.round(getResources().getDisplayMetrics().density*d);}
    Button button(LinearLayout bar,String text,Runnable run){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(14);b.setPadding(0,0,0,0);
        b.setOnClickListener(v->run.run());bar.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));return b;
    }
    public void onCreate(Bundle state){
        super.onCreate(state);withMic=getIntent().getBooleanExtra("mic",true);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0xff000000);
        screen=new SurfaceView(this);root.addView(screen);screen.getHolder().addCallback(this);
        paper=new ScrollView(this);words=new TextView(this);words.setTextColor(-1);words.setTextSize(24);
        words.setPadding(dp(18),dp(20),dp(18),dp(130));words.setGravity(Gravity.CENTER_HORIZONTAL);words.setBackgroundColor(0x80000000);
        paper.addView(words);paper.setVisibility(View.GONE);
        root.addView(paper,new FrameLayout.LayoutParams(MATCH_PARENT,dp(164),Gravity.TOP));
        words.setOnClickListener(v->{hold=!hold;offset=paper.getScrollY();});
        LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);
        time=new TextView(this);time.setTextColor(-1);time.setGravity(Gravity.CENTER);time.setBackgroundColor(0x90000000);
        bottom.addView(time);LinearLayout bar=new LinearLayout(this);bottom.addView(bar);
        lens=button(bar,"Flip",()->{close();id=(id+1)%Camera.getNumberOfCameras();open();});
        record=button(bar,"●  Record",()->{if(writer==null)begin();else stop(true);});record.setEnabled(false);
        prompt=button(bar,"Script",this::script);
        root.addView(bottom,new FrameLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT,Gravity.BOTTOM));
        root.setFitsSystemWindows(true);setContentView(root);
        lens.setEnabled(Camera.getNumberOfCameras()>1);
        String script=getIntent().getStringExtra("script");
        if(withMic&&script!=null&&!script.isEmpty()){
            words.setText(script);paper.setVisibility(View.VISIBLE);prompt.setText("Edit script");
        }else prompt.setVisibility(View.GONE);
        if(!allowed())requestPermissions(withMic?new String[]{"android.permission.CAMERA","android.permission.RECORD_AUDIO"}:new String[]{"android.permission.CAMERA"},1);
    }
    boolean allowed(){return checkSelfPermission("android.permission.CAMERA")==android.content.pm.PackageManager.PERMISSION_GRANTED&&(!withMic||checkSelfPermission("android.permission.RECORD_AUDIO")==android.content.pm.PackageManager.PERMISSION_GRANTED);}
    public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(!allowed()){message(withMic?"Allow camera and microphone access":"Allow camera access");finish();}else open();
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void script(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        EditText text=new EditText(this);text.setMinLines(2);text.setMaxLines(5);text.setText(words.getText());text.setHint("Paste or write your script");box.addView(text);
        TextView label=new TextView(this);label.setText("   Slow                                     Fast");box.addView(label);
        SeekBar rate=new SeekBar(this);rate.setMax(90);rate.setProgress(speed-10);box.addView(rate);
        CheckBox mirror=new CheckBox(this);mirror.setText("Mirror for teleprompter glass");mirror.setChecked(words.getScaleX()<0);box.addView(mirror);
        new AlertDialog.Builder(this).setTitle("Teleprompter").setView(box).setPositiveButton("Use script",(d,i)->{
            speed=10+rate.getProgress();words.setText(text.getText().toString().trim());words.setScaleX(mirror.isChecked()?-1:1);
            paper.scrollTo(0,0);paper.setVisibility(words.length()>0?View.VISIBLE:View.GONE);
            prompt.setText(words.length()>0?"Edit script":"Script");
        }).setNeutralButton("Hide",(d,i)->{paper.setVisibility(View.GONE);prompt.setText("Script");}).setNegativeButton("Cancel",null).show();
    }
    CamcorderProfile profile(){
        return CamcorderProfile.get(id,CamcorderProfile.hasProfile(id,CamcorderProfile.QUALITY_720P)?CamcorderProfile.QUALITY_720P:CamcorderProfile.QUALITY_HIGH);
    }
    void open(){
        if(!active||!ready||!allowed()||camera!=null)return;
        try{
            camera=Camera.open(id);Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(id,info);
            int display=getWindowManager().getDefaultDisplay().getRotation()*90;
            boolean front=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT;
            rotation=(info.orientation+(front?display:-display)+360)%360;
            camera.setDisplayOrientation(front?(360-rotation)%360:rotation);
            Camera.Parameters params=camera.getParameters();
            CamcorderProfile p=profile();float ratio=(float)p.videoFrameWidth/p.videoFrameHeight;
            Camera.Size best=null;float score=Float.MAX_VALUE;
            for(Camera.Size s:params.getSupportedPreviewSizes()){
                float delta=Math.abs(s.width/(float)s.height-ratio)*10000+Math.abs(s.width-1280);
                if(delta<score){best=s;score=delta;}
            }
            params.setPreviewSize(best.width,best.height);
            if(params.getSupportedFocusModes().contains("continuous-video"))params.setFocusMode("continuous-video");
            camera.setParameters(params);
            View parent=(View)screen.getParent();if(rotation%180!=0)ratio=1/ratio;
            int width=Math.min(parent.getWidth(),Math.round(parent.getHeight()*ratio));
            screen.setLayoutParams(new FrameLayout.LayoutParams(width,Math.round(width/ratio),Gravity.CENTER));
            camera.setPreviewDisplay(screen.getHolder());camera.startPreview();record.setEnabled(true);time.setText("");
        }catch(Exception ex){close();message("Camera unavailable. Try another lens or close other camera apps.");}
    }
    void begin(){
        try{
            file=File.createTempFile("take",".mp4",getFilesDir());camera.unlock();writer=new MediaRecorder();
            writer.setCamera(camera);if(withMic)writer.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);writer.setVideoSource(MediaRecorder.VideoSource.CAMERA);
            if(withMic)writer.setProfile(profile());
            else{
                CamcorderProfile p=profile();writer.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                writer.setVideoSize(p.videoFrameWidth,p.videoFrameHeight);writer.setVideoFrameRate(p.videoFrameRate);
                writer.setVideoEncodingBitRate(p.videoBitRate);writer.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            }
            writer.setOrientationHint(rotation);writer.setOutputFile(file.getPath());writer.setPreviewDisplay(screen.getHolder().getSurface());
            writer.setOnErrorListener((r,w,x)->{if(writer==r){stop(false);message("Recording interrupted");open();}});
            writer.prepare();writer.start();start=last=SystemClock.elapsedRealtime();offset=paper.getScrollY();hold=false;
            record.setText("■  Stop");lens.setEnabled(false);prompt.setEnabled(false);tick.run();
        }catch(Exception ex){stop(false);open();message("Could not start recording");}
    }
    final Runnable tick=new Runnable(){public void run(){
        if(writer==null)return;
        long now=SystemClock.elapsedRealtime();
        boolean show=paper.getVisibility()==View.VISIBLE;
        if(show&&!hold){
            if(Math.abs(paper.getScrollY()-(int)offset)>2)offset=paper.getScrollY();
            offset+=dp(speed)*(now-last)/1000f;paper.scrollTo(0,(int)offset);
        }
        last=now;time.setText(Timeline.time(now-start)+(show?(hold?"  ·  Tap script to resume":"  ·  Tap script to pause"):""));
        screen.postDelayed(this,32);
    }};
    void stop(boolean keep){
        screen.removeCallbacks(tick);
        MediaRecorder current=writer;writer=null;
        if(current!=null){
            try{current.stop();}catch(RuntimeException x){if(keep)message("Take too short or recording failed");keep=false;}
            current.release();
        }
        close();lens.setEnabled(Camera.getNumberOfCameras()>1);prompt.setEnabled(true);record.setText("●  Record");
        File take=file;file=null;
        if(take==null)return;
        if(!keep){take.delete();return;}
        new AlertDialog.Builder(this).setTitle("Use this take?").setCancelable(false)
            .setPositiveButton("Insert",(d,i)->{setResult(RESULT_OK,new Intent().putExtra("take",take.getName()));finish();})
            .setNegativeButton("Retake",(d,i)->{take.delete();paper.scrollTo(0,0);open();})
            .setNeutralButton("Discard",(d,i)->{take.delete();finish();}).show();
    }
    void close(){record.setEnabled(false);if(camera!=null){camera.release();camera=null;}}
    public void onBackPressed(){if(writer!=null)stop(true);else super.onBackPressed();}
    protected void onResume(){super.onResume();active=true;open();}
    protected void onPause(){active=false;if(writer!=null)stop(true);else close();super.onPause();}
    public void surfaceCreated(SurfaceHolder h){ready=true;open();}
    public void surfaceChanged(SurfaceHolder h,int f,int w,int height){}
    public void surfaceDestroyed(SurfaceHolder h){ready=false;if(writer!=null)stop(true);else close();}
}
