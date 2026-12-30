package studio.prismcut;

import android.graphics.*;
import android.view.*;
import java.util.Locale;
import studio.prismcut.Project.Clip;

/** Project overview plus a pannable detail ruler. Touch either to scrub. */
final class Timeline extends View {
    final Editor host;
    final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    final float d;
    float zoom=1, scroll, initialX, initialScroll;
    boolean panning, overview, pinch, onTracks, gutter;
    final ScaleGestureDetector detector;
    final GestureDetector taps;
    final android.widget.OverScroller inertia;
    Layer sliding;
    long originalAt,proposed;
    boolean clipGesture,handled;
    long timeAt(float px){return Math.max(0,Math.min(host.p.total()-1,Math.round((px-52*d+scroll)/scale())));}
    @Override public void computeScroll(){
        if(inertia!=null&&inertia.computeScrollOffset()){
            scroll=inertia.getCurrX();clamp();postInvalidateOnAnimation();
        }
    }
    boolean slide(MotionEvent ev,float px){
        int action=ev.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            sliding=null;
            if(host.page!=5||videoHit<0||px<52*d||host.p.tracks.locks.contains(Tracks.video(videoHit)))return false;
            sliding=host.p.layerAt(timeAt(px),videoHit);
            if(sliding==null)return false;
            initialX=px;originalAt=proposed=sliding.at;host.pause();
        }
        if(sliding==null)return false;
        if(action==MotionEvent.ACTION_MOVE){
            if(proposed==originalAt&&Math.abs(px-initialX)<5*d)return true;
            long min=0,len=sliding.clip.duration(),max=host.p.total()-len;
            for(Layer other:host.p.layers)if(other!=sliding&&other.track==sliding.track){
                if(other.at<originalAt)min=Math.max(min,other.end());else max=Math.min(max,other.at-len);
            }
            if(min<=max){
                long next=originalAt+Math.round((px-initialX)/scale());
                if(host.pro.snap&&Math.abs(next-host.p.cursor)*scale()<10*d)next=host.p.cursor;
                proposed=Math.max(min,Math.min(max,next));invalidate();
            }
        }
        if(action==MotionEvent.ACTION_UP){
            Layer item=sliding;sliding=null;
            if(host.p.layers.contains(item)){
                host.lane=item.track;host.editing=item;host.selectedKey=-1;
                if(proposed!=originalAt){
                    host.snapshot();item.at=proposed;host.p.layers.sort(java.util.Comparator.comparingLong(l->l.at));
                    host.p.seek(proposed);host.applyEdit();
                }else{host.seek(Math.max(item.at,Math.min(item.end()-1,timeAt(px))));host.inspector(false);}
            }
        }
        if(action==MotionEvent.ACTION_CANCEL){sliding=null;invalidate();}
        return true;
    }
    void scaleAt(float oldX,float newX,float factor){
        float anchor=(oldX-52*d+scroll)/scale();
        zoom=Math.min(128,Math.max(1,zoom*factor));
        scroll=anchor*scale()+52*d-newX;clamp();invalidate();
    }
    Timeline(Editor host){
        super(host); this.host=host; d=getResources().getDisplayMetrics().density;
        inertia=new android.widget.OverScroller(host);
        taps=new GestureDetector(host,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onDoubleTap(MotionEvent e){
                if(!clipGesture||pinch)return false;
                handled=true;scaleAt(e.getX(),e.getX(),zoom>1?1/zoom:2<<host.prefs.getInt("magnify",1));return true;
            }
            public void onLongPress(MotionEvent e){
                if(!clipGesture||pinch||panning||handled)return;
                handled=true;if(host.prefs.getBoolean("vibrate",true))performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                host.seek(timeAt(e.getX()));host.clipMenu();
            }
            public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){
                if(!host.prefs.getBoolean("inertia",true)||!panning||pinch||Math.abs(vx)<=Math.abs(vy))return false;
                inertia.fling(Math.round(scroll),0,(int)-vx,0,0,(int)(viewWidth()*(zoom-1)),0,0);
                postInvalidateOnAnimation();return true;
            }
        });
        detector=new ScaleGestureDetector(host,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            float focus;
            public boolean onScaleBegin(ScaleGestureDetector g){focus=g.getFocusX();return true;}
            public boolean onScale(ScaleGestureDetector g){
                scaleAt(focus,g.getFocusX(),g.getScaleFactor());focus=g.getFocusX();return true;
            }
        });
        detector.setQuickScaleEnabled(false);
        setClickable(true);setFocusable(true);
        setContentDescription("Timeline. Tap to open clip tools. Drag the ruler to seek. Pinch or double tap to zoom. Flick to pan. Hold for clip actions.");
    }
    float viewWidth(){return Math.max(1,getWidth()-60*d);}
    final RectF tile=new RectF();
    long drawDuration=-1;
    float scale(){return viewWidth()*zoom/Math.max(1,drawDuration<0?host.p.total():drawDuration);}
    float x(long time){return 52*d+time*scale()-scroll;}
    void zoomBy(float factor){
        zoom=Math.min(128,Math.max(1,zoom*factor));scroll=host.p.cursor*scale()-viewWidth()/2;clamp();invalidate();
    }
    void clamp(){scroll=Math.min(Math.max(0,scroll),viewWidth()*(zoom-1));}
    void follow(){
        inertia.forceFinished(true);clamp();
        if(x(host.p.cursor)<52*d||x(host.p.cursor)>getWidth()-8*d){
            scroll=host.p.cursor*scale()-viewWidth()*.35f;clamp();
        }
        invalidate();
    }
    float vertical,downY,downX,originY;
    int direction,videoHit=-1;
    final java.util.ArrayList<Integer> lanes=new java.util.ArrayList<>();
    void updateLanes(){
        java.util.TreeSet<Integer> set=new java.util.TreeSet<>(java.util.Collections.reverseOrder());
        for(Layer layer:host.p.layers)set.add(layer.track);
        lanes.clear();lanes.addAll(set);
        vertical=Math.max(0,Math.min(vertical,range()));
    }
    int rows(){return host.p.audio.size();}
    int budget(){int h=getResources().getConfiguration().screenHeightDp;return h<500?1:h<750?2:3;}
    int extraHeight(){return Math.min(rows(),budget())*30-(host.p.music==null?23:0);}
    float range(){
        return d*(Math.max(0,lanes.size()-1)*26+Math.max(0,host.p.titles.size()-1)*28+Math.max(0,rows()-budget())*30);
    }
    float audioTop(){return getHeight()+range()-vertical-(6+30*rows())*d;}
    float titlesTop(){return (43+lanes.size()*26)*d-vertical;}
    float mainTop(){return titlesTop()+host.p.titles.size()*28*d;}
    void showRow(float y,float height){
        float shift=y<43*d?y-43*d:Math.max(0,y+height-getHeight()+6*d);
        vertical=Math.min(range(),Math.max(0,vertical+shift));invalidate();
    }
    void focusTrack(){
        updateLanes();
        if(host.page==7&&!host.type.captions&&!host.p.titles.isEmpty())showRow(titlesTop()+host.type.index*28*d,28*d);
        if(host.page==5&&lanes.contains(host.lane))showRow((43+lanes.indexOf(host.lane)*26)*d-vertical,26*d);
    }
    boolean scrollTracks(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            updateLanes();direction=0;downX=event.getX();downY=event.getY();originY=vertical;
            int row=(int)Math.floor((downY+vertical-43*d)/(26*d));
            videoHit=downY>=43*d&&row>=0&&row<lanes.size()?lanes.get(row):-1;
        }
        if(event.getPointerCount()>1||pinch&&action!=MotionEvent.ACTION_DOWN)direction=1;
        if(action==MotionEvent.ACTION_MOVE&&direction==0&&range()>0&&downY>=43*d){
            float dx=Math.abs(event.getX()-downX),dy=Math.abs(event.getY()-downY);
            if(Math.max(dx,dy)<5*d)return true;
            direction=dy>dx?2:1;
            if(direction==2){
                dragging=null;moving=null;sliding=null;
                MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                taps.onTouchEvent(cancel);detector.onTouchEvent(cancel);cancel.recycle();
            }
        }
        if(direction!=2)return false;
        vertical=Math.max(0,Math.min(range(),originY+downY-event.getY()));invalidate();return true;
    }
    int activeLane(){return Math.max(0,Math.min(host.audioLane,host.p.audio.size()-1));}
    int firstLane(){return 0;}
    void reveal(Bed b){
        updateLanes();showRow(audioTop()+host.p.audio.indexOf(b)*30*d,30*d);
        long length=Math.max(1,Math.min(host.p.total()-b.at,b.clip.out-b.clip.in));
        zoom=Math.min(128,Math.max(zoom,host.p.total()*.24f/length));
        scroll=b.at*scale()-viewWidth()*.13f;clamp();invalidate();
    }
    Bed dragging;
    int pressedLane;
    boolean audioMoved;
    boolean audioTouch(MotionEvent event,float px){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            dragging=null;audioMoved=false;
            int row=(int)Math.floor((event.getY()-audioTop())/(30*d));
            if(event.getY()<43*d||row<0||row>=rows())return false;
            pressedLane=firstLane()+row;
            Bed b=host.p.audio.get(pressedLane);
            if(px>=52*d&&(px<x(b.at)-3*d||px>Math.max(x(b.at)+10*d,x(b.at+b.clip.out-b.clip.in))))return false;
            dragging=b;initialX=px;originalAt=proposed=b.at;host.pause();
        }
        if(dragging==null)return false;
        if(action==MotionEvent.ACTION_MOVE&&initialX>=52*d&&!host.p.tracks.locks.contains(Tracks.AUDIO)
            &&(audioMoved||Math.abs(px-initialX)>5*d)){
            audioMoved=true;
            long next=originalAt+Math.round((px-initialX)/scale());
            if(host.pro.snap&&Math.abs(next-host.p.cursor)*scale()<8*d)next=host.p.cursor;
            proposed=Math.max(0,Math.min(host.p.total()-Math.min(40,dragging.clip.out-dragging.clip.in),next));invalidate();
        }
        if(action==MotionEvent.ACTION_CANCEL){dragging=null;invalidate();}
        if(action==MotionEvent.ACTION_UP){
            Bed item=dragging;dragging=null;
            if(!host.p.audio.contains(item))return true;
            if(initialX<52*d)host.chooseAudio();
            else if(audioMoved){
                host.audioLane=pressedLane;
                if(item.at!=proposed)host.change(()->item.at=proposed);
            }else host.selectAudio(pressedLane);
        }
        return true;
    }
    void rect(Canvas canvas,int color,float l,float t,float r,float b){
        brush.setColor(color);canvas.drawRect(l,t,r,b,brush);
    }
    void label(Canvas canvas,String text,float x,float y,int color){
        brush.setTextSize((host.phone()?10:11)*d);brush.setColor(color);canvas.drawText(text,x,y,brush);
    }
    static String time(long ms){
        return String.format(Locale.US,"%02d:%02d:%02d.%02d",ms/3600000,ms/60000%60,ms/1000%60,ms%1000/10);
    }
    @Override public void onDraw(Canvas canvas){
        // Traversing every cut once per x coordinate makes a long edit quadratic.
        drawDuration=host.p.total();
        try{drawTracks(canvas);}finally{drawDuration=-1;}
    }
    void drawTracks(Canvas canvas){
        Project p=host.p;
        int w=getWidth(), h=getHeight();
        canvas.drawColor(0xff151923);
        updateLanes();
        float start=52*d,bottom=audioTop(),audio=bottom-(p.music==null?0:23*d),video=audio-23*d,top=43*d-vertical;
        for(int track:lanes){
            if(top+26*d<43*d||top>h){top+=26*d;continue;}
            label(canvas,"V"+(track+2),10*d,top+17*d,0xffd9b2ef);
            canvas.save();canvas.clipRect(start,top,w-7*d,top+25*d);
            for(Layer l:p.layers)if(l.track==track){
                long at=l==sliding?proposed:l.at;float a=x(at),b=x(Math.min(at+l.clip.duration(),drawDuration));
                canvas.save();canvas.clipRect(a,top,b,top+24*d);
                rect(canvas,p.hideLayers?0xff393939:l==host.editing?0xff8247af:0xff574079,a,top,b-d,top+24*d);
                if(host.page==5&&l==host.editing){
                    brush.setColor(host.workspace.accent());brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(2*d);
                    canvas.drawRect(a+d,top+d,b-2*d,top+23*d,brush);brush.setStyle(Paint.Style.FILL);
                }
                label(canvas,(l.motion?"◆  ":"")+l.clip.name,Math.max(a,start)+5*d,top+16*d,Color.WHITE);
                if(l.motion)for(long t:l.keys.keySet())if(t<l.clip.duration())
                    label(canvas,"◆",x(at+t)-5*d,top+22*d,0xffffbf63);
                canvas.restore();
            }
            canvas.restore();top+=26*d;
        }
        for(int i=0;i<p.titles.size();i++){
            Title t=p.titles.get(i);
            if(top+28*d<43*d||top>h){top+=28*d;continue;}
            label(canvas,"T"+(i+1),10*d,top+18*d,0xffffda95);
            canvas.save();canvas.clipRect(start,top,w-7*d,top+27*d);
            if(t.start<drawDuration&&x(t.end)>=start&&x(t.start)<w){
                float a=x(t.start),b=x(Math.min(drawDuration,t.end));

                boolean active=host.page==7&&!host.type.captions&&host.type.index==i;
                canvas.save();canvas.clipRect(a,top,b,top+26*d);
                rect(canvas,t.hidden?0xff393939:active?0xffa95727:0xff785431,a,top,b-d,top+26*d);
                label(canvas,t.text.replace('\n',' '),Math.max(a,start)+9*d,top+17*d,Color.WHITE);
                if(b-a>40*d){
                    rect(canvas,0xffffd6a4,a+2*d,top+6*d,a+5*d,top+20*d);
                    rect(canvas,0xffffd6a4,b-6*d,top+6*d,b-3*d,top+20*d);
                }
                canvas.restore();
            }
            canvas.restore();top+=28*d;
        }
        rect(canvas,0xff393939,0,top,w,top+d);
        rect(canvas,0xff393939,0,video,w,video+d);
        rect(canvas,0xff393939,0,audio,w,audio+d);
        label(canvas,"V1",14*d,(top+video)/2+4*d,0xffa0c4ff);
        label(canvas,"A1",14*d,video+15*d,0xff89dfc4);
        for(int row=0;row<rows();row++){
            int lane=firstLane()+row;
            float y=bottom+30*d*row;
            if(y+30*d<43*d||y>h)continue;
            if(lane==activeLane())rect(canvas,Editor.ACTIVE,0,y,51*d,y+29*d);
            label(canvas,"A"+(lane+3)+(p.audio.size()>rows()?" ▾":""),8*d,y+19*d,0xff86eedf);
        }
        if(p.music!=null)label(canvas,"A2",14*d,audio+15*d,0xffc7afff);
        if(p.cuts.isEmpty()){label(canvas,"Import a video or photo to start a timeline",start+12*d,(top+video)/2+4*d,Editor.MUTED);return;}
        canvas.save();canvas.clipRect(start,0,w-7*d,h);
        long position=0;
        for(int i=0;i<p.cuts.size();i++){
            Clip c=p.cuts.get(i);long end=position+c.duration();
            float l=x(position),r=x(end);

            position=end;
            if(r<start||l>w)continue;
            canvas.save();canvas.clipRect(l,top,r,bottom);
            rect(canvas,0xff32496b,l,top,r-d,video-d);
            Bitmap thumb=host.thumbs.get(c.uri);
            if(thumb!=null){
                float wide=(video-top)*thumb.getWidth()/thumb.getHeight();
                wide=Math.max(24*d,Math.min(wide,144*d));
                for(float left=l+Math.max(0,(int)((start-l)/wide))*wide;left<Math.min(w,r);left+=wide){
                    Bitmap[] strip=host.strips.get(c.uri);
                    Bitmap still=thumb;
                    if(strip!=null&&r>l){
                        double fraction=Math.min(1,(left+wide/2-l)/(r-l));
                        long time=c.in+(long)(fraction*(c.out-c.in));
                        int idx=Math.min(strip.length-1,Math.max(0,(int)(time*strip.length/c.length)));
                        if(strip[idx]!=null)still=strip[idx];
                    }
                    tile.set(left,top,left+wide,video-d);canvas.drawBitmap(still,null,tile,null);
                }
            }
            rect(canvas,0xa510131b,l,video-19*d,r-d,video);
            label(canvas,(c.title.isEmpty()?"":"T  •  ")+c.name,Math.max(start,l)+7*d,video-6*d,Color.WHITE);
            rect(canvas,c.still()?0xff202732:0xff14554c,l,video+d,r-d,audio-d);
            label(canvas,c.still()?"Photo":c.gain==0?"Muted":c.gain+"%   ·   "+c.speed+"%",Math.max(start,l)+7*d,video+15*d,0xff89dfc4);
            if(!c.keys.points.isEmpty())for(long key:c.keys.points.subMap(c.in,true,c.out,false).keySet())
                label(canvas,"◆",x(position-c.duration()+c.timelineOffset(key))-4*d,top+15*d,0xffffda75);
            if(i==p.selected&&(host.page!=5||host.editing==null)){
                brush.setColor(host.workspace.accent());brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(2*d);
                canvas.drawRect(l+d,top+d,r-2*d,audio-d,brush);brush.setStyle(Paint.Style.FILL);
            }
            canvas.restore();
        }
        for(int row=0;row<rows();row++){
            int lane=firstLane()+row;
            Bed sound=p.audio.get(lane);
            long at=sound==dragging?proposed:sound.at;
            float a=x(at),b=x(Math.min(drawDuration,at+sound.clip.out-sound.clip.in)),y=bottom+30*d*row;
            if(at>=drawDuration||b<start||a>w||y+30*d<43*d||y>h)continue;
            float right=Math.max(a+7*d,b);
            canvas.save();canvas.clipRect(a,y+d,right,y+29*d);
            rect(canvas,lane==activeLane()?0xff16786d:0xff254746,a,y+d,right,y+29*d);
            rect(canvas,0xff86eedf,a,y+d,a+3*d,y+29*d);
            label(canvas,sound.clip.name,Math.max(a,start)+7*d,y+19*d,0xffeffffc);
            canvas.restore();
        }
        if(p.music!=null){
            float l=x(p.musicStart),r=x(Math.min(drawDuration,p.musicStart+p.music.out-p.music.in));
            canvas.save();canvas.clipRect(l,audio,r,bottom);
            rect(canvas,0xff4c376d,l,audio+d,r,bottom);
            label(canvas,p.music.name+"   ·   "+p.musicGain+"%",Math.max(start,l)+7*d,audio+16*d,0xffe6d9ff);
            canvas.restore();
        }
        canvas.restore();
        rect(canvas,0xff151923,0,0,w,43*d);
        if(range()>0){
            float rail=h-43*d,thumb=rail*rail/(rail+range()),y=43*d+(rail-thumb)*vertical/range();
            rect(canvas,0xff999999,w-5*d,y,w-2*d,y+thumb);
        }
        if(host.p.current()!=null){
            rect(canvas,host.workspace.accent(),3*d,2*d,49*d,40*d);
            label(canvas,"+ Add",10*d,25*d,Editor.BG);
        }
        rect(canvas,0xff282e38,start,5*d,w-8*d,19*d);

        canvas.save();canvas.clipRect(start,0,w-7*d,h);
        long step=100;
        while(step*scale()<75*d)step*=2;
        for(long t=(long)(scroll/scale()/step)*step;t<=drawDuration&&x(t)<w;t+=step){
            float xx=x(t);
            rect(canvas,0xff454b55,xx,29*d,xx+d,42*d);
            label(canvas,String.format(Locale.US,"%d:%02d.%d",t/60000,t/1000%60,t/100%10),xx+4*d,37*d,Editor.MUTED);
        }
        position=0;
        for(int i=0;i<p.cuts.size();i++){
            long end=position+p.cuts.get(i).duration();
            rect(canvas,i==p.selected?host.workspace.accent():0xff426389,start+viewWidth()*position/drawDuration,5*d,start+viewWidth()*end/drawDuration-d,19*d);
            position=end;
        }
        for(long t:p.markers)if(t<=drawDuration)rect(canvas,0xffffbf58,x(t)-2*d,21*d,x(t)+2*d,32*d);
        float head=x(p.cursor);
        rect(canvas,0xffff6b66,head-d,22*d,head+d,h);
        rect(canvas,0xffff6b66,head-5*d,21*d,head+5*d,26*d);
        float mini=start+viewWidth()*p.cursor/drawDuration;
        rect(canvas,Color.WHITE,mini-d,4*d,mini+d,20*d);
        canvas.restore();
    }
    Title moving;
    long begin,end;
    int edge;
    boolean moved;
    boolean textTouch(MotionEvent event,float px){
        Project p=host.p;
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            moving=null;
            if(event.getY()<43*d)return false;
            float y=event.getY()-titlesTop();
            if(y<0||y>=28*d*p.titles.size()||px<52*d)return false;
            {
                int i=(int)(y/(28*d));Title t=p.titles.get(i);
                float left=x(t.start),right=x(Math.min(p.total(),t.end));
                if(px<left||px>right)return false;
                host.pause();moving=t;begin=t.start;end=t.end;
                initialX=px;moved=false;
                edge=right-left<=40*d?0:px-left<14*d?-1:right-px<14*d?1:0;
                host.type.index=i;host.type.captions=false;return true;
            }
        }
        if(moving==null||!p.titles.contains(moving))return false;
        if(action==MotionEvent.ACTION_MOVE&&!p.tracks.locks.contains(Tracks.TEXT)&&(moved||Math.abs(px-initialX)>5*d)){
            moved=true;
            long delta=Math.round((px-initialX)/scale());
            if(edge<0)moving.start=Math.max(0,Math.min(end-1,begin+delta));
            else if(edge>0)moving.end=Math.min(p.total(),Math.max(begin+1,end+delta));
            else moving.move(begin+delta,p.total());
            invalidate();host.type.glass.invalidate();
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            Title chosen=moving;moving=null;
            if(action==MotionEvent.ACTION_CANCEL){chosen.start=begin;chosen.end=end;invalidate();host.type.glass.invalidate();return true;}
            if(chosen.start!=begin||chosen.end!=end){
                long newStart=chosen.start,newEnd=chosen.end;
                chosen.start=begin;chosen.end=end;host.snapshot();
                chosen.start=newStart;chosen.end=newEnd;host.persist();
            }
            long at=moved?chosen.start+Math.min(chosen.duration()/2,chosen.ms):(long)((px-52*d+scroll)/scale());
            host.seek(at);host.gotoPage(7);
        }
        return true;
    }
    @Override public boolean performClick(){
        super.performClick();
        if(host.p.current()==null)host.sources();else host.openClipTools();
        return true;
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        float px=event.getX();
        if(host.p.cuts.isEmpty())return true;
        if(scrollTracks(event))return true;
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            inertia.forceFinished(true);handled=panning=false;
            float y=event.getY()/d;
            clipGesture=px>=52*d&&y>=43&&event.getY()>=mainTop()&&event.getY()<audioTop()-(host.p.music==null?0:23*d);
            pinch=false;gutter=px<52*d&&event.getY()<43*d;onTracks=event.getY()>=43*d;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if(event.getPointerCount()>1){
            pinch=true;sliding=null;dragging=null;invalidate();
            if(moving!=null){moving.start=begin;moving.end=end;moving=null;host.type.glass.invalidate();invalidate();}
        }
        detector.onTouchEvent(event);
        if(clipGesture)taps.onTouchEvent(event);
        if(pinch||handled)return true;
        if(audioTouch(event,px))return true;
        if(slide(event,px))return true;
        if(gutter){if(action==MotionEvent.ACTION_UP&&px<52*d&&event.getY()<43*d&&host.p.current()!=null){if(host.page==5)host.quickLayer();else host.sources();}return true;}
        if(textTouch(event,px))return true;
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                initialX=px; initialScroll=scroll; panning=false; overview=event.getY()<22*d;
                host.pause(); if(onTracks)return true;break;
            case MotionEvent.ACTION_MOVE:
                if(zoom>1&&onTracks){
                    if(!panning&&Math.abs(initialX-px)<5*d)return true;
                    panning=true;
                }
                if(panning){scroll=initialScroll+initialX-px;clamp();invalidate();return true;}break;
            case MotionEvent.ACTION_CANCEL:return true;
            case MotionEvent.ACTION_UP: if(panning)return true;break;
            default:return true;
        }
        long t=(long)(overview?(px-52*d)*host.p.total()/viewWidth():(px-52*d+scroll)/scale());
        if(clipGesture&&action==MotionEvent.ACTION_UP){
            // A tap selects the actual clip under the finger, even beside a cut.
            host.seek(Math.max(0,Math.min(t,host.p.total()-1)));
            performClick();
            return true;
        }
        if(host.pro.snap&&!overview&&videoHit<0){
            long nearest=t,dist=(long)(9*d/scale());
            long at=0;
            for(Clip c:host.p.cuts){if(Math.abs(at-t)<dist){nearest=at;dist=Math.abs(at-t);}at+=c.duration();}
            for(long point:host.p.markers)if(Math.abs(point-t)<dist){nearest=point;dist=Math.abs(point-t);}
            t=nearest;
        }
        host.seek(t);
        if(event.getActionMasked()==MotionEvent.ACTION_UP&&videoHit>=0&&host.p.layerAt(t,videoHit)!=null){
            host.panels[5]=0;host.selectedKey=-1;host.lane=videoHit;host.editing=host.p.layerAt(t,host.lane);host.gotoPage(5);
        }
        return true;
    }
}
