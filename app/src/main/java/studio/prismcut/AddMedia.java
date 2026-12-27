package studio.prismcut;
import android.app.*;
import android.view.*;
import android.widget.*;
import static studio.prismcut.Editor.*;

/** Choose the destination once, then choose a source. */
final class AddMedia {
    final Editor e;
    final Dialog dialog;
    final LinearLayout body;
    AddMedia(Editor editor,boolean overlay){
        e=editor;e.pause();
        dialog=new Dialog(e,android.R.style.Theme_Material_Dialog_NoActionBar);
        ScrollView scroll=new ScrollView(e);
        body=e.box(false,BG);scroll.addView(body);int p=e.dp(12);body.setPadding(p,p,p,p);
        draw(overlay&&e.p.current()!=null?2:0);
        dialog.setContentView(scroll);dialog.getWindow().setGravity(Gravity.BOTTOM);dialog.show();
        dialog.getWindow().setLayout(Math.min(e.dp(520),e.getResources().getDisplayMetrics().widthPixels),-2);
    }
    void item(String name,Runnable action,int bg){
        e.full(body,name,()->{dialog.dismiss();action.run();},bg);
    }
    void draw(int target){
        boolean layer=target==2;
        body.removeAllViews();
        LinearLayout head=e.row(body);
        e.add(head,e.label("Add media",20,TEXT),0,46,1);
        e.button(head,"Close",dialog::dismiss,BUTTON,0);
        if(e.p.current()!=null){
            LinearLayout tabs=e.row(body);
            String[] labels={"Append","Insert","Overlay","Replace"};
            for(int i=0;i<labels.length;i++){
                int k=i;e.button(tabs,labels[i],()->draw(k),target==k?ACTIVE:PANEL,1).setTextSize(12);
            }
            e.hint(body,target==3?"Replace all of clip "+(e.p.selected+1)+" · "+e.p.current().name:target==0?"Add after the last clip":(layer?"Place over the picture at ":"Split the main track at ")+Timeline.time(e.p.cursor));
        }
        item("Photos and videos",()->e.pick(target==3?44:layer?38:target==1?42:IMPORT),ACCENT);
        item("Stock library",()->{
            Stock stock=new Stock(e,layer);stock.destination=target;stock.show();
        },BUTTON);
        if(!e.p.bin.isEmpty())item("Project media",()->e.type.pick("Choose media",e.p.bin.stream().map(c->c.name).toArray(String[]::new),i->{
            Project.Clip clip=e.p.bin.get(i);
            if(target==3)e.replaceClip(clip,false);else if(layer)e.placeOverlay(clip,false);else e.change(()->{if(target==0)e.p.append(clip);else e.p.insert(clip,false);});
        }),BUTTON);
        item("Record",()->e.recordTo(target),BUTTON);

    }
}
