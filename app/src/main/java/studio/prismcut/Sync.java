package studio.prismcut;
import android.app.AlertDialog;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import studio.prismcut.Project.Clip;

/** Compare the audio energy in 10 ms windows using normalized correlation. */
final class Sync {
    static void choose(Editor e,List<Clip> list,boolean sync){
        String[] names=list.stream().map(c->c.name).toArray(String[]::new);
        e.type.pick(sync?"Reference camera":"Camera A · monitor sound",names,i->{
            Clip ref=list.get(i);ArrayList<Clip> rest=new ArrayList<>();
            for(Clip c:list)if(!ref.uri.equals(c.uri))rest.add(c);
            boolean[] checked=new boolean[rest.size()];
            new AlertDialog.Builder(e).setTitle("Choose one to three more cameras")
                .setMultiChoiceItems(rest.stream().map(c->c.name).toArray(String[]::new),checked,(d,j,b)->checked[j]=b)
                .setNegativeButton("Cancel",null).setPositiveButton(sync?"Analyze":"Open",(d,k)->{
                    ArrayList<Clip> angles=new ArrayList<>();angles.add(ref);Set<String> seen=new HashSet<>();
                    for(int j=0;j<checked.length;j++)if(checked[j]&&seen.add(rest.get(j).uri))angles.add(rest.get(j));
                    if(angles.size()<2||angles.size()>4){e.toast("Select 2–4 different cameras in total");return;}
                    if(sync)align(e,angles);else new Live(e,angles.toArray(new Clip[0])).open();
                }).show();
        });
    }
    static int lag(double[] a,double[] b){
        int need=Math.max(300,Math.min(a.length,b.length)/2);
        double best=.62;int peak=Integer.MIN_VALUE;
        double[] scores=new double[3001];
        for(int d=-1500;d<=1500;d++){
            int first=Math.max(0,-d),end=Math.min(a.length,b.length-d),n=end-first;
            if(n<need)continue;
            double x=0,y=0,xx=0,yy=0,xy=0;
            for(int i=first;i<end;i++){double u=a[i],v=b[i+d];x+=u;y+=v;xx+=u*u;yy+=v*v;xy+=u*v;}
            xx-=x*x/n;yy-=y*y/n;if(xx<.01*n||yy<.01*n)continue;
            double score=(xy-x*y/n)/Math.sqrt(xx*yy);scores[d+1500]=score;
            if(score>best){best=score;peak=d;}
        }
        if(peak==Integer.MIN_VALUE)return peak;
        for(int i=0;i<scores.length;i++)if(Math.abs(i-1500-peak)>12&&scores[i]>best-.06)return Integer.MIN_VALUE;
        return peak;
    }
    static class Envelope implements Speech.Samples {
        int n,k;long energy,origin;double[] data=new double[4600];
        public void add(short[] pcm,int size,long start){
            origin=start;
            for(int i=0;i<size&&n<data.length;i++){
                energy+=(long)pcm[i]*pcm[i];
                if(++k==160){data[n++]=Math.log1p(energy/160.);energy=0;k=0;}
            }
        }
        double[] samples(){return Arrays.copyOf(data,n);}
    }
    static Envelope read(Editor e,Clip source,AtomicBoolean stop)throws Exception{
        Clip c=source.copy();c.in=0;c.out=Math.min(45000,c.length);
        Envelope env=new Envelope();Speech.decode(e,c,stop,env);return env;
    }
    static void align(Editor e,List<Clip> angles){
        Clip ref=angles.get(0);long base=e.p.studio.sync.getOrDefault(ref.uri,ref.in);
        e.pro.run("Comparing camera audio",(stop,progress)->{
            Envelope a=read(e,ref,stop);Map<String,Long> edits=new HashMap<>();
            StringBuilder report=new StringBuilder("Reference · "+ref.name+"\n");
            for(int i=1;i<angles.size()&&!stop.get();i++){
                Clip c=angles.get(i);report.append("\n").append(c.name).append("   ");
                try{
                    Envelope b=read(e,c,stop);int d=lag(a.samples(),b.samples());
                    if(d==Integer.MIN_VALUE)report.append("No unique match");
                    else{
                        long delta=d*10L+b.origin-a.origin;edits.put(c.uri,base+delta);
                        report.append(delta>=0?"+":"").append(delta).append(" ms");
                    }
                }catch(Exception ex){report.append("Audio unavailable");}
                progress.accept(i*100/(angles.size()-1));
            }
            return ()->{
                AlertDialog.Builder dialog=new AlertDialog.Builder(e).setTitle("Offsets relative to camera A").setMessage(report)
                    .setNegativeButton("Close",null);
                if(!edits.isEmpty())dialog.setPositiveButton("Apply matches",(d,i)->{e.change(()->e.p.studio.sync.putAll(edits));e.suite.camera();});
                dialog.show();
            };
        });
    }
}
