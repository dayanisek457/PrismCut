package studio.prismcut;
import android.content.Context;
import android.app.*;
import android.os.Build;
import java.io.*;

/** Keep only error types, code locations and an operation label in private storage. */
final class Diagnostics {
    static boolean installed;
    static volatile String operation="Open";
    static synchronized void install(Context context){
        if(installed)return;
        Context app=context.getApplicationContext();
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        if(previous==null)return;
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{record(app,"crash.txt",operation,error);}finally{previous.uncaughtException(thread,error);}
        });
        installed=true;
    }
    static void record(Context ctx,String file,String label,Throwable t){
        try(PrintWriter out=new PrintWriter(ctx.openFileOutput(file,Context.MODE_PRIVATE))){
            out.println(new java.util.Date()+" · "+label);
            for(int i=0;t!=null&&i<5;i++,t=t.getCause()){
                out.println(t.getClass().getName());
                int count=0;
                for(StackTraceElement line:t.getStackTrace()){
                    out.println("  "+line);if(++count==15)break;
                }
            }
        }catch(Exception ignored){}
    }
    static String report(Context ctx){
        StringBuilder text=new StringBuilder("PrismCut 0.21.0 · "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+"\n");
        if(Build.VERSION.SDK_INT>=30)try{
            for(ApplicationExitInfo info:ctx.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(ctx.getPackageName(),0,3)){
                int r=info.getReason();
                String reason=r==4?"Java crash":r==5?"Native crash":r==6?"No response":r==3?"Memory pressure":"Exit code "+r;
                text.append(new java.util.Date(info.getTimestamp())).append(" · ").append(reason).append('\n');
            }
        }catch(RuntimeException ignored){}
        for(String file:new String[]{"crash.txt","failure.txt"})try(BufferedReader in=new BufferedReader(new InputStreamReader(ctx.openFileInput(file)))){
            String line;while((line=in.readLine())!=null)text.append(line).append('\n');
        }catch(IOException ignored){}
        return text.toString();
    }
}
