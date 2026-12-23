package studio.prismcut;
import android.graphics.*;
import android.view.*;

final class Curves extends View {
    final Editor host;final int[] grade;final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    int target=0,original;final int base,color;
    Curves(Editor host,int[] grade){super(host);this.host=host;this.grade=grade;base=host.curveBase;color=base==Project.RED?0xffff6666:base==Project.GREEN?0xff61d98b:base==Project.BLUE?0xff709eff:Color.WHITE;setContentDescription("Drag the three points to adjust the RGB curve");}
    protected void onDraw(Canvas c){
        c.drawColor(0xff171717);
        float pad=host.dp(10),w=getWidth()-2*pad,h=getHeight()-2*pad;
        brush.setColor(0xff393939);brush.setStrokeWidth(1);
        for(int i=0;i<9;i++){
            float x=pad+w*i/8,y=pad+h*i/8;
            c.drawLine(x,pad,x,pad+h,brush);c.drawLine(pad,y,pad+w,y,brush);
        }
        c.drawLine(pad,pad+h,pad+w,pad,brush);
        float lx=pad,ly=pad+h;
        for(int i=1;i<=4;i++){
            float x=pad+w*i*.25f,y=pad+h*(1-i*.25f-(i==4?0:grade[base+i-1]*.01f));
            brush.setColor(color);brush.setStrokeWidth(host.dp(1.5f));c.drawLine(lx,ly,x,y,brush);
            brush.setColor(Editor.ACCENT);c.drawCircle(x,y,host.dp(5),brush);lx=x;ly=y;
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        int pad=host.dp(10);
        if(getWidth()<=2*pad||getHeight()<=2*pad)return false;
        if(e.getActionMasked()==0){
            host.beginSlider();getParent().requestDisallowInterceptTouchEvent(true);
            target=Math.max(1,Math.min(3,Math.round((e.getX()-pad)*4/(getWidth()-2*pad))));
            original=grade[base+target-1];
        }
        if(target!=0&&e.getActionMasked()==MotionEvent.ACTION_CANCEL){
            grade[base+target-1]=original;target=0;invalidate();host.endSlider();return true;
        }
        if(target==0)return true;
        int value=Math.round(100*(1-(e.getY()-pad)/(getHeight()-2*pad)));
        grade[base+target-1]=Math.max(0,Math.min(100,value))-target*25;invalidate();
        if(e.getActionMasked()==MotionEvent.ACTION_UP){target=0;host.endSlider();}
        return true;
    }
}
