package studio.prismcut;
import org.json.*;
import java.util.*;

final class Cue {
    final List<Cue> words=new ArrayList<>();
    long from,to;
    String text;
    Cue(long start,long end,String value){from=start;to=end;text=value;}
    Cue(JSONArray a)throws JSONException{this(a.getLong(0),a.getLong(1),a.getString(2));
        JSONArray timed=a.optJSONArray(3);
        if(timed!=null)for(int i=0;i<timed.length();i++){
            JSONArray w=timed.getJSONArray(i);
            words.add(new Cue(w.getLong(0),w.getLong(1),w.getString(2)));
        }
    }
    JSONArray json(){JSONArray out=new JSONArray().put(from).put(to).put(text);
        if(!words.isEmpty()){
            JSONArray timed=new JSONArray();
            for(Cue w:words)timed.put(w.json());
            out.put(timed);
        }
        return out;}
    static void collect(List<Cue> list,String result,long origin)throws JSONException{
        JSONArray words=new JSONObject(result).optJSONArray("result");
        if(words==null)return;
        Cue line=null;
        for(int i=0;i<words.length();i++){
            JSONObject word=words.getJSONObject(i);
            long start=origin+Math.round(word.getDouble("start")*1000),end=origin+Math.round(word.getDouble("end")*1000);
            String s=word.getString("word");
            if(line==null||start-line.to>550||end-line.from>3200||line.text.length()+1+s.length()>40){
                line=new Cue(start,Math.max(start+1,end),s);list.add(line);
            }else{line.text+=" "+s;line.to=end;}
            line.words.add(new Cue(start,Math.max(start+1,end),s));
        }
    }
    static List<Cue> regroup(List<Cue> lines,int limit){
        List<Cue> out=new ArrayList<>();
        Cue group=null;
        for(Cue line:lines){
            if(line.words.isEmpty()){out.add(line);group=null;continue;}
            for(Cue word:line.words){
                if(group==null||group.words.size()>=limit||word.from-group.to>450||word.to-group.from>3200||
                    group.text.length()+1+word.text.length()>40){
                    group=new Cue(word.from,word.to,word.text);out.add(group);
                }else{group.text+=" "+word.text;group.to=word.to;}
                group.words.add(word);
            }
        }
        return out;
    }
    static List<Cue> timeline(Project p){return timeline(p,false);}
    static List<Cue> display(Project p){return timeline(p,p.wordMode);}
    static List<Cue> timeline(Project p,boolean single){
        ArrayList<Cue> all=new ArrayList<>();long at=0;
        for(Project.Clip c:p.cuts){
            Ramp r=new Ramp(c);
            for(Cue line:c.cues)for(Cue q:single&&!line.words.isEmpty()?line.words:Collections.singletonList(line)){
                long a=Math.max(q.from,c.in),b=Math.min(q.to,c.out);
                if(a>=b||q.text.trim().isEmpty())continue;
                Cue shown=new Cue(at+r.duration(c.in,a),at+r.duration(c.in,b),q.text);
                if(!single&&p.caption.highlight!=0)for(Cue w:q.words){
                    shown.words.add(new Cue(at+r.duration(c.in,Math.min(c.out,Math.max(c.in,w.from))),
                        at+r.duration(c.in,Math.min(c.out,Math.max(c.in,w.to))),w.text));
                }
                all.add(shown);
            }
            at+=c.duration();
        }
        return all;
    }
    static long parseTime(String value){
        String[] parts=value.split("[:,.]");
        return ((Long.parseLong(parts[0])*60+Long.parseLong(parts[1]))*60+Long.parseLong(parts[2]))*1000+Long.parseLong(parts[3]);
    }
    static int importSrt(Project p,String raw){
        java.util.regex.Pattern timing=java.util.regex.Pattern.compile("(\\d{1,3}:\\d\\d:\\d\\d[.,]\\d{3})\\s*-->\\s*(\\d{1,3}:\\d\\d:\\d\\d[.,]\\d{3}).*");
        int count=0;
        for(String block:raw.replace("\ufeff","").replace("\r","").split("\\n[ \\t]*\\n+")){
            String[] lines=block.trim().split("\\n",3);
            int i=lines.length>0&&lines[0].matches("\\d+")?1:0;
            if(lines.length<=i+1)continue;
            java.util.regex.Matcher m=timing.matcher(lines[i].trim());if(!m.matches())continue;
            long a=parseTime(m.group(1)),b=parseTime(m.group(2)),at=0;
            String value=block.trim().substring(block.trim().indexOf('\n',i==0?0:lines[0].length()+1)+1).trim();
            if(value.isEmpty()||b<=a||a>=p.total()||value.length()>600)continue;
            for(Project.Clip c:p.cuts){
                long end=at+c.duration();
                if(at>=b)break;
                if(end>a){
                    long first=c.sourceAt(Math.max(0,a-at)),last=Math.min(c.out,c.sourceAt(Math.min(b,end)-at));
                    if(last>first)c.cues.add(new Cue(first,last,value));
                }
                at=end;
            }
            count++;
        }
        for(Project.Clip c:p.cuts)c.cues.sort(Comparator.comparingLong(q->q.from));
        return count;
    }
    static String stamp(long t){return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",t/3600000,t/60000%60,t/1000%60,t%1000);}
    static String srt(Project p){
        StringBuilder out=new StringBuilder();int i=0;
        for(Cue cue:timeline(p))out.append(++i).append("\n").append(stamp(cue.from)).append(" --> ").append(stamp(cue.to)).append("\n").append(cue.text).append("\n\n");
        return out.toString();
    }
}
