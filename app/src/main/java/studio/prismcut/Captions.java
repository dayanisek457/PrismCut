package studio.prismcut;
import androidx.media3.effect.CanvasOverlay;
import android.graphics.*;
import android.text.*;
import java.util.*;

/** The same canvas renderer is used by playback, export and the text inspector. */
final class Captions extends CanvasOverlay {
    final List<Title> titles=new ArrayList<>();
    final List<Cue> lines;
    final Title caption;
    final HashMap<String,Typeface> faces=new HashMap<>();
    Captions(Project p,List<Cue> cues){
        super(true);lines=cues;caption=p.caption.copy();
        for(Title t:p.titles)if(!t.hidden)titles.add(t.copy());
    }
    @Override public void onDraw(Canvas canvas,long us){
        canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
        long now=us/1000;
        for(Title t:titles)if(t.visible(now))draw(canvas,t,now,faces,canvas.getWidth(),canvas.getHeight());
        for(Cue q:lines){
            if(q.from>now)break;
            if(q.to<=now)continue;
            caption.start=q.from;caption.end=q.to;caption.text=q.text;
            draw(canvas,caption,now,faces,canvas.getWidth(),canvas.getHeight(),q);break;
        }
    }
    static void draw(Canvas c,Title t,long now,Map<String,Typeface> faces,int w,int h){
        draw(c,t,now,faces,w,h,null);
    }
    static void draw(Canvas c,Title t,long now,Map<String,Typeface> faces,int w,int h,Cue line){
        if(t.text.isEmpty()||t.hidden||t.alpha==0)return;
        float k=t.animate?t.fraction(now):0,px=w*(t.x+(t.endX-t.x)*k)*.01f,py=h*(t.y+(t.endY-t.y)*k)*.01f;
        float em=h*(t.size+(t.endSize-t.size)*k)*.01f,alpha=t.alpha*.01f,scale=1,angle=t.rotation;
        String s=t.upper?t.text.toUpperCase(Locale.ROOT):t.text;
        for(int i=0;i<2;i++){
            int effect=i==0?t.enter:t.exit;if(effect==0)continue;
            float a=t.phase(now,i==1),d=(1-a)*(1-a);
            if(a>=1)continue;
            if(effect==5){
                int count=Math.round(s.codePointCount(0,s.length())*a);
                s=s.substring(0,s.offsetByCodePoints(0,count));if(s.isEmpty())return;
            }else{
                alpha*=a;
                if(effect==2)py+=d*h*.14f;
                if(effect==3)px+=(i==0?-1:1)*d*w*.3f;
                if(effect==4)scale*=1-.55f*d;
                if(effect==6)py-=h*.25f*(1-a)*Math.abs((float)Math.cos(8*a));
                if(effect==7){angle+=d*(i==0?-160:160);scale*=1-.75f*d;}
                if(effect==8){px+=w*(i==0?1:-1)*d;angle-=12*d;}
                if(effect==9)py-=h*.7f*d;
                if(effect==10)scale*=1-.8f*d*(float)Math.cos(11*a);
                if(effect==11){px-=w*.08f*d;py+=h*.08f*d;scale*=1+.15f*d;}
            }
        }
        if(alpha<=0)return;
        TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        Typeface base=Typeface.create(Title.faces[t.font],Typeface.NORMAL);
        if(!t.file.isEmpty()){
            if(!faces.containsKey(t.file))try{faces.put(t.file,Typeface.createFromFile(t.file));}catch(RuntimeException e){faces.put(t.file,base);}
            base=faces.get(t.file);
        }
        p.setTypeface(Typeface.create(base,t.bold?(t.italic?Typeface.BOLD_ITALIC:Typeface.BOLD):(t.italic?Typeface.ITALIC:Typeface.NORMAL)));p.setUnderlineText(t.under);
        p.setLetterSpacing(t.spacing*.01f);p.setTextSize(em);
        Layout.Alignment alignment=t.align==0?Layout.Alignment.ALIGN_NORMAL:t.align==2?Layout.Alignment.ALIGN_OPPOSITE:Layout.Alignment.ALIGN_CENTER;
        int width=Math.max(1,Math.round(w*t.width*.01f));
        // A portrait headline should wrap at spaces before splitting a short word.
        if(w<h&&line==null&&s.length()<=200){
            float longest=0;
            for(String word:s.split("\\s+"))longest=Math.max(longest,p.measureText(word));
            if(longest>width*.96f){
                em*=Math.max(.5f,width*.96f/longest);
                p.setTextSize(em);
            }
        }
        CharSequence display=s;
        if(t.highlight!=0&&line!=null){
            int offset=0;
            for(Cue word:line.words){
                String part=t.upper?word.text.toUpperCase(Locale.ROOT):word.text;
                int start=s.indexOf(part,offset);if(start<0)break;
                offset=start+part.length();
                if(now>=word.from&&now<word.to&&offset>start){
                    SpannableString marked=new SpannableString(s);
                    marked.setSpan(new android.text.style.CharacterStyle(){
                        public void updateDrawState(TextPaint paint){
                            if(paint.getStyle()==Paint.Style.FILL){
                                int opacity=paint.getAlpha();paint.setColor(t.highlight);paint.setAlpha(opacity);
                            }
                        }
                    },start,offset,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    display=marked;break;
                }
            }
        }
        StaticLayout layout=StaticLayout.Builder.obtain(display,0,display.length(),p,width).setIncludePad(false)
            .setLineSpacing(0,1+t.leading*.01f).setAlignment(alignment).build();
        float left=width,right=0;
        for(int n=0;n<layout.getLineCount();n++){left=Math.min(left,layout.getLineLeft(n));right=Math.max(right,layout.getLineRight(n));}
        float pad=em*.24f,hh=layout.getHeight();
        scale*=Math.min(1,h*.94f/(hh+pad*2));
        int save=c.save();
        c.translate(px,py);c.rotate(angle);c.scale(scale,scale);c.translate(-width*.5f,-hh*.5f);
        if(t.shade>0){
            Paint b=new Paint(Paint.ANTI_ALIAS_FLAG);b.setColor(t.box);b.setAlpha(Math.round(alpha*t.shade*2.55f));
            float r=t.round*.01f*em;
            c.drawRoundRect(left-pad,-pad*.65f,right+pad,hh+pad*.65f,r,r,b);
        }
        if(t.outline>0){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(em*t.outline*.02f);p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(t.edge);p.setAlpha(Math.round(alpha*255));layout.draw(c);
        }
        p.setStyle(Paint.Style.FILL);p.setColor(t.ink);p.setAlpha(Math.round(alpha*255));
        if(t.shadow>0)p.setShadowLayer(em*.09f,em*.035f,em*.055f,Color.argb(Math.round(t.shadow*alpha*2.55f),0,0,0));
        layout.draw(c);c.restoreToCount(save);
    }
}
