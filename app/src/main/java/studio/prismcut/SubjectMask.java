package studio.prismcut;

import org.json.*;
import static studio.prismcut.Editor.*;
import studio.prismcut.Project.Clip;

/** Source-space seed, kept independent of display aspect, zoom and downstream camera keys. */
final class SubjectMask {
    static final String[] looks={"Black","White","Green screen","Soft focus","Color pop","Spotlight","Background mosaic","Lift subject"};
    int amount=100,feather;
    boolean inverse;
    SubjectMap.Region seed;
    void reset(){amount=100;feather=0;inverse=false;seed=null;}
    void read(JSONObject j)throws JSONException{
        if(j==null)return;
        amount=j.optInt("amount",100);feather=j.optInt("feather");inverse=j.optBoolean("inverse");
        if(amount<0||amount>100||feather<0||feather>100)throw new JSONException("Invalid mask adjustment");
        if(j.has("label")){
            float x=(float)j.getDouble("x"),y=(float)j.getDouble("y"),a=(float)j.getDouble("area");
            int id=j.getInt("label");
            if(id<=0||id>20||!(x>=0&&x<=1&&y>=0&&y<=1&&a>0&&a<=1))throw new JSONException("Invalid mask seed");
            seed=new SubjectMap.Region(id,x,y,a,0);
        }
    }
    JSONObject json()throws JSONException{
        JSONObject j=new JSONObject().put("amount",amount).put("feather",feather).put("inverse",inverse);
        if(seed!=null)j.put("label",seed.label()).put("x",seed.x()).put("y",seed.y()).put("area",seed.area());
        return j;
    }
    static void panel(Editor e,Clip c){
        if(c.subject==0)return;
        if(e.p.tracks.locks.contains(Tracks.MAIN)){
            e.full(e.side,"Subject locked  ·  Track controls",()->e.p.tracks.panel(e),ACTIVE);
            return;
        }
        SubjectMask m=c.mask;
        e.full(e.side,Cutout.names[c.subject]+"  ·  "+looks[c.backdrop]+"   ▾",()->
            e.type.pick("Subject effect",looks,i->ClipPanel.edit(e,c,()->c.backdrop=i)),ACTIVE);
        e.slider("Strength (%)",0,100,m.amount,v->m.amount=v);
        if(e.section("Refine selection")){
            e.full(e.side,m.inverse?"Invert selection  ·  On":"Invert selection  ·  Off",()->ClipPanel.edit(e,c,()->m.inverse=!m.inverse),BUTTON);
            if(c.subject>=3){
                e.full(e.side,m.seed==null?"Pick a subject":"Include all of this type",()->{
                    if(m.seed==null)SmartSubject.pick(e,c.backdrop);else ClipPanel.edit(e,c,()->m.seed=null);
                },BUTTON);
                e.slider("Soften edges",0,100,m.feather,v->m.feather=v);
            }
            e.slider("Selection threshold",0,100,c.threshold,v->c.threshold=v);
            e.full(e.side,"Change subject or screen color",()->LocalTools.mask(e,null),BUTTON);
        }
        e.full(e.side,"Remove subject effect",()->ClipPanel.edit(e,c,()->{c.subject=0;m.reset();}),BUTTON);
    }
}
