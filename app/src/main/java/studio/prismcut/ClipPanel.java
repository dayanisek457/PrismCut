package studio.prismcut;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.math.BigDecimal;
import studio.prismcut.Icon.Mark;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

/** Shared by a tap on V1 and the Photo shortcut. Never edits a bin item. */
final class ClipPanel {
    static void photoPicker(Editor e){
        e.header(e.side,"PHOTOS");
        e.hint(e.side,"Tap a photo on the timeline to edit it, or add one to the end.");
        LinearLayout row=e.row(e.side);
        new Icon(e,row,Mark.PLUS,"Add photos",()->e.pick(14),ACTIVE,true);
        if(e.p.current()!=null){
            new Icon(e,row,Mark.MEDIA,"Save frame",e::captureFrame,PANEL,true);
            new Icon(e,row,Mark.CUT,"Edit video",e::openClipTools,PANEL,true);
        }
    }

    static boolean editable(Editor e,Clip c){
        if(e.p.current()!=c){e.toast("Select the clip again");return false;}
        return LocalTools.editable(e,Tracks.MAIN);
    }
    static void edit(Editor e,Clip c,Runnable action){
        if(editable(e,c))e.change(action);
    }

    static void frame(Editor e,Clip c){
        LinearLayout row=e.row(e.side);
        new Icon(e,row,Mark.FIT,"Fit",()->{if(c.fill)edit(e,c,()->c.fill=false);},!c.fill?ACTIVE:PANEL,true)
            .setTooltipText("Show the whole image");
        new Icon(e,row,Mark.FULL,"Fill",()->{if(!c.fill)edit(e,c,()->c.fill=true);},c.fill?ACTIVE:PANEL,true)
            .setTooltipText("Crop edges to fill the frame");
        new Icon(e,row,Mark.ROTATE,"Rotate",()->edit(e,c,()->c.turn=(c.turn+90)%360),PANEL,true)
            .setContentDescription("Rotate 90 degrees");
        new Icon(e,row,Mark.FLIP,"Flip",()->e.type.pick("Flip image",new String[]{"Left to right","Top to bottom","Reset flips"},
            i->edit(e,c,()->{if(i==0)c.flipX=!c.flipX;else if(i==1)c.flipY=!c.flipY;else c.flipX=c.flipY=false;})),
            c.flipX||c.flipY?ACTIVE:PANEL,true);
        if(c.still()){
            e.full(e.side,"Duration   ·   "+seconds(c.duration())+" s    ▾",()->duration(e,c),BUTTON);
        }else{
            e.slider(c.endRate==0?"Speed (%)":"Start speed (%)",25,400,c.speed,v->{
                long start=e.p.start(e.p.selected);
                long source=c.sourceAt(e.p.cursor-start);
                c.speed=v;
                e.p.cursor=start+Math.min(c.duration()-1,c.timelineOffset(source));
            });
        }
        if(!c.animated())e.slider("Zoom (%)",100,300,c.zoom,v->c.zoom=v);
        else if(!c.keys.points.isEmpty())e.full(e.side,"Edit zoom keyframes",()->e.pro.open(1),BUTTON);
        else e.full(e.side,"Edit pan and zoom",()->{e.panels[e.page]=1;e.inspector(true);},BUTTON);
    }

    static String seconds(long ms){return BigDecimal.valueOf(ms,3).stripTrailingZeros().toPlainString();}
    static long millis(String value){
        String s=value.trim().replace(',','.');
        if(!s.matches("[0-9]{0,3}(\\.[0-9]{1,3})?")||s.isEmpty())return -1;
        long ms=new BigDecimal(s).movePointRight(3).longValueExact();
        return ms>=100&&ms<=600000?ms:-1;
    }
    static void duration(Editor e,Clip c){
        if(!editable(e,c)||!c.still())return;
        if(c.endRate!=0){e.toast("Remove the speed ramp before changing duration");return;}
        e.pause();
        EditText field=new EditText(e);
        field.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
        field.setRawInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.setSingleLine();
        field.setContentDescription("Duration in seconds");
        field.setText(seconds(c.duration()));field.selectAll();
        LinearLayout form=new LinearLayout(e);form.setPadding(e.dp(24),e.dp(8),e.dp(24),0);
        form.addView(field,-1,-2);
        AlertDialog dialog=new AlertDialog.Builder(e).setTitle("Photo duration (seconds)")
            .setView(form)
            .setPositiveButton("Apply",null).setNegativeButton("Cancel",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            long ms=millis(field.getText().toString());
            if(ms<0){field.setError("Enter 0.1 to 600 seconds");return;}
            if(c.duration()!=ms)resize(e,c,ms);
            dialog.dismiss();
        });
    }
    static void resize(Editor e,Clip c,long ms){
        if(!c.still()||c.endRate!=0||ms<100||ms>600000||!editable(e,c))return;
        e.change(()->{
            long start=e.p.start(e.p.selected);
            // Keep the source origin of a split still and the playhead inside this clip.
            c.out=c.sourceAt(ms);
            c.length=Math.max(c.length,c.out);
            e.p.seek(Math.max(start,Math.min(e.p.cursor,start+c.duration()-1)));
        });
    }
    static void tools(Editor e,Clip c){
        LinearLayout row=e.row(e.side);
        new Icon(e,row,Mark.COLOR,"Color",()->{e.panels[1]=0;e.gotoPage(1);},PANEL,true);
        new Icon(e,row,Mark.FX,"Retouch",()->Looks.open(e,0),PANEL,true);
        new Icon(e,row,Mark.MASK,"Mask",()->Looks.open(e,1),PANEL,true);
        new Icon(e,row,Mark.LIGHT,"Relight",()->Looks.open(e,2),PANEL,true);
        e.full(e.side,c.fade>0?"Transition  ·  "+Clip.transitions[c.transition]:"Add transition",e::transition,BUTTON);
        e.full(e.side,c.still()?"Photo options   ▾":"Clip options   ▾",()->e.type.pick(c.still()?"Photo options":"Clip options",
            new String[]{"Replace clip","Save frame as PNG","Add photos","Text and captions"},i->{
                if(i==0&&!editable(e,c))return;
                switch(i){
                    case 0->e.pick(44);
                    case 1->e.captureFrame();
                    case 2->e.pick(14);
                    case 3->e.gotoPage(7);
                }
            }),BUTTON);
    }
}
