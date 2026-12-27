package studio.prismcut;
import android.app.*;
import android.content.*;
import android.text.InputType;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import org.json.*;
import static studio.prismcut.Editor.*;
import static android.view.ViewGroup.LayoutParams.*;

final class Director {
    final Editor e;
    final SharedPreferences prefs;
    volatile HttpURLConnection connection;
    volatile boolean stopped;
    WebView runtime;
    AgentPlan plan;
    int turns,calls;
    String model,secret;
    Director(Editor e){this.e=e;prefs=e.getSharedPreferences("agent",0);}
    EditText field(LinearLayout l,String hint){
        EditText v=new EditText(e);v.setHint(hint);v.setTextColor(TEXT);v.setHintTextColor(MUTED);
        v.setSingleLine();v.setTextSize(15);e.add(l,v,MATCH_PARENT,WRAP_CONTENT,0);return v;
    }
    static final String[] budgets={"2","4","8","16","32","64","128"};
    final int budget(){return 2<<Math.min(6,Math.max(0,prefs.getInt("budget",4)));}
    void open(){open(false);}
    void open(boolean setup){
        e.pause();
        LinearLayout l=e.box(false,PANEL);l.setPadding(e.dp(16),e.dp(8),e.dp(16),e.dp(8));
        ScrollView scroll=new ScrollView(e);scroll.addView(l);
        EditText task=field(l,"What should change?");task.setSingleLine(false);task.setMinLines(3);task.setMaxLines(6);
        e.full(l,"Example  ·  Vertical highlight",()->task.setText("Make this a 9:16 edit. Add a headline for the first two seconds and a subtle zoom on the first clip."),BUTTON);
        if(setup){l.removeAllViews();}
        int first=l.getChildCount();
        e.header(l,"GEMINI   /   MODEL ID");
        EditText id=field(l,"Model supporting function calls");id.setText(prefs.getString("model",""));
        EditText key=field(l,prefs.contains("secret")?"Saved key · leave blank to reuse":"Google AI Studio API key");
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);key.setSaveEnabled(false);
        TextView browse=e.button(e.row(l),"List models from Google",()->{},BUTTON,1);
        CheckBox remember=new CheckBox(e);remember.setText("Remember key on this device");remember.setTextColor(TEXT);
        remember.setChecked(prefs.contains("secret"));l.addView(remember);
        if(prefs.contains("secret"))e.full(l,"Forget saved key",()->{AgentKey.forget(prefs);remember.setChecked(false);key.setText("");key.setHint("Google AI Studio API key");e.toast("Key removed");},BUTTON);
        if(!setup&&prefs.contains("secret")&&!prefs.getString("model","").isEmpty()){
            int last=l.getChildCount();
            for(int i=first;i<last;i++)l.getChildAt(i).setVisibility(View.GONE);
            e.full(l,id.getText()+"   ·   Change",()->{
                for(int i=first;i<last;i++)l.getChildAt(i).setVisibility(View.VISIBLE);
                l.getChildAt(last).setVisibility(View.GONE);
            },BUTTON);
        }
        e.hint(l,"Sends your prompt, timeline numbers and tool results to Google. No footage, filenames or existing text. Up to "+budget()+" API requests may incur charges. Review before applying.");
        AlertDialog d=new AlertDialog.Builder(e).setTitle(setup?"Gemini settings":"Edit with Gemini").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton(setup?"Save":"Run agent",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
        browse.setOnClickListener(v->{
            try{
                String credential=credential(key);if(credential==null)return;
                browse.setEnabled(false);browse.setText("Checking models…");
                e.io.execute(()->models(credential,id,browse,d));
            }catch(Exception ex){e.toast("Re-enter your key to list models");}
        });
        d.getButton(-1).setOnClickListener(v->{
            model=id.getText().toString().trim().replaceFirst("^models/","");
            String prompt=task.getText().toString().trim(),raw;
            if(!setup&&e.p.current()==null){e.toast("Add a clip first");return;}
            if(!setup&&(prompt.isEmpty()||prompt.length()>3500)){task.setError("Enter 1 to 3500 characters");return;}
            if(!model.matches("[a-zA-Z0-9][a-zA-Z0-9._-]{0,119}")){id.setError("Enter a model ID, not a URL");return;}
            try{
                raw=setup&&!remember.isChecked()?"":credential(key);if(raw==null)return;
                if(remember.isChecked())AgentKey.save(prefs,raw);else AgentKey.forget(prefs);
                prefs.edit().putString("model",model).apply();
            }catch(Exception ex){e.toast("Key storage unavailable. Re-enter your key without Remember.");return;}
            if(setup){key.setText("");d.dismiss();e.toast(remember.isChecked()?"Model and key saved":"Model saved · enter key when running");return;}
            secret=raw;key.setText("");d.dismiss();start(prompt);
        });
    }
    String credential(EditText key)throws Exception{
        String raw=key.getText().toString().trim();
        if(raw.isEmpty()&&prefs.contains("secret"))raw=AgentKey.read(prefs);
        if(!raw.matches("[!-~]{12,2048}")){key.setError("Enter your API key");return null;}
        return raw;
    }
    void models(String key,EditText id,TextView button,AlertDialog dialog){
        java.util.TreeSet<String> ids=new java.util.TreeSet<>();
        HttpURLConnection c=null;
        try{
            c=(HttpURLConnection)new URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000").openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);
            c.setRequestProperty("x-goog-api-key",key);
            JSONArray list=new JSONObject(read(c.getInputStream(),3000000)).getJSONArray("models");
            for(int i=0;i<list.length();i++){
                JSONObject m=list.getJSONObject(i);
                String name=m.getString("name").replaceFirst("^models/","");
                if(m.optString("supportedGenerationMethods").contains("generateContent")&&name.startsWith("gemini-"))ids.add(name);
            }
        }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
        e.ui.post(()->{
            if(!dialog.isShowing()||e.isDestroyed())return;
            button.setText("List models from Google");button.setEnabled(true);
            if(ids.isEmpty()){e.toast("No models returned. Check your key or enter a model ID.");return;}
            String[] options=ids.toArray(new String[0]);
            e.type.pick("Choose a model with tool support",options,i->id.setText(options[i]));
        });
    }
    static String read(InputStream stream,int max)throws Exception{
        try(InputStream in=stream;ByteArrayOutputStream data=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))!=-1;){if(data.size()+n>max)throw new IOException();data.write(buf,0,n);}
            return data.toString("UTF-8");
        }
    }
    void start(String task){
        e.busy=true;
        e.progress=new AlertDialog.Builder(e).setTitle("Gemini").setMessage("Preparing draft…")
            .setNegativeButton("Stop",(d,i)->stop()).setOnCancelListener(d->stop()).show();
        e.progress.setCanceledOnTouchOutside(false);
        e.ui.postDelayed(timeout,240000);
        try{
            plan=new AgentPlan(e.p);
            String args=new JSONObject().put("prompt",task).put("model",model).put("budget",budget()).put("context",AgentPlan.context()).toString();
            runtime=new WebView(e);
            WebSettings settings=runtime.getSettings();settings.setBlockNetworkLoads(true);settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);settings.setJavaScriptEnabled(true);
            runtime.setWebChromeClient(new WebChromeClient(){
                @Override public boolean onJsPrompt(WebView view,String url,String kind,String body,JsPromptResult reply){
                    if(stopped){reply.cancel();return true;}
                    try{
                        switch(kind){
                            case "request":{
                                if(++turns>budget()||body.length()>1500000){
                                    reply.cancel();e.ui.post(()->review("Context or request limit reached. Review the partial draft."));return true;
                                }
                                e.ui.removeCallbacks(timeout);e.ui.postDelayed(timeout,240000);
                                e.progress.setMessage("Gemini · turn "+turns+" of "+budget()+"\n"+plan.edits.size()+" draft changes");
                                e.io.execute(()->send(body,reply));break;
                            }
                            case "tool":{
                                if(++calls>budget()*8){
                                    reply.cancel();e.ui.post(()->review("Tool limit reached. Review the partial draft."));return true;
                                }
                                JSONObject call=new JSONObject(body);JSONObject result;
                                try{result=plan.run(call.getString("name"),call.getJSONObject("args"));}
                                catch(IllegalArgumentException ex){result=new JSONObject().put("error",ex.getMessage());}
                                catch(JSONException ex){result=new JSONObject().put("error","Invalid arguments");}
                                reply.confirm(result.toString());break;
                            }
                            case "done":{
                                String text=new JSONArray("["+body+"]").getString(0);
                                reply.confirm("ok");e.ui.post(()->review(text));break;
                            }
                            default:throw new IOException();
                        }
                    }catch(Exception ex){reply.cancel();e.ui.post(()->fail("Agent could not finish. Draft discarded."));}
                    return true;
                }
            });
            runtime.setWebViewClient(new WebViewClient(){
                boolean started;
                @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                    fail("Gemini runtime closed. Draft discarded.");return true;
                }
                @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
                @Override public void onPageFinished(WebView w,String url){
                    if(!started&&!stopped){started=true;w.evaluateJavascript("typeof window.direct",result->{
                        if(stopped)return;
                        if(!"\"function\"".equals(result)){fail("Update Android System WebView to use Gemini.");return;}
                        w.evaluateJavascript("void window.direct("+args+")",null);
                    });}
                }
            });
            String html="<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline'\"><script>"+
                read(e.getAssets().open("genai.js"),2000000)+"\n"+read(e.getAssets().open("director.js"),30000)+"</script>";
            runtime.loadDataWithBaseURL("https://prismcut.invalid/",html,"text/html","UTF-8",null);
        }catch(Exception ex){fail("Unable to start Gemini. Check Android System WebView.");}
    }
    void send(String body,JsPromptResult reply){
        if(stopped)return;
        int code=0;
        try{
            HttpURLConnection c=(HttpURLConnection)new URL("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent").openConnection();
            connection=c;c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(65000);
            c.setDoOutput(true);c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/json");
            c.setRequestProperty("x-goog-api-key",secret);if(stopped)return;
            try(OutputStream out=c.getOutputStream()){out.write(body.getBytes("UTF-8"));}
            code=c.getResponseCode();if(code!=200)throw new IOException();
            String result=read(c.getInputStream(),1000000);
            e.ui.post(()->{if(!stopped)reply.confirm(result);});
        }catch(Exception ex){
            String reason=switch(code){case 429->"Gemini quota exhausted. Try later.";case 401,403->"Check API key and permissions.";
                case 400,404->"Check model ID, API key and function calling support.";default->"Gemini unavailable. Check your connection.";};
            e.ui.post(()->{if(!stopped){if(plan.edits.isEmpty())fail(reason);else review(reason+" Review the partial draft.");reply.cancel();}});
        }finally{if(connection!=null)connection.disconnect();connection=null;}
    }
    final Runnable timeout=()->{
        if(plan!=null&&!plan.edits.isEmpty())review("Agent timed out. Review the partial draft.");
        else fail("Agent timed out. No changes applied.");
    };
    void stop(){
        if(stopped)return;stopped=true;secret=null;e.ui.removeCallbacks(timeout);
        if(connection!=null){HttpURLConnection c=connection;new Thread(()->{if(c!=null)c.disconnect();}).start();}
        if(runtime!=null){runtime.destroy();runtime=null;}
        e.hideBusy();e.director=null;
    }
    void fail(String message){if(!stopped){stop();e.toast(message);}}
    void review(String answer){
        if(stopped)return;stop();
        AlertDialog.Builder d=new AlertDialog.Builder(e).setTitle("Review draft · "+plan.edits.size()+" changes")
            .setMessage(String.join("\n",plan.edits)+"\n\nGemini\n"+answer).setNegativeButton("Close",null);
        if(!plan.edits.isEmpty())d.setPositiveButton("Apply edits",(dialog,i)->{
            if(!plan.original.equals(e.p.save())){e.toast("Project changed. Run again.");return;}
            e.snapshot();e.p=plan.draft;e.editing=null;e.applyEdit();
        });
        d.show();
    }
}
