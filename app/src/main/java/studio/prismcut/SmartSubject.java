package studio.prismcut;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.tensorflow.lite.Interpreter;
import studio.prismcut.Project.Clip;
import studio.prismcut.SubjectMap.Region;
import static studio.prismcut.Cutout.*;

/** Analyse original media at the playhead. The render path estimates a fresh matte for each video frame. */
final class SmartSubject implements AutoCloseable {
    final Interpreter net;
    final SubjectMap map=new SubjectMap();
    final ByteBuffer in=direct(PIX*12),out=direct(PIX*84);
    final int[] pixels=new int[PIX];
    SmartSubject(Context ctx)throws IOException{
        try(InputStream asset=ctx.getAssets().open("deeplab_v3.tflite")){
            ByteBuffer model=direct(asset.available());byte[] bytes=new byte[32768];
            for(int n;(n=asset.read(bytes))!=-1;)model.put(bytes,0,n);
            model.rewind();net=new Interpreter(model,new Interpreter.Options().setNumThreads(2));
        }
    }
    public void close(){net.close();}
    void detect(Bitmap frame){
        Bitmap b=Bitmap.createScaledBitmap(frame,N,N,true);
        b.getPixels(pixels,0,N,0,0,N,N);
        if(b!=frame)b.recycle();
        in.clear();out.clear();
        for(int rgb:pixels)for(int k=16;k>=0;k-=8)in.putFloat(((rgb>>k)&255)/127.5f-1);
        in.rewind();net.run(in,out);out.rewind();
        map.read(out.asFloatBuffer(),-1,50);
    }
    static int index(int label){
        for(int k=3;k<classes.length;k++)if(classes[k]==label)return k;
        return -1;
    }
    static long anchor(Editor e,Clip c){
        return Math.max(c.in,Math.min(c.out-1,c.sourceAt(e.p.cursor-e.p.start(e.p.selected))));
    }
    static Bitmap still(Editor e,Clip c)throws IOException{
        ImageDecoder.Source src=ImageDecoder.createSource(e.getContentResolver(),Uri.parse(c.uri));
        return ImageDecoder.decodeBitmap(src,(d,info,s)->{
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            double scale=Math.min(1,900.0/Math.max(w,h));
            d.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
        });
    }
    static Bitmap video(MediaMetadataRetriever m,long t){
        return m.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,768,768);
    }
    static Bitmap sample(Editor e,Clip c,long t)throws IOException{
        if(c.still())return still(e,c);
        MediaMetadataRetriever m=new MediaMetadataRetriever();
        try{m.setDataSource(e,Uri.parse(c.uri));return video(m,t);}
        finally{m.release();}
    }
    static boolean ready(Editor e,Clip c){
        if(c==null){e.toast("Select a main clip");return false;}
        if(e.p.hdr){e.toast("Switch to SDR to analyse subjects");return false;}
        return ClipPanel.editable(e,c);
    }
    static void pick(Editor e,int look){start(e,look,true);}
    static void start(Editor e,int look,boolean choose){
        Clip c=e.p.current();if(!ready(e,c))return;
        if(!choose&&c.subject>=3&&c.mask.seed!=null){
            if(c.backdrop==look&&c.mask.amount>0){e.toast("Already applied · Refine in Auto → Subject");return;}
            ClipPanel.edit(e,c,()->{c.backdrop=look;if(c.mask.amount==0)c.mask.amount=100;});
            e.toast("Applied to the current subject");return;
        }
        long t=anchor(e,c);
        e.pro.run("Finding subjects on device",(stop,progress)->{
            Bitmap b=sample(e,c,t);
            if(b==null)return ()->e.toast("No frame here. Move the playhead and retry.");
            try(SmartSubject model=new SmartSubject(e)){
                model.detect(b);SubjectMap map=model.map;
                Region seed=map.select(-1,null,-1);
                if(stop.get()){b.recycle();return null;}
                if(choose)return ()->{
                    if(c==e.p.current())picker(e,c,b,map,look,t);
                    else b.recycle();
                };
                b.recycle();
                return ()->{
                    if(seed==null)e.toast("No clear subject here. Try a different frame.");
                    else apply(e,c,seed,look);
                };
            }
        });
    }
    static void apply(Editor e,Clip c,Region seed,int look){
        int mode=index(seed.label());if(mode<3||!ready(e,c))return;
        e.release();
        e.change(()->{
            c.mask.reset();c.mask.seed=seed;c.subject=mode;c.threshold=50;c.backdrop=look;
        });
        e.toast(names[mode]+" selected · Auto → Subject → Refine mask");
    }
    static final class FrameView extends ImageView {
        int pixel=-1;
        FrameView(Context ctx){super(ctx);setFocusable(true);}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getActionMasked()!=MotionEvent.ACTION_UP)return true;
            Matrix m=new Matrix();if(!getImageMatrix().invert(m))return true;
            float[] pt={event.getX(),event.getY()};m.mapPoints(pt);
            float x=pt[0]/getDrawable().getIntrinsicWidth(),y=pt[1]/getDrawable().getIntrinsicHeight();
            if(x<0||x>=1||y<0||y>=1)return true;
            pixel=(int)(y*N)*N+(int)(x*N);
            return performClick();
        }
        @Override public boolean performClick(){
            try{return super.performClick();}finally{pixel=-1;}
        }
    }
    static void picker(Editor e,Clip c,Bitmap b,SubjectMap map,int look,long t){
        LinearLayout form=e.box(false,Editor.PANEL);
        boolean shortScreen=e.narrowHeight();
        if(!shortScreen)e.hint(form,"Tap a subject in the source frame. Touching objects may be selected together.");
        FrameView image=new FrameView(e);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImageBitmap(b);image.setContentDescription("Select a subject in the original frame");
        e.add(form,image,-1,Math.max(92,Math.min(360,e.getResources().getConfiguration().screenHeightDp-(shortScreen?190:260))),0);
        TextView status=e.label("Tap inside a subject",14,Editor.TEXT);e.add(form,status,-1,shortScreen?28:40,0);
        Region[] selection={null};
        AlertDialog d=new AlertDialog.Builder(e).setTitle(shortScreen?null:"Smart mask").setView(form)
            .setPositiveButton("Apply",null).setNeutralButton("Reframe",null).setNegativeButton("Cancel",null).show();
        Button apply=d.getButton(-1),follow=d.getButton(-3);
        apply.setEnabled(false);follow.setEnabled(false);
        Bitmap marked=b.copy(Bitmap.Config.ARGB_8888,true);
        Paint paint=new Paint();paint.setColor(e.workspace.accent());paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2,b.getWidth()/200f));
        image.setOnClickListener(v->{
            // A keyboard or accessibility click picks the most prominent subject.
            int pixel=image.pixel;
            Region r=map.select(-1,null,pixel);
            float x=pixel<0?(r==null?0:r.x()):(pixel%N+.5f)/N;
            float y=pixel<0?(r==null?0:r.y()):(pixel/N+.5f)/N;
            selection[0]=r;
            apply.setEnabled(r!=null);follow.setEnabled(r!=null);
            status.setText(r==null?"No subject there. Tap inside an object.":names[index(r.label())]+"  ·  "+SubjectMask.looks[look]);
            Canvas canvas=new Canvas(marked);canvas.drawBitmap(b,0,0,null);
            if(r!=null){
                Bitmap overlay=Bitmap.createBitmap(N,N,Bitmap.Config.ARGB_8888);
                int[] colors=new int[PIX];
                for(int i=0;i<PIX;i++)if(map.components[i]==r.component())colors[i]=(e.workspace.accent()&0xffffff)|0x77000000;
                overlay.setPixels(colors,0,N,0,0,N,N);
                canvas.drawBitmap(overlay,null,new Rect(0,0,b.getWidth(),b.getHeight()),null);
                overlay.recycle();
                canvas.drawCircle(x*b.getWidth(),y*b.getHeight(),Math.max(6,b.getWidth()/52f),paint);
            }
            image.setImageBitmap(marked);image.invalidate();
            image.setContentDescription(status.getText());
        });
        apply.setOnClickListener(v->{d.dismiss();apply(e,c,selection[0],look);});
        follow.setOnClickListener(v->{d.dismiss();Reframe.start(e,c,selection[0],t,e.p.shape);});
    }
}
