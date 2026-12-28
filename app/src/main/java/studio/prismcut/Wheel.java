package studio.prismcut;
import android.graphics.*;
import android.view.*;

final class Wheel extends View {
    final Editor host;final int[] values;final int slot;final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    Wheel(Editor host,int[] values,int slot){
        super(host);this.host=host;this.values=values;this.slot=slot;
        setContentDescription((slot==9?"Shadow":slot==11?"Midtone":slot==13?"Highlight":"Offset")+" color balance");
    }
    int startX,startY;boolean tracking;
    float radius(){return Math.max(1,Math.min(getWidth(),getHeight())*.43f);}
    Shader hues,neutral;
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        float x=w*.5f,y=h*.5f;
        hues=new SweepGradient(x,y,new int[]{0xffee6464,0xffdc68df,0xff6578f6,0xff60d3d5,0xff71d97d,0xfff0d969,0xffee6464},null);
        neutral=new RadialGradient(x,y,radius(),0xff838994,0x40838994,Shader.TileMode.CLAMP);
    }
    protected void onDraw(Canvas c){
        float r=radius(),x=getWidth()*.5f,y=getHeight()*.5f;
        pen.setShader(hues);c.drawCircle(x,y,r,pen);
        pen.setShader(neutral);c.drawCircle(x,y,r,pen);pen.setShader(null);
        float px=x+r*values[slot]/100,py=y+r*values[slot+1]/100;
        pen.setColor(Color.BLACK);c.drawCircle(px,py,host.dp(5),pen);
        pen.setColor(Color.WHITE);c.drawCircle(px,py,host.dp(3),pen);
    }
    public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            tracking=true;startX=values[slot];startY=values[slot+1];
            host.beginSlider();getParent().requestDisallowInterceptTouchEvent(true);
        }
        if(!tracking)return true;
        if(action==MotionEvent.ACTION_CANCEL){
            tracking=false;values[slot]=startX;values[slot+1]=startY;invalidate();host.endSlider();return true;
        }
        if(action!=MotionEvent.ACTION_DOWN&&action!=MotionEvent.ACTION_MOVE&&action!=MotionEvent.ACTION_UP)return true;
        float x=(e.getX()-getWidth()*.5f)/radius(),y=(e.getY()-getHeight()*.5f)/radius();
        float k=(float)Math.hypot(x,y);float scale=k<.09?0:100/Math.max(1,k);
        values[slot]=Math.round(x*scale);values[slot+1]=Math.round(y*scale); invalidate();
        if(action==MotionEvent.ACTION_UP){tracking=false;host.endSlider();}
        return true;
    }
}
