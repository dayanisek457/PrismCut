package studio.prismcut;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import studio.prismcut.Project.Clip;

/** Serial correction tree. Cards reflect the actual order and enabled state of the render passes. */
final class Nodes extends HorizontalScrollView {
    final Editor host;final Clip clip;final LinearLayout chain;
    Nodes(Editor e,Clip c){
        super(e);host=e;clip=c;
        chain=e.box(true,0);setBackgroundColor(0xff191919);addView(chain);
        int d=e.dp(1);chain.setPadding(8*d,8*d,8*d,8*d);
        for(int i=0;i<c.nodes.size();i++){
            int index=i;
            View line=new View(e);line.setBackgroundColor(0xff9b9b9b);e.add(chain,line,14,1,0);
            LinearLayout card=e.box(false,i==c.activeNode?0xffff554c:0xff535353);
            card.setPadding(e.dp(2),e.dp(2),e.dp(2),e.dp(2));
            boolean enabled=(c.disabled&(1<<i))==0;
            TextView label=e.label("0"+(i+1)+(enabled?"":"  OFF"),10,Color.WHITE);
            label.setBackgroundColor(0xff303030);e.add(card,label,78,18,0);
            ImageView image=new ImageView(e);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(0xff101010);image.setImageBitmap(e.thumbs.get(c.uri));image.setAlpha(enabled?1f:.3f);
            e.add(card,image,78,44,0);
            card.setOnClickListener(v->{c.selectNode(index);e.inspector(false);});
            card.setOnLongClickListener(v->{e.change(()->c.disabled^=1<<index);return true;});
            e.add(chain,card,-2,-2,0);
        }
        View line=new View(e);line.setBackgroundColor(0xff9b9b9b);e.add(chain,line,14,1,0);
        if(c.nodes.size()<6)e.btn(chain,"＋",()->e.change(c::addNode)).setContentDescription("Add serial node");
        post(()->scrollTo(Math.max(0,c.activeNode*e.dp(96)-getWidth()/2+e.dp(50)),0));
    }
}
