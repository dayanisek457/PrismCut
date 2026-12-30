package studio.prismcut;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import studio.prismcut.Icon.Mark;
import static studio.prismcut.Editor.*;

/** A device preference. No project data or undo entries belong to this class. */
final class Workspace {
    static final int LITE=0,BALANCED=1,STUDIO=2;
    static final String[] names={"Lite","Balanced","Studio"};
    static final String[] details={
        "Larger preview, templates and one-tap edits.",
        "Everyday editing with the full set of tools.",
        "Precision trimming, keyframes and a tablet side dock."
    };
    static final int[] accents={0xff5fe2c9,ACCENT,0xffb7a3ff};
    static final Mark[] marks={Mark.BOLT,Mark.ADJUST,Mark.PRECISION};
    final Editor e;
    int mode=BALANCED;
    ScrollView rail;
    LinearLayout dock,quickRow;
    Workspace(Editor e){this.e=e;}
    int accent(){return accents[mode];}
    boolean lite(){return mode==LITE;}
    boolean studio(){return mode==STUDIO;}
    boolean precision(){return e.studioTools||studio();}
    void setup(){
        mode=e.prefs.getInt("workspace",BALANCED);
        if(mode<0||mode>STUDIO)mode=BALANCED;
        rail=new ScrollView(e);dock=e.box(false,BG);
        rail.addView(dock);rail.setVerticalScrollBarEnabled(false);
        e.add(e.center,rail,72,-1,0);rail.setVisibility(View.GONE);
    }
    void select(int next){
        if(next==mode||next<0||next>STUDIO||e.busy)return;
        mode=next;
        e.prefs.edit().putInt("workspace",mode).apply();
        transport();
        e.studioTools=e.showInspector=e.poolOpen=false;
        e.panels[0]=0;
        e.strip.scrollTo(0,0);
        e.home();
        enter(e.bottom);enter(e.strip);
    }
    void settings(LinearLayout list,Runnable changed){
        e.header(list,"EDITING WORKSPACE");
        LinearLayout row=e.row(list);
        for(int i=0;i<names.length;i++){
            int next=i;
            Icon tile=new Icon(e,row,marks[i],names[i],()->{
                if(mode==next)return;
                select(next);changed.run();
            },mode==i?ACTIVE:PANEL,true);
            tile.getLayoutParams().height=e.dp(e.phone()?50:60);
        }
        e.hint(list,details[mode]);
    }
    void enter(View v){
        v.animate().cancel();v.setTranslationY(0);v.setAlpha(1);
        if(v.getVisibility()!=View.VISIBLE||!ValueAnimator.areAnimatorsEnabled()||
            !e.prefs.getBoolean("uiMotion",true))return;
        v.setTranslationY(e.dp(8));v.setAlpha(.65f);
        v.animate().translationY(0).alpha(1).setDuration(155)
            .setInterpolator(new DecelerateInterpolator()).start();
    }
    static int tint(int base,int color,float opacity){
        return Color.rgb((int)(Color.red(base)*(1-opacity)+Color.red(color)*opacity),
            (int)(Color.green(base)*(1-opacity)+Color.green(color)*opacity),
            (int)(Color.blue(base)*(1-opacity)+Color.blue(color)*opacity));
    }
    Drawable surface(int bg){
        int a=accent();
        int fill=bg==ACTIVE?tint(PANEL,a,.15f):bg==ACCENT?a:bg;
        GradientDrawable g=new GradientDrawable();
        if(bg!=0){
            g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            g.setColors(new int[]{tint(fill,Color.WHITE,bg==ACCENT?.12f:.027f),fill});
            g.setStroke(Math.max(1,e.dp(1)),bg==ACTIVE?(a&0xffffff)|0x55000000:0x0cffffff);
        }else g.setColor(0);
        g.setCornerRadius(e.dp(studio()?7:lite()?14:10));
        return new RippleDrawable(ColorStateList.valueOf(0x41000000|(a&0xffffff)),g,null);
    }
    boolean singleRow(){
        var c=e.getResources().getConfiguration();
        return lite()&&e.phone()&&c.screenWidthDp<=c.screenHeightDp;
    }
    void transport(){
        LinearLayout t=e.transport;
        t.removeAllViews();
        e.clock=e.label("",12,accent());e.clock.setTypeface(android.graphics.Typeface.MONOSPACE);
        e.add(t,e.clock,-2,40,0);
        quickRow=null;
        if(!singleRow()||e.getResources().getConfiguration().screenWidthDp>=385)
            e.icon(t,Mark.START,"Go to start",()->e.seek(0));
        boolean arrows=!lite()&&(e.getResources().getConfiguration().screenWidthDp>=310);
        if(arrows)e.icon(t,Mark.BACK,"Previous frame",()->e.seek(e.p.cursor-frame()));
        e.play=new Icon(e,t,Mark.PLAY,"Play or pause",e::toggle,ACCENT,false);
        if(arrows)e.icon(t,Mark.FORWARD,"Next frame",()->e.seek(e.p.cursor+frame()));
        e.icon(t,Mark.FULL,"Toggle panels",()->{e.expanded=!e.expanded;e.layoutPanels();e.navigation();e.inspector(false);});
        if(singleRow()){
            quickRow=e.box(true,0);
            e.add(t,quickRow,0,40,1);
            new Icon(e,quickRow,Mark.BOLT,"Auto",e::quick,ACTIVE,true);
            new Icon(e,quickRow,Mark.SPLIT,"Split",()->e.cut(0),0,true);
            new Icon(e,quickRow,Mark.MORE,"Clip",e::clipMenu,0,true);
            for(int i=0;i<3;i++)quickRow.getChildAt(i).getLayoutParams().height=e.dp(40);
        }
        e.updateTime();
    }
    int frame(){return Math.round(1000f/(e.p.fps>0?e.p.fps:30));}
    void target(int k){
        if(k==6){e.library(lite()?"Templates":"All");return;}
        if(k==e.page&&(k!=8||e.pro.mode==1)){e.home();return;}
        e.poolOpen=e.showInspector=e.studioTools=false;
        if(k==8)e.pro.open(1);else e.gotoPage(k);
    }
    void navigation(int width){
        if(quickRow!=null)quickRow.setVisibility(!e.expanded&&e.page==0&&!precision()&&e.p.current()!=null?View.VISIBLE:View.GONE);
        boolean vertical=studio()&&width>=920&&width>e.getResources().getConfiguration().screenHeightDp&&!e.expanded;
        rail.setVisibility(vertical?View.VISIBLE:View.GONE);
        e.bottom.setVisibility(vertical?View.GONE:View.VISIBLE);
        e.bottom.getLayoutParams().height=e.dp(e.phone()?(lite()?48:44):lite()?60:52);
        dock.removeAllViews();
        LinearLayout parent=vertical?dock:e.bottom;
        int[] pages=lite()?new int[]{0,7,6,2,-1}:
            studio()&&(vertical||width>=540)?new int[]{0,8,7,5,6,2,1,-1}:
            studio()?new int[]{0,8,5,2,1,-1}:
            width<540?new int[]{0,7,5,6,2,-1}:new int[]{0,7,5,6,2,1,-1};
        String[] names={"Edit","Color","Audio","Export","Photo","Layers",lite()?"Templates":"Library","Text","Keys"};
        Mark[] marks={Mark.CUT,Mark.COLOR,Mark.AUDIO,Mark.EXPORT,Mark.PHOTO,Mark.LAYERS,Mark.GRID,Mark.TEXT,Mark.KEY};
        int selected=e.page==4||e.page==6||e.page==8&&e.pro.mode!=1?0:e.page;
        boolean other=true;
        for(int k:pages)if(k==selected)other=false;
        for(int k:pages){
            Icon item=new Icon(e,parent,k<0?Mark.MORE:marks[k],k<0?"More":names[k],
                ()->{if(k<0)e.moreTools();else target(k);},(k<0?other:selected==k)?ACTIVE:0,true);
            if(vertical)item.setLayoutParams(new LinearLayout.LayoutParams(-1,e.dp(56)));
            else item.getLayoutParams().height=e.dp(e.phone()?(lite()?44:42):lite()?56:48);
        }
    }
}
