package studio.prismcut;
import android.graphics.*;
import java.util.function.Consumer;
import studio.prismcut.Icon.Mark;

/** Library cards edit just one family of settings on the selected layer. */
final class LensPacks {
    record Light(String name,int power,int x,int y,int radius,int warmth){
        void apply(Lens m){m.light=power;m.lx=x;m.ly=y;m.radius=radius;m.warmth=warmth;}
        void draw(Canvas canvas,Paint paint,int w,int h){
            int color=power<0?0xff050611:warmth>25?0xffffad55:warmth< -25?0xff86dfff:0xfffff8dd;
            canvas.drawColor(power<0?0xff776a67:0xff272438);
            paint.setShader(new RadialGradient(w*x*.01f,h*y*.01f,radius*h*.013f,color,color&0xffffff,Shader.TileMode.CLAMP));
            canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
        }
    }
    static final Light[] lights={
        new Light("Window left",48,6,36,90,8),new Light("Window right",48,94,36,90,8),
        new Light("Soft portrait",34,50,37,62,18),new Light("Center stage",82,50,50,38,5),
        new Light("Sunrise",75,23,78,100,95),new Light("Late afternoon",60,86,24,90,72),
        new Light("Blue hour",46,15,12,100,-85),new Light("Moonbeam",58,78,10,72,-64),
        new Light("Desk lamp",77,28,62,45,68),new Light("Icy rim",90,100,50,44,-90),
        new Light("Lift shadows below",30,50,100,90,0),new Light("Skylight",38,50,0,85,-20),
        new Light("Darken sky", -68,50,0,88,0),new Light("Darken foreground",-58,50,96,80,0),
        new Light("Left shadow",-80,0,52,84,0),new Light("Right shadow",-80,100,52,84,0),
        new Light("Candle pool",63,45,77,27,90),new Light("Cloud cover",24,49,32,115,-12),
        new Light("Stage right",87,79,43,29,12),new Light("Projector",61,51,54,51,-37),
        new Light("Cold floor",52,54,91,69,-78),new Light("Sun flare",96,98,8,50,80),
        new Light("Shade the center",-42,50,50,47,0),new Light("Warm rim",76,1,44,34,72)};
    static void apply(Editor e,int tab,Consumer<Lens> edit){
        Layer l=Looks.selected(e);
        if(!LocalTools.editable(e,l==null?Tracks.MAIN:Tracks.video(l.track)))return;
        if(l!=null){
            e.panels[5]=tab==1?2:3;
            if(tab!=1){
                String section=tab==2?"Relight":"Motion blur";
                if(e.prefs.getBoolean("details",false))e.sections.remove(section);else e.sections.add(section);
            }
            e.change(()->{
                edit.accept(l.clip.lens);
                if(e.p.cursor<l.at||e.p.cursor>=l.end())e.p.seek(l.at);
            });
        }else{
            e.panels[6]=tab;e.page=6;e.poolOpen=e.expanded=e.studioTools=false;
            e.change(()->edit.accept(e.p.current().lens));
        }
    }
    // Draw sample silhouettes instead of relying on the device's symbol fonts.
    static void silhouette(Canvas c,Paint p,int w,int h,int shape){
        c.save();c.translate(w*.5f,h*.52f);c.scale(h*.37f,h*.37f);
        p.setColor(0xff424052);c.drawRoundRect(-1.9f,-1,1.9f,1,.15f,.15f,p);
        c.clipRect(-1.9f,-1,1.9f,1);p.setColor(0xffffb38c);
        switch(shape){
            case 1->c.drawCircle(0,0,.91f,p);
            case 2->c.drawRect(-1.34f,-.78f,1.34f,.78f,p);
            case 3,12->c.drawRect(-2,-1,2,0,p);
            case 4->c.drawRect(-2,-.33f,2,.33f,p);
            case 5->{c.rotate(45);c.drawRect(-.68f,-.68f,.68f,.68f,p);}
            case 6->{
                Path path=new Path();path.moveTo(0,.95f);
                path.cubicTo(-1.9f,-.37f,-.63f,-1.47f,0,-.55f);
                path.cubicTo(.63f,-1.47f,1.9f,-.37f,0,.95f);c.drawPath(path,p);
            }
            case 7->{
                Path path=new Path();path.moveTo(0,-1);
                for(int i=1;i<10;i++){
                    double a=i*Math.PI/5,r=i%2==0?1:.4;
                    path.lineTo((float)(r*Math.sin(a)),(float)(-r*Math.cos(a)));
                }
                path.close();c.drawPath(path,p);
            }
            case 8->c.drawRoundRect(-1.2f,-.86f,1.2f,.86f,.3f,.3f,p);
            case 9->c.drawOval(-1.43f,-.8f,1.43f,.8f,p);
            case 10->c.drawRect(-2,-1,0,1,p);
            case 11->c.drawRect(0,-1,2,1,p);
            case 13->c.drawRect(-2,0,2,1,p);
            case 14->{c.rotate(45);c.drawRect(-3,-3,3,0,p);}
            case 15->c.drawRect(-2,-.57f,2,.57f,p);
            case 16->{
                p.setShader(new RadialGradient(0,0,1.4f,0xffffb38c,0x00ffb38c,Shader.TileMode.CLAMP));
                c.drawCircle(0,0,1.4f,p);p.setShader(null);
            }
            case 18,19->c.drawCircle(shape==18?-1.19f:1.19f,-.37f,.48f,p);
            case 20,21->{c.rotate(shape==20?30:-30);c.drawRect(-3,-.25f,3,.25f,p);}
            case 22->{c.drawRect(-2,-1,2,1,p);p.setColor(0xff424052);c.drawCircle(0,0,.7f,p);}
            case 23->c.drawRoundRect(-1.36f,.42f,1.36f,.94f,.1f,.1f,p);
            case 17->c.drawOval(-.57f,-.98f,.57f,.98f,p);
        }
        c.restore();
    }
    static void catalog(CreativeHub hub){
        Editor e=hub.e;
        for(int i=1;i<Lens.shapes.length;i++){
            int k=i;
            hub.add("Masks",Lens.shapes[k],"mask shape crop cutout",Mark.LAYERS,
                ()->apply(e,1,m->m.preset(k))).mask=k;
        }
        String[] names={"Left half","Right half","Top half","Bottom half","Diagonal split","Wide cinema","Soft spotlight","Portrait oval",
            "Top left bubble","Top right bubble","Diagonal band","Reverse band","Circle cutout","Lower third window"};
        for(int i=0;i<names.length;i++){
            int k=i;
            hub.add("Masks",names[k],"mask split screen crop",Mark.LAYERS,()->apply(e,1,m->{
                m.preset(k<5?3:k==5?4:k==6?1:9);
                if(k<5){m.angle=new int[]{-90,90,0,180,45}[k];m.feather=0;}
                if(k==5){m.height=58;m.feather=0;}
                if(k==6){m.width=m.height=86;m.feather=75;}
                if(k==7){m.width=65;m.height=110;}
                if(k==8||k==9){m.preset(1);m.width=m.height=30;m.y=22;m.x=k==8?20:80;}
                if(k==10||k==11){m.preset(4);m.angle=k==10?30:-30;m.height=25;}
                if(k==12){m.preset(1);m.inverse=true;}
                if(k==13){m.preset(8);m.width=78;m.height=24;m.y=80;}
            })).mask=k+10;
        }
        for(Light light:lights)hub.add("Lighting",light.name,"relight light studio exposure",Mark.FX,
            ()->apply(e,2,light::apply)).light=light;
        String[] blur={"Soft horizontal","Soft vertical","Soft diagonal","Soft reverse","Speed lines","Falling streaks","Whip down","Whip up"};
        for(int i=0;i<blur.length;i++){
            int k=i;
            hub.add("Effects",blur[k],"motion blur directional speed",Mark.FX,()->apply(e,3,m->{
                m.direction=new int[]{0,90,45,135}[k%4];m.blur=k<4?26:85;
            })).glyph=new String[]{"↔","↕","⤡","⤢"}[i%4];
        }
        hub.tool("Retouch","skin smoothing opacity",Mark.PHOTO,()->Looks.open(e,0));
        hub.tool("Stabilize","shake stabilization camera",Mark.PRECISION,()->Looks.stabilize(e,e.p.current()));
        hub.tool("Camera tracking","track point follow motion",Mark.KEY,()->Looks.camera(e,e.p.current()));
        hub.tool("Layer order","bring forward backward front back overlay",Mark.LAYERS,()->{e.panels[5]=0;e.gotoPage(5);});
    }
}
