package studio.prismcut;
import android.graphics.*;
import android.view.*;
import android.os.Handler;

/** Sample the actual output surface. Pixel coordinates are screen-referred, SDR and eight bit. */
final class Scope extends View {
    final Bitmap sample=Bitmap.createBitmap(160,90,Bitmap.Config.ARGB_8888);
    final int[] pixels=new int[160*90];
    final int[][] bins=new int[3][64];
    final float[][] points=new float[3][pixels.length*2];
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int[] colors={0x99ff6865,0x994ce59d,0x99779cff};
    final Path path=new Path();
    static final float[] RINGS={.22f,.44f};
    int mode;
    boolean working,ready;
    Scope(Editor host,int mode){super(host);this.mode=mode;setContentDescription("Video scopes");}
    void sample(SurfaceView screen,Handler handler){
        if(working||!screen.getHolder().getSurface().isValid())return;
        working=true;
        try{
            PixelCopy.request(screen,sample,result->{
                working=false;if(result!=PixelCopy.SUCCESS)return;
                sample.getPixels(pixels,0,160,0,0,160,90);ready=true;
                for(int[] b:bins)java.util.Arrays.fill(b,0);
                for(int px:pixels){bins[0][(px>>18)&63]++;bins[1][(px>>10)&63]++;bins[2][(px>>2)&63]++;}
                invalidate();
            },handler);
        }catch(IllegalArgumentException ex){working=false;}
    }
    protected void onDraw(Canvas c){
        c.drawColor(0xff141414);float w=getWidth(),h=getHeight();paint.setColor(0xff353535);paint.setStrokeWidth(1);
        for(int j=1;j<8;j++){c.drawLine(w*j/8,0,w*j/8,h,paint);c.drawLine(0,h*j/8,w,h*j/8,paint);}
        if(mode==3){
            paint.setStyle(Paint.Style.STROKE);paint.setColor(0xff626262);
            for(float ratio:RINGS)c.drawCircle(w/2,h/2,Math.min(w,h)*ratio,paint);
            paint.setStyle(Paint.Style.FILL);
        }
        if(!ready)return;
        if(mode==0){
            int max=1;for(int[] b:bins)for(int v:b)max=Math.max(max,v);
            for(int i=0;i<3;i++){
                paint.setColor(colors[i]);path.rewind();path.moveTo(0,h);
                for(int j=0;j<64;j++)path.lineTo(j*w/63,h-h*.97f*(float)Math.sqrt((double)bins[i][j]/max));
                path.lineTo(w,h);path.close();c.drawPath(path,paint);
            }
            return;
        }
        for(int i=0;i<pixels.length;i++){
            int px=pixels[i],r=Color.red(px),g=Color.green(px),b=Color.blue(px);
            float luma=.2126f*r+.7152f*g+.0722f*b,x=(i%160)/160f;
            if(mode==2){
                for(int j=0;j<3;j++){
                    points[j][2*i]=w*(j+x)/3;points[j][2*i+1]=(h-2)*(1-((px>>(16-8*j))&255)/255f)+1;
                }
            }else if(mode==3){
                float scale=Math.min(w,h)/520;
                points[0][2*i]=w/2+(b-luma)*scale;points[0][2*i+1]=h/2-(r-luma)*scale;
            }else{points[0][2*i]=w*x;points[0][2*i+1]=(h-2)*(1-luma/255f)+1;}
        }
        paint.setStrokeWidth(Math.max(1,w/200));
        for(int j=0;j<(mode==2?3:1);j++){
            paint.setColor(mode==2?colors[j]:0xffc7ffe6);paint.setAlpha(63);c.drawPoints(points[j],paint);
        }
    }
}
