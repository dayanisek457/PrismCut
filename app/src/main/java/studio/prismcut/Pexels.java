package studio.prismcut;
import android.app.*;
import android.content.SharedPreferences;
import android.widget.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import static studio.prismcut.Editor.*;

final class Pexels {
    static final String TEST="https://api.pexels.com/v1/search?query=nature&per_page=1";
    static final String ALIAS="PrismCut.Pexels";
    static String raw(String pasted){
        String s=pasted.trim().replaceAll("[\\u200b\\ufeff]","").replaceAll("^[\"']|[\"']$","").trim();
        return Stock.normalize(s).replaceAll("^[\"']|[\"']$","");
    }
    static void request(String url,String value,OutputStream out)throws Exception{
        if(!url.startsWith("https://api.pexels.com/v1/")&&!url.startsWith("https://api.pexels.com/videos/"))throw new IOException();
        String key=raw(value);
        if(key.isEmpty()||!key.matches("[!-~]+"))throw new IOException("HTTP 401");
        Stock.fetch(url,key,out,8000000,new AtomicBoolean(),n->{});
    }
    static void setup(Editor e,Runnable done){
        SharedPreferences prefs=Stock.prefs(e,"Pexels");
        boolean saved=prefs.contains("secret");
        LinearLayout l=e.box(false,PANEL);
        EditText token=new EditText(e);token.setInputType(129);token.setSingleLine();
        token.setHint(saved?"Leave blank to test saved key":"Paste Pexels API key");
        token.setTextColor(TEXT);token.setHintTextColor(MUTED);e.add(l,token,-1,50,0);
        TextView info=e.label("Tests a single nature photo before saving.",13,MUTED);info.setSingleLine(false);e.add(l,info,-1,68,0);
        AlertDialog d=new AlertDialog.Builder(e).setTitle("Pexels").setView(l).setNegativeButton("Close",null).create();
        TextView test=e.button(e.row(l),"Test and save",()->{},ACCENT,1);
        LinearLayout links=e.row(l);
        e.button(links,"Get key",()->Stock.link(e,"https://www.pexels.com/api/"),BUTTON,1);
        if(saved)e.button(links,"Forget",()->{AgentKey.forget(prefs,ALIAS);d.dismiss();done.run();},BUTTON,1);
        test.setOnClickListener(v->{
            String input=raw(token.getText().toString());
            if(!saved&&input.isEmpty()){info.setText("Paste your key first.");return;}
            info.setText("Checking with Pexels…");test.setEnabled(false);token.setEnabled(false);links.setVisibility(android.view.View.GONE);
            e.io.execute(()->{
                try{
                    String key=input.isEmpty()?raw(AgentKey.read(prefs,ALIAS)):input;
                    ByteArrayOutputStream data=new ByteArrayOutputStream();
                    request(TEST,key,data);
                    new JSONObject(data.toString("UTF-8")).getJSONArray("photos");
                    e.ui.post(()->{
                        if(!d.isShowing()||e.isDestroyed())return;
                        try{
                            AgentKey.save(prefs,key,ALIAS);
                            if(!key.equals(AgentKey.read(prefs,ALIAS)))throw new IOException();
                            d.dismiss();e.toast("Pexels verified · Photo search passed");done.run();
                        }catch(Exception err){info.setText("Photo search passed, but local key storage failed.");test.setEnabled(true);token.setEnabled(true);}
                    });
                }catch(Exception err){e.ui.post(()->{
                    if(!d.isShowing())return;
                    info.setText(Stock.error(err,"Pexels")+" No changes saved.");test.setEnabled(true);token.setEnabled(true);links.setVisibility(android.view.View.VISIBLE);
                });}
            });
        });
        d.show();
    }
}
