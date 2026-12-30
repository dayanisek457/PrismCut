package studio.prismcut;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import java.util.*;
import studio.prismcut.Icon.Mark;
import studio.prismcut.Project.Clip;
import static studio.prismcut.Editor.*;

/** Shortcuts operate on the selected main clip unless the timeline tab is explicit. */
final class QuickActions {
    final Editor e;
    final Dialog dialog;
    final LinearLayout body,tabs;
    final ScrollView scroll;
    LinearLayout row;
    final Clip clip;
    QuickActions(Editor editor){
        e=editor;clip=e.p.current();
        dialog=new Dialog(e,android.R.style.Theme_Material_NoActionBar);
        body=e.box(false,BG);tabs=e.box(true,BG);scroll=new ScrollView(e);
    }
    void show(){
        if(clip==null){e.toast("Add a photo or video to use Auto");e.sources();return;}
        e.pause();
        LinearLayout shell=e.box(false,BG);int pad=e.dp(e.phone()?10:16);
        shell.setPadding(pad,pad/2,pad,pad);
        LinearLayout head=e.row(shell);
        e.add(head,e.label("Quick actions",19,TEXT),0,44,1);
        e.add(head,e.label("ON DEVICE",11,ACCENT),-2,40,0);
        e.button(head,"Done",dialog::dismiss,BUTTON,0);
        e.add(shell,tabs,-1,-2,0);
        scroll.addView(body);e.add(shell,scroll,-1,0,1);
        select(0);dialog.setContentView(shell);
        Window w=dialog.getWindow();w.setGravity(Gravity.BOTTOM);
        dialog.show();android.util.DisplayMetrics m=e.getResources().getDisplayMetrics();
        w.setLayout(Math.min(m.widthPixels,e.dp(560)),Math.min(e.dp(e.phone()?414:480),(int)(m.heightPixels*.88)));
        e.workspace.enter(shell);
    }
    void card(Mark mark,String name,String hint,Runnable action){
        if(row==null||row.getChildCount()==2)row=e.row(body);
        LinearLayout cell=e.box(false,0);cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setBackground(e.workspace.surface(PANEL));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,e.dp(e.phone()?82:94),1);
        lp.setMargins(e.dp(3),e.dp(3),e.dp(3),e.dp(3));row.addView(cell,lp);
        cell.setFocusable(true);cell.setContentDescription(name+", "+hint);
        cell.setOnClickListener(v->{
            dialog.dismiss();
            if(e.p.current()!=clip){e.toast("Choose the clip again");return;}
            action.run();
        });
        LinearLayout line=e.row(cell);line.setGravity(Gravity.CENTER);
        Icon symbol=new Icon(e,line,mark,name,()->{},ACTIVE,false);
        symbol.setClickable(false);symbol.setFocusable(false);symbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        symbol.setTooltipText(null);symbol.setLayoutParams(new LinearLayout.LayoutParams(e.dp(32),e.dp(30)));
        cell.setPadding(0,e.dp(5),0,0);
        TextView title=e.label(name,14,TEXT),sub=e.label(hint,12,MUTED);
        for(TextView v:new TextView[]{title,sub}){v.setHorizontallyScrolling(false);v.setPadding(e.dp(3),0,e.dp(3),0);v.setGravity(Gravity.CENTER);}
        e.add(cell,title,-1,e.phone()?23:28,0);e.add(cell,sub,-1,e.phone()?19:24,0);
    }
    void select(int tab){
        row=null;body.removeAllViews();tabs.removeAllViews();scroll.scrollTo(0,0);
        String[] names={"Quick edit","Subject","Timeline"};
        for(int i=0;i<names.length;i++){
            int n=i;
            e.button(tabs,names[i],()->{select(n);e.workspace.enter(body);},i==tab?ACTIVE:BG,1).setPadding(0,0,0,0);
        }
        e.header(body,tab==2?"TIMELINE":"MAIN CLIP  "+(e.p.selected+1)+"   /   "+(clip.still()?"PHOTO":"VIDEO"));
        if(tab==0){
            card(Mark.LIGHT,"Auto color","Balance light and tint",()->LocalTools.enhance(e));
            card(Mark.FOCUS,"Smart reframe","Follow the subject",()->Reframe.automatic(e,false));
            card(Mark.PORTRAIT,"Portrait focus","Soften background",()->SmartSubject.start(e,3,false));
            card(Mark.MASK,"Smart mask","Tap a subject",()->SmartSubject.pick(e,4));
            if(!clip.still()){
                card(Mark.AUDIO,"Clean voice","Isolate and enhance",()->LocalTools.applyVoice(e,clip,2));
                card(Mark.SPLIT,"Cut pauses","Review quiet gaps",()->Dialogue.offer(e,clip));
            }else{
                card(Mark.KEY,"Slow zoom","Animate this photo",()->animate(e,clip));
                card(Mark.COLOR,"Color pop","Keep subject in color",()->SmartSubject.start(e,4,false));
            }
        }else if(tab==1){
            card(Mark.FOCUS,"Pick subject","Mask or follow",()->SmartSubject.pick(e,3));
            card(Mark.ADJUST,"Refine mask","Edges and strength",()->{
                if(clip.subject==0)SmartSubject.pick(e,3);else Looks.open(e,0);
            });
            card(Mark.COLOR,"Color pop","Monochrome scene",()->SmartSubject.start(e,4,false));
            card(Mark.LIGHT,"Spotlight","Dim surroundings",()->SmartSubject.start(e,5,false));
            card(Mark.GRID,"Mosaic","Pixelate background",()->SmartSubject.start(e,6,false));
            card(Mark.PHOTO,"Lift subject","Brighten foreground",()->SmartSubject.start(e,7,false));
        }else{
            card(Mark.BOLT,"Smart finish","Color and photo motion",()->finish(e,true));
            card(Mark.COLOR,"Balance shots","Color only",()->finish(e,false));
            card(Mark.KEY,"Animate photos","Slow pan and zoom",()->motion(e));
            card(Mark.COMPARE,"Add fades","Unset transitions",()->fades(e));
            card(Mark.PORTRAIT,"Vertical 9:16","Follow selected clip",()->Reframe.automatic(e,true));
            card(Mark.SPEECH,"Auto captions","Choose audio source",()->e.autoCaptions(clip));
        }
    }
    static boolean available(Clip c){
        return c.still()&&!c.fill&&c.motionMode==0&&!c.animated()&&c.zoom==100&&c.panX==0&&c.panY==0&&c.duration()>=300;
    }
    static void move(Clip c,int index){
        c.motion=true;c.endZoom=112;c.endPanX=index%2==0?6:-6;c.endPanY=0;
    }
    static void withMotion(Editor e,Runnable action){
        if(!e.p.layered()){action.run();return;}
        new android.app.AlertDialog.Builder(e).setTitle("Move photos with overlays?")
            .setMessage("Pan and zoom also move video overlays. Choose Balance shots for color alone.")
            .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->action.run()).show();
    }
    static void animate(Editor e,Clip c){
        if(!available(c)){e.toast("Use a photo without framing or motion, at least 0.3 s long");return;}
        withMotion(e,()->ClipPanel.edit(e,c,()->move(c,e.p.selected)));
    }
    static void motion(Editor e){
        if(e.p.current()==null||!LocalTools.editable(e,Tracks.MAIN))return;
        if(e.p.cuts.stream().noneMatch(QuickActions::available)){e.toast("No unanimated photos to change");return;}
        withMotion(e,()->e.change(()->{int n=0;for(Clip c:e.p.cuts)if(available(c))move(c,n++);}));
    }
    static int fade(Clip c){return c.fade==0&&c.duration()>=500?(int)Math.min(250,c.duration()/6):0;}
    static void fades(Editor e){
        if(e.p.current()==null||!LocalTools.editable(e,Tracks.MAIN))return;
        if(e.p.cuts.stream().noneMatch(c->fade(c)>0)){e.toast("No clips need a fade");return;}
        e.change(()->{for(Clip c:e.p.cuts)if(fade(c)>0){c.transition=0;c.fade=fade(c);}});
    }
    static boolean ungraded(Clip c){
        return c.style==0&&c.lut.isEmpty()&&c.nodes.size()==1&&Arrays.equals(c.grade,new int[Project.COUNT])&&c.disabled==0;
    }
    static void finish(Editor e,boolean motion){
        if(e.p.current()==null||!LocalTools.editable(e,Tracks.MAIN))return;
        if(e.p.hdr){e.toast("Auto color is for SDR projects");return;}
        if(motion&&e.p.cuts.stream().anyMatch(QuickActions::available))withMotion(e,()->balance(e,true));
        else balance(e,false);
    }
    static void balance(Editor e,boolean motion){
        Project source=e.p;
        ArrayList<Clip> shots=new ArrayList<>(source.cuts);
        e.pro.run("Balancing timeline",(stop,progress)->{
            Map<Clip,int[]> grades=new LinkedHashMap<>();
            ArrayList<Clip> photos=new ArrayList<>();int n=0;
            for(Clip c:shots){
                if(stop.get())return null;
                if(ungraded(c)){
                    int[] g=AutoLook.analyze(e,c,stop).grade(null);
                    if(!Arrays.equals(g,new int[Project.COUNT]))grades.put(c,g);
                }
                if(motion&&available(c))photos.add(c);
                progress.accept(++n*100/shots.size());
            }
            return ()->{
                if(source!=e.p||!shots.equals(e.p.cuts)||!LocalTools.editable(e,Tracks.MAIN))return;
                if(grades.isEmpty()&&photos.isEmpty()){e.toast("Already balanced or edited");return;}
                e.release();
                e.change(()->{
                    grades.forEach((c,grade)->{c.addNode();c.replaceGrade(grade);});
                    for(int i=0;i<photos.size();i++)move(photos.get(i),i);
                });
                e.toast(grades.size()+" color adjustments · "+photos.size()+" photo moves · Undo to revert");
            };
        });
    }
}
