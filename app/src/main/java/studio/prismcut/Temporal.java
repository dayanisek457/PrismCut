package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static android.opengl.GLES20.*;

/** Local motion search and neighborhood-clipped temporal reconstruction. */
final class Temporal implements GlEffect {
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,history;
        uniform vec2 px;
        uniform float strength;
        float err(vec3 a,vec3 b){vec3 e=a-b;return dot(e,e);}
        void main(){
            vec4 c=texture2D(frame,uv);
            if(strength<=0.){gl_FragColor=c;return;}
            vec2 dx=vec2(px.x,0.),dy=vec2(0.,px.y);
            vec3 a=texture2D(frame,uv+dx).rgb,b=texture2D(frame,uv-dx).rgb;
            vec3 d=texture2D(frame,uv+dy).rgb,e=texture2D(frame,uv-dy).rgb;
            vec3 lo=min(c.rgb,min(min(a,b),min(d,e)));
            vec3 hi=max(c.rgb,max(max(a,b),max(d,e)));
            vec2 motion=vec2(0.);
            float best=100.;
            for(int pass=0;pass<2;pass++){
                vec2 center=motion;
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                    vec2 offset=center+vec2(float(i),float(j))*px*(pass==0?2.:1.);
                    vec2 p=uv+offset;
                    float cost=err(c.rgb,texture2D(history,p).rgb)*2.
                        +err(a,texture2D(history,p+dx).rgb)+err(b,texture2D(history,p-dx).rgb)
                        +err(d,texture2D(history,p+dy).rgb)+err(e,texture2D(history,p-dy).rgb)
                        +.00012*dot(offset/px,offset/px);
                    if(cost<best){best=cost;motion=offset;}
                }
            }
            vec3 prev=clamp(texture2D(history,uv+motion).rgb,lo-.012,hi+.012);
            float confidence=1.-smoothstep(.002,.045,best);
            gl_FragColor=vec4(mix(c.rgb,prev,strength*confidence),c.a);
        }
        """;
    final int amount;
    Temporal(int value){amount=value;}
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader();}
    final class Shader extends BaseGlShaderProgram {
        final GlProgram p;
        int w,h,history;
        long last=Long.MIN_VALUE;
        Shader()throws VideoFrameProcessingException{
            super(false,1);
            try{p=new GlProgram(Cutout.VERT,FRAG);p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int width,int height)throws VideoFrameProcessingException{
            try{
                w=width;h=height;last=Long.MIN_VALUE;
                if(history!=0)GlUtil.deleteTexture(history);
                history=GlUtil.createTexture(w,h,false);p.setFloatsUniform("px",new float[]{1f/w,1f/h});
                return new Size(w,h);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void flush(){last=Long.MIN_VALUE;super.flush();}
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                boolean ok=last!=Long.MIN_VALUE&&time>last&&time-last<180000;
                p.use();p.setSamplerTexIdUniform("frame",texture,0);p.setSamplerTexIdUniform("history",history,1);
                p.setFloatUniform("strength",ok?amount*.0075f:0);p.bindAttributesAndUniforms();
                glDrawArrays(GL_TRIANGLE_STRIP,0,4);glBindTexture(GL_TEXTURE_2D,history);
                glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,w,h);GlUtil.checkGlError();last=time;
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();try{p.delete();if(history!=0)GlUtil.deleteTexture(history);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
