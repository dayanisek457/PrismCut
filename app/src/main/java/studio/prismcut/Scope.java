package studio.prismcut;
import android.graphics.*;
import android.view.*;
import android.os.Handler;

final class Scope extends View {
    final Bitmap sample=Bitmap.createBitmap(128,72,Bitmap.Config.ARGB_8888);
    final int[] pixels=new int[128*72];
    final int[][] bins=new int[3][64];
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean working;
    Scope(Editor host){super(host);setContentDescription("RGB histogram of displayed frame");}
    void sample(SurfaceView screen,Handler handler){
        if(working||!screen.getHolder().getSurface().isValid())return;
        working=true;
        try{
            PixelCopy.request(screen,sample,result->{
                working=false;if(result!=PixelCopy.SUCCESS)return;
                sample.getPixels(pixels,0,128,0,0,128,72);
                for(int[] b:bins)java.util.Arrays.fill(b,0);
                for(int px:pixels){bins[0][(px>>18)&63]++;bins[1][(px>>10)&63]++;bins[2][(px>>2)&63]++;}
                invalidate();
            },handler);
        }catch(IllegalArgumentException ex){working=false;}
    }
    protected void onDraw(Canvas c){
        c.drawColor(0xff11151b);float w=getWidth(),h=getHeight();paint.setColor(0xff343b46);
        for(int j=1;j<4;j++){c.drawLine(w*j/4,0,w*j/4,h,paint);c.drawLine(0,h*j/4,w,h*j/4,paint);}
        int max=1;for(int[] b:bins)for(int v:b)max=Math.max(max,v);
        int[] colors={0x99ff6865,0x994ce59d,0x99779cff};
        for(int i=0;i<3;i++){
            paint.setColor(colors[i]);Path path=new Path();path.moveTo(0,h);
            for(int j=0;j<64;j++)path.lineTo(j*w/63,h-h*.97f*(float)Math.sqrt((double)bins[i][j]/max));
            path.lineTo(w,h);path.close();c.drawPath(path,paint);
        }
    }
}
