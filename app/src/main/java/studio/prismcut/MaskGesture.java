package studio.prismcut;

import android.view.*;
import android.widget.*;

/** Relative gestures keep the mask in source coordinates even when the viewer is letterboxed.
 * Commit once on release so moving a finger does not repeatedly rebuild the player. */
final class MaskGesture implements View.OnTouchListener {
    final Editor e;
    final TextView readout;
    Lens target;
    float startX,startY,span;
    int x,y,w,h,nx,ny,nw,nh;
    boolean moved,scaled;
    MaskGesture(Editor e){
        this.e=e;
        readout=e.label("",13,Editor.TEXT);readout.setBackgroundColor(0xe01a1a1a);
        readout.setVisibility(View.GONE);
        e.monitor.addView(readout,new FrameLayout.LayoutParams(-1,e.dp(32),Gravity.TOP));
    }
    Lens current(){
        if(e.busy||e.expanded||e.p.current()==null)return null;
        Layer l=Looks.selected(e);
        if(l!=null&&e.panels[5]==2&&e.p.cursor>=l.at&&e.p.cursor<l.end())return l.clip.lens;
        if(e.page==6&&e.panels[6]==1)return e.p.current().lens;
        return null;
    }
    static int limit(float value,int low,int high){return Math.min(high,Math.max(low,Math.round(value)));}
    static float distance(MotionEvent ev){
        return (float)Math.hypot(ev.getX(1)-ev.getX(),ev.getY(1)-ev.getY());
    }
    public boolean onTouch(View view,MotionEvent ev){
        int action=ev.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            target=current();moved=scaled=false;
            if(target==null||target.shape==0)return false;
            startX=ev.getX();startY=ev.getY();
            nx=x=target.x;ny=y=target.y;nw=w=target.width;nh=h=target.height;
            return true;
        }
        if(target==null)return false;
        if(action==MotionEvent.ACTION_CANCEL||current()!=target){
            target=null;readout.setVisibility(View.GONE);return true;
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN&&ev.getPointerCount()==2){
            span=Math.max(1,distance(ev));scaled=true;w=nw;h=nh;
        }
        if(action==MotionEvent.ACTION_MOVE){
            if(scaled&&ev.getPointerCount()==2&&target.shape!=3){
                float scale=distance(ev)/span;
                nw=limit(w*scale,2,220);nh=limit(h*scale,2,220);moved=true;
            }else if(!scaled){
                float dx=ev.getX()-startX,dy=ev.getY()-startY;
                if(!moved&&Math.hypot(dx,dy)<e.dp(5))return true;
                nx=limit(x+100*dx/Math.max(1,e.screen.getWidth()),0,100);
                ny=limit(y+100*dy/Math.max(1,e.screen.getHeight()),0,100);moved=true;
            }
            if(moved){
                e.pause();readout.setVisibility(View.VISIBLE);
                readout.setText("Mask   ·   X "+nx+"   Y "+ny+(target.shape==3?"":"   ·   "+nw+" × "+nh));
            }
        }
        if(action==MotionEvent.ACTION_UP){
            Lens m=target;target=null;readout.setVisibility(View.GONE);
            if(!moved){if(!scaled)view.performClick();return true;}
            if(LocalTools.editable(e,e.page==5?Tracks.video(e.lane):Tracks.MAIN))
                e.change(()->{m.x=nx;m.y=ny;m.width=nw;m.height=nh;});
        }
        return true;
    }
}
