package studio.prismcut;
import java.util.*;

/** One-based topological node IDs. Zero is the source. Nodes can fan out freely. */
final class Routing {
    static final int A=9,B=10,MODE=11,MERGE=6;
    static final String[] types=Arrays.copyOf(NodePass.types,MERGE+2);
    static{types[MERGE]="Merge";types[7]="Transform";}
    static int[] add(int type,int from){
        int[] v=Arrays.copyOf(NodePass.create(type),12);
        if(type==7){v[2]=0;v[5]=v[6]=100;}v[A]=from;v[MODE]=1;if(type==MERGE)v[2]=100;
        return v;
    }
    static void remove(Layer l,int index){
        l.animation.remove(l.route.get(index));
        l.plates.remove(l.route.get(index));
        int id=index+1,replacement=l.route.remove(index)[A];
        for(int[] v:l.route)for(int port=A;port<=B;port++)
            v[port]=v[port]==id?replacement:v[port]>id?v[port]-1:v[port];
        l.output=l.output==id?replacement:l.output>id?l.output-1:l.output;
    }
    static final class Step {
        final int[] node;final int a,b,dest,axis;
        Step(int[] node,int a,int b,int dest,int axis){this.node=node;this.a=a;this.b=b;this.dest=dest;this.axis=axis;}
    }
    final ArrayList<Step> steps=new ArrayList<>();
    int buffers,output;
    Routing(Layer l){
        int n=l.route.size();
        int[] resolved=new int[n+1],uses=new int[n+1],slot=new int[n+1];
        for(int id=1;id<=n;id++){
            int[] v=l.route.get(id-1);
            if(v[A]<0||v[A]>=id||v[B]<0||v[B]>=id)throw new IllegalArgumentException("Invalid graph input");
            resolved[id]=v[1]==0?id:resolved[v[A]];
        }
        int end=resolved[l.output];uses[end]++;
        for(int i=n;i>=1;i--)if(uses[i]>0){
            int[] v=l.route.get(i-1);uses[resolved[v[A]]]++;
            if(v[0]==MERGE&&!l.plates.containsKey(v))uses[resolved[v[B]]]++;
        }
        ArrayDeque<Integer> free=new ArrayDeque<>();
        for(int i=1;i<=n;i++)if(uses[i]>0){
            int[] v=l.route.get(i-1);
            int a=resolved[v[A]],b=resolved[v[B]];
            int dest=free.isEmpty()?++buffers:free.pop();
            steps.add(new Step(v,slot[a],slot[b],dest,0));
            if(--uses[a]==0&&a!=0)free.push(slot[a]);
            if(v[0]==MERGE&&!l.plates.containsKey(v)&&--uses[b]==0&&b!=0)free.push(slot[b]);
            if(v[0]==5){
                int second=free.isEmpty()?++buffers:free.pop();
                steps.add(new Step(v,dest,0,second,1));free.push(dest);dest=second;
            }
            slot[i]=dest;
        }
        output=slot[end];
    }
}
