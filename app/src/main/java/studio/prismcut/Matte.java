package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static android.opengl.GLES20.*;

final class Matte implements GlEffect {
    final Layer layer;
    final Roto mask;
    Matte(Layer l){this(l,l.roto);}
    Matte(Layer l,Roto r){layer=l;mask=r;}
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 p0,p1,p2,p3;
        uniform vec4 controls;
        void edge(vec2 a,vec2 b,vec2 p,inout float dist,inout float inside){
            vec2 v=b-a;vec2 q=p-a;
            float k=clamp(dot(q,v)/max(dot(v,v),.0000001),0.,1.);
            dist=min(dist,length((q-k*v)*vec2(controls.z,1.)));
            if((a.y>p.y)!=(b.y>p.y)){
                if(p.x<a.x+v.x*q.y/v.y)inside=1.-inside;
            }
        }
        void main(){
            vec2 p=vec2(uv.x,1.-uv.y);
            float d=2.;float a=0.;
            edge(p0.xy,p0.zw,p,d,a);edge(p0.zw,p1.xy,p,d,a);
            edge(p1.xy,p1.zw,p,d,a);edge(p1.zw,p2.xy,p,d,a);
            edge(p2.xy,p2.zw,p,d,a);edge(p2.zw,p3.xy,p,d,a);
            edge(p3.xy,p3.zw,p,d,a);edge(p3.zw,p0.xy,p,d,a);
            float f=max(.00001,controls.x);
            float alpha=smoothstep(-f,f,d*(a*2.-1.)+controls.w);
            vec4 source=texture2D(frame,uv);
            gl_FragColor=vec4(source.rgb,source.a*abs(controls.y-alpha));
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(hdr);}
    final class Shader extends BaseGlShaderProgram{
        final GlProgram p;
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{p=new GlProgram(Cutout.VERT,FRAG);p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h){
            p.setFloatsUniform("controls",new float[]{mask.feather*.01f,mask.inverse?1:0,w/(float)h,mask.grow*.01f});
            return new Size(w,h);
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                p.use();int[] xy=mask.at(Math.max(0,time/1000-layer.at));
                for(int i=0;i<4;i++){float[] v=new float[4];for(int k=0;k<4;k++)v[k]=xy[i*4+k]*.001f;p.setFloatsUniform("p"+i,v);}
                p.setSamplerTexIdUniform("frame",texture,0);p.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void release()throws VideoFrameProcessingException{
            super.release();try{p.delete();}catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
