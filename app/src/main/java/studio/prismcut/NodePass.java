package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static android.opengl.GLES20.*;

final class NodePass implements GlEffect {
    static final String[] types={"Ellipse matte","Box matte","Luma key","Exposure","Saturation","Gaussian blur"};
    // type, bypass, amount, x, y, width, height, feather, invert
    static int[] create(int kind){return new int[]{kind,0,kind==3?0:kind==4?100:40,0,0,75,75,10,0};}
    final int[] node;
    NodePass(int[] settings){node=settings.clone();}
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 rect,params;
        void main(){
            if(params.x>6.5){
                float angle=params.y*1.74532925;
                vec2 scale=vec2(params.w,1.);
                vec2 q=(uv-rect.xy)*scale;
                q=mat2(cos(angle),sin(angle),-sin(angle),cos(angle))*q/scale/(rect.zw*2.)+.5;
                gl_FragColor=any(lessThan(q,vec2(0.)))||any(greaterThan(q,vec2(1.)))?vec4(0.):texture2D(frame,q);
                return;
            }
            vec4 c=texture2D(frame,uv);
            float l=dot(c.rgb,vec3(.2126,.7152,.0722));
            if(params.x<2.5){
                vec2 p=abs((uv-rect.xy)/rect.zw);
                float dist=params.x<.5?length(p):max(p.x,p.y);
                float mask=1.-smoothstep(1.-params.z,1.,dist);
                if(params.x>1.5)mask=smoothstep(params.y-params.z,params.y+params.z,l);
                c.a*=mix(mask,1.-mask,params.w);
            }else if(params.x<3.5)c.rgb*=exp2(params.y);
            else c.rgb=mix(vec3(l),c.rgb,params.y);
            gl_FragColor=c;
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(hdr);}
    final class Shader extends BaseGlShaderProgram{
        final GlProgram p;
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                p=new GlProgram(Cutout.VERT,FRAG);
                p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                p.setFloatsUniform("rect",new float[]{.5f+node[3]*.005f,.5f-node[4]*.005f,node[5]*.005f,node[6]*.005f});
                p.setFloatsUniform("params",new float[]{node[0],node[2]*.01f,Math.max(.001f,node[7]*.01f),node[8]});
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h){return new Size(w,h);}
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{p.use();p.setSamplerTexIdUniform("frame",texture,0);p.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();try{p.delete();}catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
