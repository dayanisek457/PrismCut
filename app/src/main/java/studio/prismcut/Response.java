package studio.prismcut;
import android.media.MediaFormat;
import java.util.Arrays;

/** Estimate input codes for reference luminances by interpolating measured PQ patch output. */
final class Response {
    static final float[] reference={0,100,203,400,1000};
    static float[] inverse(float[] measured){
        if(measured.length!=5)throw new IllegalArgumentException();
        for(int i=0;i<5;i++)if(!Float.isFinite(measured[i])||measured[i]<0||
            (i==0?measured[i]>2:measured[i]<=measured[i-1]||Math.abs(measured[i]/reference[i]-1)>.25f))
            throw new IllegalArgumentException();
        float[] result=new float[4];
        for(int i=1;i<=4;i++){
            int k=1;while(k<4&&measured[k]<reference[i])k++;
            float t=Math.min(1,(reference[i]-measured[k-1])/(measured[k]-measured[k-1]));
            result[i-1]=(reference[k-1]+t*(reference[k]-reference[k-1]))*.0001f;
        }
        return result;
    }
    static String profile(Project p)throws Exception{
        if(p.response==null)throw new IllegalArgumentException("Fit a PQ response before saving");
        return new org.json.JSONArray().put(p.red).put(p.green).put(p.blue).put(new org.json.JSONArray(p.response)).toString();
    }
    static void restore(Project p,String raw)throws Exception{
        org.json.JSONArray values=new org.json.JSONArray(raw);
        int[] gains=new int[3];float[] curve=new float[4];
        for(int i=0;i<3;i++){
            gains[i]=values.getInt(i);if(gains[i]<750||gains[i]>1250)throw new IllegalArgumentException("Invalid monitor gain");
        }
        for(int i=0;i<4;i++){
            curve[i]=(float)values.getJSONArray(3).getDouble(i);
            if(!Float.isFinite(curve[i])||curve[i]<=0||curve[i]>.10001f||i>0&&curve[i]<curve[i-1])
                throw new IllegalArgumentException("Invalid response curve");
        }
        p.red=gains[0];p.green=gains[1];p.blue=gains[2];p.response=curve;
    }
    static void profiles(Editor e){
        try{
            if(Hdr.validate(e,e.p)!=MediaFormat.COLOR_TRANSFER_ST2084){e.toast("PQ only");return;}
            android.view.Display display=e.getWindowManager().getDefaultDisplay();
            String key="meter:"+display.getDisplayId()+":"+display.getName()+":"+display.getMode().getModeId();
            boolean exists=e.prefs.contains(key);
            new android.app.AlertDialog.Builder(e).setTitle("PQ monitor · "+display.getName())
                .setMessage("Use the same display, brightness and picture mode. Verify after loading. This profile affects preview only.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton(exists?"Replace profile":"Save profile",(d,i)->{
                    try{e.prefs.edit().putString(key,profile(e.p)).apply();e.toast("Monitor profile saved");}
                    catch(Exception ex){e.error("Fit the PQ response first",ex);}
                }).setNeutralButton(exists?"Load":null,(d,i)->{
                    try{restore(e.p,e.prefs.getString(key,""));e.preview();e.inspector(false);}
                    catch(Exception ex){e.error("Profile unavailable",ex);}
                }).show();
        }catch(Exception ex){e.error("PQ preview unavailable",ex);}
    }
    static void enter(Editor e){
        try{
            if(Hdr.validate(e,e.p)!=MediaFormat.COLOR_TRANSFER_ST2084){e.toast("PQ only");return;}
        }catch(Exception ex){e.error("PQ preview unavailable",ex);return;}
        e.input("Uncorrected PQ patches · five meter readings in nits","0 100 203 400 1000",raw->{
            try{
                String[] parts=raw.split("[, ]+");float[] measured=new float[parts.length];
                for(int i=0;i<parts.length;i++)measured[i]=Float.parseFloat(parts[i]);
                e.p.response=inverse(measured);e.preview();e.inspector(false);
                if(measured[4]<1000)e.toast("1000 nits is outside the measured range");
            }catch(Exception ex){e.toast("Use five increasing readings within 25% of target. Black must be 0–2 nits.");}
        });
    }

    static String report(float[] readings){
        if(readings.length!=5)throw new IllegalArgumentException();
        StringBuilder text=new StringBuilder();float worst=0;
        for(int i=0;i<5;i++){
            float v=readings[i];if(!Float.isFinite(v)||v<0||v>10000)throw new IllegalArgumentException();
            if(i==0){text.append("Black   ").append(v).append(" nits\n");continue;}
            float error=(v/reference[i]-1)*100;worst=Math.max(worst,Math.abs(error));
            text.append(String.format(java.util.Locale.US,"%.0f → %.2f nits   %+.1f%%\n",reference[i],v,error));
        }
        return text.append(String.format(java.util.Locale.US,"\nMaximum relative error %.1f%% above black. This is a luminance check only.",worst)).toString();
    }
    static void check(Editor e){
        try{
            if(!e.p.patches||Hdr.validate(e,e.p)!=MediaFormat.COLOR_TRANSFER_ST2084){e.toast("Show PQ reference patches first");return;}
        }catch(Exception ex){e.error("PQ preview unavailable",ex);return;}
        e.input("Measured nits after correction · five values","",raw->{
            try{
                String[] parts=raw.split("[, ]+");float[] measured=new float[parts.length];
                for(int i=0;i<parts.length;i++)measured[i]=Float.parseFloat(parts[i]);
                new android.app.AlertDialog.Builder(e).setTitle("PQ luminance check").setMessage(report(measured)).setPositiveButton("Done",null).show();
            }catch(Exception ex){e.toast("Enter five valid luminance readings");}
        });
    }
}
