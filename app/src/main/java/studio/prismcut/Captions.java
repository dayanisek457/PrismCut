package studio.prismcut;
import androidx.media3.effect.CanvasOverlay;
import android.graphics.*;
import java.util.List;

final class Captions extends CanvasOverlay {
    final List<Cue> lines;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    Captions(List<Cue> entries){super(true);lines=entries;ink.setTypeface(Typeface.DEFAULT_BOLD);}
    @Override public void onDraw(Canvas canvas,long us){
        canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
        int w=canvas.getWidth(),h=canvas.getHeight();
        for(Cue cue:lines){
            if(us/1000<cue.from)break;
            if(us/1000>=cue.to)continue;
            float size=h*.047f;ink.setTextSize(size);
            size*=Math.min(1,w*.89f/Math.max(1,ink.measureText(cue.text)));ink.setTextSize(size);
            float mid=w*.5f,y=h*.88f,r=ink.measureText(cue.text)/2+size*.35f;
            ink.setColor(0xc0000000);canvas.drawRoundRect(mid-r,y-size*1.1f,mid+r,y+size*.38f,8,8,ink);
            ink.setColor(Color.WHITE);ink.setTextAlign(Paint.Align.CENTER);canvas.drawText(cue.text,mid,y,ink);break;
        }
    }
}
