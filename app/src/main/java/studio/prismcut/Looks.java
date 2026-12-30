package studio.prismcut;
import android.widget.LinearLayout;
import static studio.prismcut.Editor.*;
import studio.prismcut.Project.Clip;

/** Shared controls for a selected overlay or the current main shot. */
final class Looks {
    static Layer selected(Editor e){
        return e.page==5&&e.p.layers.contains(e.editing)?e.editing:null;
    }
    static void open(Editor e,int tab){
        if(e.p.current()==null){e.toast("Select a photo or video");return;}
        e.poolOpen=e.studioTools=false;
        e.panels[6]=tab;e.gotoPage(6);
    }
    static void order(Editor e,Layer l,int step){
        String error=LayerOrder.move(e.p,l,step,false);
        if(error!=null){e.toast(error);return;}
        e.change(()->{
            LayerOrder.move(e.p,l,step,true);
            e.lane=l.track;e.editing=l;e.p.hideLayers=false;
            if(e.p.cursor<l.at||e.p.cursor>=l.end())e.p.seek(l.at);
        });
    }
    static void mask(Editor e,Lens m,boolean overlay){
        e.full(e.side,"Shape   ·   "+Lens.shapes[m.shape]+"   ▾",()->e.type.pick("Mask shape",Lens.shapes,
            i->e.change(()->m.preset(i))),ACTIVE);
        if(m.shape==0){
            e.hint(e.side,overlay?"Choose a shape to reveal the layer underneath.":"Outside the shape is black. Use an overlay to reveal another clip.");
            e.full(e.side,"Browse mask presets",()->e.library("Masks"),BUTTON);
            return;
        }
        LinearLayout row=e.row(e.side);
        e.button(row,m.inverse?"Inverted":"Invert",()->e.change(()->m.inverse=!m.inverse),m.inverse?ACTIVE:BUTTON,1);
        e.button(row,"Center",()->e.change(()->m.x=m.y=50),BUTTON,1);
        e.button(row,"Clear",()->e.change(()->m.preset(0)),BUTTON,1);
        e.hint(e.side,m.shape==3?"Drag the preview to move the split.":"Drag to move or pinch to resize in the preview. Release to apply.");
        if(m.shape!=3){
            if(m.shape!=4)e.slider(m.shape==1?"Diameter":"Width",2,220,m.width,v->{m.width=v;if(m.shape==1)m.height=v;});
            if(m.shape!=1)e.slider("Height",2,220,m.height,v->m.height=v);
        }
        e.slider("Feather",0,100,m.feather,v->m.feather=v);
        e.slider("Horizontal position",0,100,m.x,v->m.x=v);
        e.slider("Vertical position",0,100,m.y,v->m.y=v);
        if(m.shape!=1)e.slider("Rotation (°)",-180,180,m.angle,v->m.angle=v);
    }
    static void lighting(Editor e,Lens m){
        LinearLayout row=e.row(e.side);
        e.button(row,"Light presets",()->e.library("Lighting"),ACTIVE,1);
        e.button(row,"Reset light",()->e.change(m::resetLight),BUTTON,1);
        e.slider("Relight  ·  shadow to light",-100,100,m.light,v->m.light=v);
        e.slider("Warmth",-100,100,m.warmth,v->m.warmth=v);
        e.slider("Radius",5,200,m.radius,v->m.radius=v);
        e.slider("Light X",0,100,m.lx,v->m.lx=v);
        e.slider("Light Y",0,100,m.ly,v->m.ly=v);
    }
    static void blur(Editor e,Lens m){
        e.slider("Directional motion blur",0,100,m.blur,v->m.blur=v);
        e.slider("Blur angle (°)",0,180,m.direction,v->m.direction=v);
    }
    static void camera(Editor e,Clip c){
        if(c.still()){e.toast("Select a video to track");return;}
        if(!LocalTools.editable(e,Tracks.MAIN))return;
        if(e.p.hdr||c.turn!=0||c.flipX||c.flipY){e.toast("Use unrotated, unflipped SDR video");return;}
        e.type.pick("Track point · replaces camera keys",new String[]{"Center","Left third","Right third","Top third","Bottom third",
            "Top left","Top right","Bottom left","Bottom right"},i->e.pro.track(c,i));
    }
    static void stabilize(Editor e,Clip c){
        if(c.still()){e.toast("Select a video to stabilize");return;}
        if(e.p.hdr){e.toast("Switch to SDR first");return;}
        e.change(()->c.motionMode=c.motionMode==1?0:1);
    }
    static void motion(Editor e,Clip c){
        if(!c.still()){
            LinearLayout row=e.row(e.side);
            e.button(row,c.motionMode==1?"Stabilize ✓":"Stabilize",()->stabilize(e,c),c.motionMode==1?ACTIVE:BUTTON,1);
            e.button(row,"Smart reframe",()->Reframe.choose(e,c),BUTTON,1);
            e.full(e.side,"Camera tracking   ·   Choose a point",()->camera(e,c),BUTTON);
            e.hint(e.side,"Stabilization crops the edges. Reframing and tracking replace camera keys on clips up to 60 seconds.");
        }
        blur(e,c.lens);
        e.full(e.side,"Browse animations",()->e.library("Animations"),BUTTON);
    }
}
