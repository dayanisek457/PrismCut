package studio.prismcut;
import android.app.AlertDialog;
import android.widget.*;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.PANEL;

/** Editable local packs. No flattened artwork or external fonts. */
final class LibraryPacks {
    static final String[] cameras={"Slow push","Zoom out","Pan left","Pan right","Tilt up","Tilt down","Push northeast","Pull southwest",
        "Detail push","Wide reveal","Drift northwest","Drift southeast","Drift southwest","Diagonal sweep","Rise and widen","Downward push"};
    static final int[][] poses={
        {100,0,0,120,0,0},{135,0,0,100,0,0},{125,20,0,125,-20,0},{125,-20,0,125,20,0},
        {125,0,20,125,0,-20},{125,0,-20,125,0,20},{100,0,0,135,25,-25},{135,25,-25,100,0,0},
        {100,0,0,175,0,0},{175,0,0,100,0,0},{105,0,0,142,-25,-25},{110,0,0,145,30,30},{100,0,0,138,-26,26},{148,-35,26,148,35,-26},{160,0,42,110,0,-8},{105,0,0,140,0,32}};
    static void camera(Clip c,int k){
        int[] p=poses[k];c.motion=true;c.zoom=p[0];c.panX=p[1];c.panY=p[2];
        c.endZoom=p[3];c.endPanX=p[4];c.endPanY=p[5];
    }
    static final String[] badges={"LIVE","NEW","ON AIR","REPLAY","SOLD OUT","WATCH","PART 01","BREAKING","VLOG","WOW!","REC","NEXT →"};
    static final int[] colors={0xffef4050,0xfffdcc51,0xff7a4be5,0xff2466e7,0xfffd6a43,0xff96fdd6,0xffe6f4ff,0xff90182a,0xfffca0d5,0xfffbef32,0xffd02026,0xff0d6258};
    static Title badge(int k,long start,long end){
        Title t=new Title(badges[k],start,end).preset(7);
        t.ink=(k==0||k==2||k==3||k==7||k>=10)?-1:0xff11131c;t.box=colors[k];
        t.round=k%3==0?75:8;t.size=7;t.enter=new int[]{4,10,3,6}[k%4];t.exit=1;
        t.rotation=k%3==1?-7:0;t.spacing=4;t.shadow=0;return t;
    }
    static final String[] sets={"Travel postcard","News update","Episode opener","Location tag","Chapter break","End screen","Interview",
        "Product drop","Scoreboard","Recipe card","Did you know?","Event invitation","Tutorial step","Studio credits","Price tag"};
    static final String[] headline={"Lisbon","Today","Behind the scenes","Old town","Chapter 01","Thanks for watching","Your name",
        "New arrival","2 — 1","Lemon tart","Did you know?","Doors open","Step 01","Directed by","From €29"};
    static final String[] subtitle={"A weekend away","News in brief","Episode 01","Day 02","A new beginning","See you next time","Guest speaker",
        "Available today","Final score","Serves four","Here is why","Saturday at 7","Prepare your tools","Your name","Limited edition"};
    static Title[] pair(int k,String a,String b,long start,long end){
        boolean low=k==1||k==3||k==6||k==8||k==12||k==14;
        Title top=new Title(a,start,end).preset(new int[]{3,7,1,11,12,4,2,7,1,3,4,12,2,5,11}[k]);
        Title bottom=new Title(b,start+Math.min(180,(end-start)/4),end).preset(new int[]{8,10,9,10,8,3,10,5,7,0,11,9,5,3,7}[k]);
        top.y=top.endY=low?69:43;bottom.y=bottom.endY=low?84:60;
        top.size=top.endSize=low?7:9;bottom.size=bottom.endSize=5;top.align=bottom.align=1;
        top.exit=bottom.exit=1;return new Title[]{top,bottom};
    }
    static void create(Editor e,int k){
        if(!LocalTools.editable(e,Tracks.TEXT))return;
        LinearLayout form=e.box(false,PANEL);EditText a=new EditText(e),b=new EditText(e);
        for(EditText v:new EditText[]{a,b}){
            v.setSingleLine();v.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
            v.setText(v==a?headline[k]:subtitle[k]);v.setSelectAllOnFocus(true);e.add(form,v,-1,52,0);
        }
        new AlertDialog.Builder(e).setTitle(sets[k]).setView(form).setNegativeButton("Cancel",null)
            .setPositiveButton("Add two layers",(d,i)->{
                String first=a.getText().toString().trim(),second=b.getText().toString().trim();
                if(first.isEmpty()||second.isEmpty()){e.toast("Fill in both lines");return;}
                long at=e.type.startTime();e.type.place(pair(k,first,second,at,e.type.endTime(at)));
            }).show();
    }
}
