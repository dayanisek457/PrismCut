package studio.prismcut;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.k2fsa.sherpa.onnx.*;

/** Whisper supplies the transcript. Align shared words to Vosk source times,
 * interpolating only between known boundaries. Memory remains bounded per window. */
final class AccurateSpeech implements AutoCloseable {
    final OfflineRecognizer recognizer;
    AccurateSpeech(Editor e,boolean french){
        File dir=SpeechPacks.dir(e,SpeechPacks.WHISPER);
        OfflineWhisperModelConfig w=new OfflineWhisperModelConfig();
        w.setEncoder(new File(dir,SpeechPacks.parts[0]).getAbsolutePath());
        w.setDecoder(new File(dir,SpeechPacks.parts[1]).getAbsolutePath());
        w.setLanguage(french?"fr":"en");w.setTask("transcribe");
        OfflineModelConfig m=new OfflineModelConfig();m.setWhisper(w);m.setNumThreads(3);
        m.setTokens(new File(dir,SpeechPacks.parts[2]).getAbsolutePath());m.setModelType("whisper");
        OfflineRecognizerConfig config=new OfflineRecognizerConfig();config.setModelConfig(m);
        recognizer=new OfflineRecognizer(null,config);
    }
    public void close(){recognizer.release();}
    static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
    static List<Cue> align(String transcript,List<Cue> anchors,long from,long to){
        if(transcript.trim().isEmpty()||to<=from)return Collections.emptyList();
        String[] words=transcript.trim().split("\\s+");int n=words.length,m=anchors.size();
        if(n>200||m>300||to-from<n)return Collections.emptyList();
        String[] a=new String[n],b=new String[m];
        for(int i=0;i<n;i++)a[i]=normalize(words[i]);
        for(int j=0;j<m;j++)b[j]=normalize(anchors.get(j).text);
        int[][] score=new int[n+1][m+1];
        for(int i=n-1;i>=0;i--)for(int j=m-1;j>=0;j--)
            score[i][j]=!a[i].isEmpty()&&a[i].equals(b[j])?1+score[i+1][j+1]:Math.max(score[i+1][j],score[i][j+1]);
        Cue[] timed=new Cue[n];int i=0,j=0;
        while(i<n&&j<m){
            if(!a[i].isEmpty()&&a[i].equals(b[j])){
                timed[i++]=anchors.get(j++);
            }else if(score[i+1][j]>=score[i][j+1])i++;else j++;
        }
        Cue line=new Cue(from,to,transcript);
        long prev=from;
        for(i=0;i<n;i++){
            long max=to-(n-i-1);
            long start=prev,end;
            if(timed[i]!=null){
                start=Math.min(max-1,Math.max(prev,timed[i].from));end=timed[i].to;
                if(i+1<n&&timed[i+1]==null)end=Math.min(end,start+(to-start)/(n-i));
            }else{
                int next=i+1;while(next<n&&timed[next]==null)next++;
                long limit=next<n?timed[next].from:to;
                if(limit-prev<(next-i)*40L&&next<n)limit=timed[next].to;
                end=prev+(limit-prev)/(next-i);
            }
            prev=Math.min(max,Math.max(start+1,end));
            line.words.add(new Cue(start,prev,words[i]));
        }
        return Cue.regroup(Collections.singletonList(line),7);
    }
    List<Cue> run(Editor e,Project.Clip c,List<Cue> quick,AtomicBoolean stop)throws Exception{
        List<Cue> result=new ArrayList<>(),anchors=new ArrayList<>();
        for(Cue q:quick)anchors.addAll(q.words);
        class Windows implements Speech.Samples {
            final float[] buf=new float[16000*23];
            int count,index;long start=-1;
            public void add(short[] pcm,int size,long origin)throws Exception{
                if(start<0)start=origin;
                for(int i=0;i<size;i++)buf[count++]=pcm[i]/32768f;
                if(count>=16000*22){
                    int best=0;double quiet=Double.MAX_VALUE;
                    for(int i=16000*15;i<count-3200;i+=800){
                        double energy=0;for(int j=i-1600;j<i+1600;j++)energy+=buf[j]*buf[j];
                        if(energy<=quiet){quiet=energy;best=i;}
                    }
                    flush(best);
                }
            }
            void flush(int n)throws Exception{
                if(n==0||stop.get())return;
                long end=Math.min(c.out,start+n/16);
                List<Cue> local=new ArrayList<>();
                while(index<anchors.size()){
                    Cue word=anchors.get(index);
                    if((word.from+word.to)/2>=end)break;
                    local.add(word);index++;
                }
                int left=0,right=n;
                while(left<n&&Math.abs(buf[left])<.008f)left++;
                while(right>left&&Math.abs(buf[right-1])<.008f)right--;
                if(right-left>1200||!local.isEmpty()){
                    OfflineStream stream=recognizer.createStream();
                    try{
                        stream.acceptWaveform(Arrays.copyOf(buf,n),16000);
                        recognizer.decode(stream);
                        String text=recognizer.getResult(stream).getText();
                        long first=local.isEmpty()?start+left/16:start;
                        long last=local.isEmpty()?start+right/16:end;
                        result.addAll(align(text,local,first,last));
                    }finally{stream.release();}
                }
                count-=n;System.arraycopy(buf,n,buf,0,count);start=end;
            }
        }
        Windows windows=new Windows();
        Speech.decode(e,c,stop,windows);windows.flush(windows.count);return result;
    }
}
