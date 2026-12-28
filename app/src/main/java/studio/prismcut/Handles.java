package studio.prismcut;
import android.graphics.*;
import android.view.*;

/** Edit in normalized coordinates. Commit the private draft only on confirmation. */
final class Handles extends View {
    final boolean curve;
    final Bitmap source;
    final int[] points;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final RectF area=new RectF();
    int selected=-1;
    Handles(Editor e,int[] p,Bitmap b,boolean bezier){
        super(e);points=p;curve=bezier;source=b;setMinimumHeight(e.dp(290));setBackgroundColor(Editor.BG);
        setContentDescription(curve?"Drag the two control points":"Drag the eight mask vertices");
    }
    float x(int i){return area.left+area.width()*points[i]/(curve?100f:1000f);}
    float y(int i){return area.top+area.height()*(curve?1-points[i+1]*.01f:points[i+1]*.001f);}
    public void onDraw(Canvas c){
        float w=getWidth()-48,h=getHeight()-48;
        if(source!=null){float k=Math.min(w/source.getWidth(),h/source.getHeight());w=k*source.getWidth();h=k*source.getHeight();}
        float l=(getWidth()-w)/2,t=(getHeight()-h)/2;area.set(l,t,l+w,t+h);
        if(source!=null)c.drawBitmap(source,null,area,ink);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(2);ink.setColor(0x66ffffff);
        for(int i=0;i<=4;i++){c.drawLine(l+i*w/4,t,l+i*w/4,t+h,ink);c.drawLine(l,t+i*h/4,l+w,t+i*h/4,ink);}
        path.rewind();
        if(curve){
            c.drawLine(l,t+h,x(0),y(0),ink);c.drawLine(l+w,t,x(2),y(2),ink);
            path.moveTo(l,t+h);path.cubicTo(x(0),y(0),x(2),y(2),l+w,t);
        }else{path.moveTo(x(0),y(0));for(int i=2;i<16;i+=2)path.lineTo(x(i),y(i));path.close();}
        ink.setColor(Editor.ACCENT);ink.setStrokeWidth(4);c.drawPath(path,ink);ink.setStyle(Paint.Style.FILL);
        for(int i=0;i<points.length;i+=2){ink.setColor(Editor.ACCENT);c.drawCircle(x(i),y(i),13,ink);ink.setColor(Color.WHITE);c.drawCircle(x(i),y(i),7,ink);}
    }
    public boolean onTouchEvent(MotionEvent event){
        float a=event.getX(),b=event.getY();
        if(event.getActionMasked()==0){
            double best=Double.MAX_VALUE;
            for(int i=0;i<points.length;i+=2){double d=Math.hypot(x(i)-a,y(i)-b);if(d<best){selected=i;best=d;}}
        }
        if(selected>=0&&event.getActionMasked()==2){
            int k=curve?100:1000;
            points[selected]=Math.min(k,Math.max(0,Math.round(k*(a-area.left)/area.width())));
            points[selected+1]=Math.min(k,Math.max(0,Math.round(k*(curve?area.bottom-b:b-area.top)/area.height())));
            invalidate();
        }
        if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL)selected=-1;
        return true;
    }
}
