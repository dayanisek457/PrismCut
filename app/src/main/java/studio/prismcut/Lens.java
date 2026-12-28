package studio.prismcut;

import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import org.json.*;
import static android.opengl.GLES20.*;

/** All positions refer to the untransformed source. Main-track transparency reveals black. */
final class Lens implements GlEffect {
    static final String[] shapes={"None","Circle","Rectangle","Split","Mirror band","Diamond","Heart","Star","Rounded box","Oval"};
    int shape,x=50,y=50,width=70,height=70,angle,feather=2,opacity=100;
    boolean inverse;
    int light,lx=50,ly=35,radius=65,warmth,blur,direction;
    boolean active(){return shape!=0||opacity<100||light!=0||blur!=0;}
    void preset(int k){
        shape=k;x=y=50;angle=0;inverse=false;feather=2;
        width=k==4?110:70;height=k==4?36:70;
    }
    void resetLight(){light=warmth=0;lx=50;ly=35;radius=65;}
    JSONArray save(){
        return new JSONArray().put(shape).put(x).put(y).put(width).put(height).put(angle).put(feather)
            .put(inverse).put(opacity).put(light).put(lx).put(ly).put(radius).put(warmth).put(blur).put(direction);
    }
    void read(JSONArray a)throws JSONException{
        if(a==null)return;
        shape=a.getInt(0);x=a.getInt(1);y=a.getInt(2);width=a.getInt(3);height=a.getInt(4);
        angle=a.getInt(5);feather=a.getInt(6);inverse=a.getBoolean(7);opacity=a.getInt(8);
        light=a.getInt(9);lx=a.getInt(10);ly=a.getInt(11);radius=a.getInt(12);
        warmth=a.getInt(13);blur=a.getInt(14);direction=a.getInt(15);
        if(shape<0||shape>=shapes.length||width<1||height<1||radius<1)throw new JSONException("Invalid mask or light");
    }
    Lens snapshot(boolean overlay){
        Lens copy=new Lens();
        try{copy.read(save());}catch(JSONException bad){throw new IllegalArgumentException(bad);}
        copy.layer=overlay;return copy;
    }
    private boolean layer;
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 box,matte,spot,settings,trail;
        float distanceToEdge(vec2 q,float k){
            if(k<1.5||k>8.5)return length(q)-1.;
            if(k<2.5)return max(abs(q.x),abs(q.y))-1.;
            if(k<3.5)return q.y;
            if(k<4.5)return abs(q.y)-1.;
            if(k<5.5)return abs(q.x)+abs(q.y)-1.;
            if(k<6.5){
                q=vec2(abs(q.x)*.83,(1.-q.y)*.5);
                if(q.x+q.y>1.)return length(q-vec2(.25,.75))-.35355339;
                vec2 t=q-vec2(0.,1.);
                return min(length(t),length(q-.5*max(q.x+q.y,0.)))*sign(q.x-q.y);
            }
            if(k<7.5){
                float a=mod(atan(q.x,-q.y+.000001)+.62831853,1.25663706)-.62831853;
                return length(q)*(cos(a)+2.12*abs(sin(a)))-1.;
            }
            vec2 d=abs(q)-.74;
            return length(max(d,0.))+min(max(d.x,d.y),0.)-.26;
        }
        void main(){
            vec4 source=texture2D(frame,uv);
            if(dot(trail.xy,trail.xy)>0.){
                vec4 sum=vec4(0.);
                for(int i=-6;i<=6;i++){
                    vec4 s=texture2D(frame,clamp(uv+trail.xy*float(i),0.,1.));
                    sum+=vec4(s.rgb*s.a,s.a);
                }
                source=vec4(sum.rgb/max(sum.a,.00001),sum.a/13.);
            }
            vec2 pos=vec2(uv.x,1.-uv.y);
            vec2 aspect=trail.zw;
            vec2 delta=(pos-spot.xy)*aspect;
            float amount=spot.w*(1.-smoothstep(0.,spot.z,length(delta)));
            vec3 tint=vec3(1.+settings.y,1.,1.-settings.y);
            vec3 color=source.rgb*exp2(amount*tint);
            float a=settings.x;
            if(matte.x>.5){
                vec2 d=(pos-box.xy)*aspect;
                vec2 q=mat2(matte.y,-matte.z,matte.z,matte.y)*d/box.zw;
                float f=abs(matte.w);
                float m=1.-smoothstep(-f,f,distanceToEdge(q,matte.x));
                a*=matte.w<0.?1.-m:m;
            }
            if(settings.z>.5)gl_FragColor=vec4(color,source.a*a);
            else gl_FragColor=vec4(color*a,source.a);
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context context,boolean hdr)throws VideoFrameProcessingException{
        return new Shader(hdr);
    }
    final class Shader extends BaseGlShaderProgram{
        final GlProgram program;
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                program=new GlProgram(Cutout.VERT,FRAG);
                program.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
            }catch(Exception ex){throw new VideoFrameProcessingException(ex);}
        }
        public Size configure(int w,int h){
            float shortSide=Math.min(w,h),ax=w/shortSide,ay=h/shortSide;
            double r=Math.toRadians(angle),b=Math.toRadians(direction);
            program.setFloatsUniform("box",new float[]{x*.01f,y*.01f,width*.005f,height*.005f});
            program.setFloatsUniform("matte",new float[]{shape,(float)Math.cos(r),(float)Math.sin(r),
                (inverse?-1:1)*Math.max(1f/shortSide,feather*.01f)});
            program.setFloatsUniform("spot",new float[]{lx*.01f,ly*.01f,radius*.01f,light*.014f});
            program.setFloatsUniform("settings",new float[]{opacity*.01f,warmth*.005f,layer?1:0,0});
            program.setFloatsUniform("trail",new float[]{(float)Math.cos(b)*blur*.0001f/ax,
                -(float)Math.sin(b)*blur*.0001f/ay,ax,ay});
            return new Size(w,h);
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                program.use();program.setSamplerTexIdUniform("frame",texture,0);
                program.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
            }catch(Exception ex){throw new VideoFrameProcessingException(ex);}
        }
        @Override public void release()throws VideoFrameProcessingException{
            super.release();try{program.delete();}catch(Exception ex){throw new VideoFrameProcessingException(ex);}
        }
    }
}
