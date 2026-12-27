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
        String s=pasted.replaceAll("[\\u200b-\\u200f\\ufeff\\u2060\\u00a0]","").trim();
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)authorization:\\s*([^\\r\\n\"']+)").matcher(s);
        if(m.find())s=m.group(1);
        return s.trim().replaceAll("^[\"']|[\"']$","").replaceFirst("(?i)^bearer\\s+","").trim();
    }
    static final class Transport{
        static final okhttp3.OkHttpClient client=new okhttp3.OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).callTimeout(25,java.util.concurrent.TimeUnit.SECONDS).build();
    }
    static okhttp3.Request build(String url,String value)throws IOException{
        if(!url.startsWith("https://api.pexels.com/v1/")&&!url.startsWith("https://api.pexels.com/videos/"))throw new IOException();
        String key=raw(value);
        if(!key.matches("[!-~]+"))throw new IllegalArgumentException("Invalid key text");
        return new okhttp3.Request.Builder().url(url).get().header("Authorization",key)
            .header("Accept","application/json").header("User-Agent","PrismCut/0.27 Android").build();
    }
    static void request(String url,String value,OutputStream out)throws Exception{
        okhttp3.Request req=build(url,value);
        try(okhttp3.Response r=Transport.client.newCall(req).execute()){
            if(!r.isSuccessful())throw new IOException("HTTP "+r.code());
            if(r.body()==null)throw new IOException();
            InputStream in=r.body().byteStream();byte[] buffer=new byte[16384];int total=0;
            for(int n;(n=in.read(buffer))!=-1;){
                if((total+=n)>8000000)throw new IOException();
                out.write(buffer,0,n);
            }
        }
    }
    static void setup(Editor e,Runnable done){
        SharedPreferences prefs=Stock.prefs(e,"Pexels");
        boolean saved=prefs.contains("secret");
        LinearLayout l=e.box(false,PANEL);
        EditText token=new EditText(e);token.setSingleLine();token.setInputType(129);token.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        token.setHint(saved?"Leave blank to test saved key":"Paste Pexels API key");
        token.setTextColor(TEXT);token.setHintTextColor(MUTED);e.add(l,token,-1,50,0);
        TextView info=e.label("Tests a single nature photo before saving.",13,MUTED);info.setSingleLine(false);e.add(l,info,-1,68,0);
        token.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable s){}
            public void onTextChanged(CharSequence s,int a,int b,int c){
                info.setText(raw(s.toString()).length()+" key characters · Test with one nature photo");
            }
        });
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
                    e.ui.post(()->{if(d.isShowing())info.setText("Testing "+key.length()+" characters…");});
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
                    info.setText((err instanceof IllegalArgumentException?"Invalid characters. Request not sent.":Stock.error(err,"Pexels"))+" No changes saved.");test.setEnabled(true);token.setEnabled(true);links.setVisibility(android.view.View.VISIBLE);
                });}
            });
        });
        d.show();
    }
}
