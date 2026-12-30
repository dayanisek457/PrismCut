package studio.prismcut;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import static studio.prismcut.Editor.*;

/** Monoline glyphs drawn on a 24 unit grid. Each button also carries a spoken name. */
final class Icon extends View {
    enum Mark {
        BOLT("14 2 4 14 11 14 10 22 20 9 13 9 14 2"),
        GRID("3 3 10 3 10 10 3 10 3 3/14 3 21 3 21 10 14 10 14 3/3 14 10 14 10 21 3 21 3 14/14 17.5 21 17.5/17.5 14 17.5 21"),
        FOCUS("3 9 3 4 8 4/16 4 21 4 21 9/3 15 3 20 8 20/16 20 21 20 21 15",12,12,4),
        PORTRAIT("6 2 18 2 18 22 6 22 6 2/9 17 10 14 14 14 15 17",12,9,2),
        FIT("2 5 22 5 22 19 2 19 2 5/7 5 7 19/17 5 17 19"),
        ROTATE("3 10 5 6 9 3 14 3 18 5 21 9 21 14 18 19 14 21 9 21 5 18/3 4 3 10 9 10"),
        FLIP("12 2 12 6/12 10 12 14/12 18 12 22/8 5 2 18 8 18 8 5/16 5 22 18 16 18 16 5"),
        ADJUST("3 7 6 7/10 7 21 7/3 17 14 17/18 17 21 17",8,7,2,16,17,2),
        MASK("3 3 17 3 17 8/3 3 3 17 8 17",15,15,7),
        LIGHT("12 2 12 4/12 20 12 22/2 12 4 12/20 12 22 12/5 5 6 6/18 18 19 19/5 19 6 18/18 6 19 5",12,12,5),
        MIC("5 10 5 12 7 16 12 18 17 16 19 12 19 10/12 18 12 22/9 22 15 22/9 5 10 3 14 3 15 5 15 12 14 14 10 14 9 12 9 5"),
        SPEECH("3 4 21 4 21 17 11 17 6 21 6 17 3 17 3 4/7 8 17 8/7 12 14 12"),
        HOME("3 10 12 3 21 10 21 21 14 21 14 14 10 14 10 21 3 21 3 10"),
        AGENT("10 4 12.5 10 19 13 12.5 15.5 10 22 7.5 15.5 1 13 7.5 10 10 4/19 1 19 7/16 4 22 4"),
        PRECISION("4 3 4 21/20 3 20 21/7 12 17 12/10 9 7 12 10 15/14 9 17 12 14 15"),
        KEY("12 2 22 12 12 22 2 12 12 2/8 12 16 12/12 8 12 16"),
        MORE("",5,12,1,12,12,1,19,12,1),
        MEDIA("3 4 21 4 21 20 3 20 3 4/3 16 9 10 14 15 17 12 21 16/16 8 16 8"),
        PLUS("4 12 20 12/12 4 12 20"),
        UNDO("8 4 2 10 8 16/3 10 15 10 19 11 21 14 21 17 19 20"),
        REDO("16 4 22 10 16 16/21 10 9 10 5 11 3 14 3 17 5 20"),
        PANEL("3 4 21 4 21 20 3 20 3 4/14 4 14 20/17 8 18 8/17 12 18 12"),
        COMPARE("12 2 12 22/8 5 3 5 3 19 8 19/16 5 21 5 21 19 16 19/16 10 20 6/16 16 20 12"),
        EXPORT("3 14 3 20 21 20 21 14/12 15 12 2/6 8 12 2 18 8"),
        PHOTO("2 7 7 7 9 4 15 4 17 7 22 7 22 20 2 20 2 7",12,13,4),
        CUT("3 5 21 5 21 19 3 19 3 5/7 5 7 19/17 5 17 19/3 10 7 10/3 14 7 14/17 10 21 10/17 14 21 14"),
        COLOR("",12,8,5,8,15,5,16,15,5),
        AUDIO("3 11 3 14/7 7 7 17/12 3 12 21/17 6 17 18/21 10 21 14"),
        TEXT("4 7 4 4 20 4 20 7/12 4 12 20/8 20 16 20"),
        LAYERS("2 8 12 3 22 8 12 13 2 8/2 12 12 17 22 12/2 16 12 21 22 16"),
        FX("3 20 15 8 17 10 5 22 3 20/6 2 6 10/2 6 10 6/19 14 19 20/16 17 22 17/17 2 17 5/15.5 3.5 18.5 3.5"),
        TRIM_IN("6 3 6 21/2 6 20 6 20 18 2 18/11 10 14 12 11 14"),
        SPLIT("8 8 21 20/8 16 21 4",6,6,3,6,18,3),
        TRIM_OUT("18 3 18 21/22 6 4 6 4 18 22 18/13 10 10 12 13 14"),
        LEFT("11 5 4 12 11 19/4 12 21 12"),
        RIGHT("13 5 20 12 13 19/3 12 20 12"),
        COPY("16 8 16 3 3 3 3 16 8 16/8 8 21 8 21 21 8 21 8 8/11 14.5 18 14.5/14.5 11 14.5 18"),
        DELETE("3 6 21 6/9 6 9 3 15 3 15 6/6 6 7 21 17 21 18 6/10 10 10 17/14 10 14 17"),
        FREEZE("12 2 12 22/3 7 21 17/3 17 21 7/9 4 12 7 15 4/9 20 12 17 15 20/3 11 7 9 7 5/17 5 17 9 21 11/3 13 7 15 7 19/17 19 17 15 21 13"),
        EXTRACT("3 6 3 18/7 9 7 15/11 4 11 20/18 5 18 19/14 15 18 19 22 15"),
        MARK("6 3 18 3 18 21 12 16 6 21 6 3"),
        NEXT("4 3 12 3 12 18 8 15 4 18 4 3/17 8 21 12 17 16"),
        OUT("16 16 22 22/6 10 14 10",10,10,7),
        IN("16 16 22 22/6 10 14 10/10 6 10 14",10,10,7),
        START("5 4 5 20/19 5 9 12 19 19 19 5"),
        BACK("16 5 8 12 16 19"),FORWARD("8 5 16 12 8 19"),
        PLAY("6 4 20 12 6 20 6 4"),PAUSE("8 5 8 19/16 5 16 19"),
        FULL("3 9 3 3 9 3/15 3 21 3 21 9/3 15 3 21 9 21/15 21 21 21 21 15"),
        ALIGN_LEFT("3 5 21 5/3 10 15 10/3 15 21 15/3 20 13 20"),
        CENTER("3 5 21 5/6 10 18 10/3 15 21 15/7 20 17 20"),
        ALIGN_RIGHT("3 5 21 5/9 10 21 10/3 15 21 15/11 20 21 20"),
        EYE("2 12 6 7 12 5 18 7 22 12 18 17 12 19 6 17 2 12",12,12,3);
        final Path path=new Path();
        Mark(String lines,int... circles){
            if(!lines.isEmpty())for(String line:lines.split("/")){
                String[] xy=line.split(" ");
                path.moveTo(Float.parseFloat(xy[0]),Float.parseFloat(xy[1]));
                for(int i=2;i<xy.length;i+=2)path.lineTo(Float.parseFloat(xy[i]),Float.parseFloat(xy[i+1]));
            }
            for(int i=0;i<circles.length;i+=3)path.addCircle(circles[i],circles[i+1],circles[i+2],Path.Direction.CW);
        }
    }
    Mark mark;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final String label;
    final boolean compact;
    Icon(Editor e,LinearLayout row,Mark mark,String name,Runnable action,int bg,boolean tab){
        super(e);compact=e.phone();this.mark=mark;label=tab?name:null;
        setTooltipText(name);setContentDescription(name);setFocusable(true);setSelected(bg==ACTIVE);
        setOnClickListener(v->action.run());
        setBackground(e.workspace.surface(bg));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(tab?0:e.dp(compact?39:42),e.dp(tab?(compact?42:48):(compact?36:40)),tab?1:0);
        lp.setMargins(e.dp(1),0,e.dp(1),0);row.addView(this,lp);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(bg==ACTIVE?e.workspace.accent():bg==ACCENT?BG:TEXT);
        paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    }
    @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
    @Override protected void onDraw(Canvas c){
        float d=getResources().getDisplayMetrics().density;
        float size=(compact?19:22)*d;
        boolean caption=label!=null&&getWidth()>(compact?40:46)*d;
        float inset=(getHeight()-(compact?42:48)*d)/2;
        c.save();c.translate((getWidth()-size)/2,caption?inset+5*d:(getHeight()-size)/2);c.scale(size/24,size/24);
        paint.setStyle(mark==Mark.PLAY?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeWidth(mark==Mark.PAUSE?4:1.9f);c.drawPath(mark.path,paint);c.restore();
        if(caption){
            float font=(compact?10:11)*d;paint.setTextSize(font);paint.setStyle(Paint.Style.FILL);
            float width=getWidth()-4*d,measured=paint.measureText(label);
            if(measured>width)paint.setTextSize(Math.max(9*d,font*width/measured));
            c.drawText(label,getWidth()/2f,inset+(compact?35:40)*d,paint);
        }
    }
}
