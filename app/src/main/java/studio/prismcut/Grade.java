package studio.prismcut;

import android.content.Context;
import android.opengl.GLES20;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static studio.prismcut.Project.*;

/** Linear-light exposure and white balance, perceptual contrast and three tonal color ranges. */
final class Grade implements GlEffect {
    private final int[] values;
    Grade(int[] settings){values=settings.clone();}
    private static final String VERT="""
        attribute vec4 position;
        varying vec2 uv;
        void main(){gl_Position=position; uv=position.xy*.5+.5;}
        """;
    private static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec3 balance,low,mid,high;
        uniform float contrast,saturation,vignette;
        void main(){
            vec4 source=texture2D(frame,uv);
            vec3 c=pow(max(source.rgb*balance,vec3(0.0)),vec3(0.454545));
            const vec3 luma=vec3(.2126,.7152,.0722);
            float y=clamp(dot(c,luma),0.,1.);
            float a=1.-smoothstep(.0,.56,y);
            float b=smoothstep(.44,1.,y);
            c+=low*a+mid*(1.-a-b)+high*b;
            c=(c-.46)*contrast+.46;
            c=mix(vec3(dot(c,luma)),c,saturation);
            c*=1.-vignette*smoothstep(.16,.71,distance(uv,vec2(.5)));
            gl_FragColor=vec4(pow(clamp(c,0.,1.),vec3(2.2)),source.a);
        }
        """;
    static float[] tone(int[] v,int slot,int light){
        float x=v[slot]*.002f,y=v[slot+1]*.002f,l=v[light]*.0025f;
        return new float[]{l+x,l-.5f*x-.866f*y,l-.5f*x+.866f*y};
    }
    @Override public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr) throws VideoFrameProcessingException {
        return new Shader(hdr,values);
    }
    private static final class Shader extends BaseGlShaderProgram {
        final GlProgram p;
        Shader(boolean hdr,int[] g) throws VideoFrameProcessingException {
            super(hdr,1);
            try{
                p=new GlProgram(VERT,FRAG);
                p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                float e=(float)Math.pow(2,g[EXP]/50.0), w=g[TEMP]*.004f,t=g[TINT]*.003f;
                p.setFloatsUniform("balance",new float[]{e*(1+w+t*.5f),e*(1-t),e*(1-w+t*.5f)});
                p.setFloatsUniform("low",tone(g,SHADOW_X,BLACK));
                p.setFloatsUniform("mid",tone(g,MID_X,MID));
                p.setFloatsUniform("high",tone(g,LIGHT_X,WHITE));
                p.setFloatUniform("contrast",1+g[CONTRAST]*.01f);
                p.setFloatUniform("saturation",1+g[SAT]*.01f);
                p.setFloatUniform("vignette",g[VIGNETTE]*.01f);
            }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h){return new Size(w,h);}
        public void drawFrame(int texture,long time) throws VideoFrameProcessingException{
            try{
                p.use();p.setSamplerTexIdUniform("frame",texture,0);
                p.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
            }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void release() throws VideoFrameProcessingException{
            super.release();
            try{p.delete();}catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
    }
}
