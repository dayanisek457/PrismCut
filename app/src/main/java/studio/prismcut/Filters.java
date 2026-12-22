package studio.prismcut;

import android.content.Context;
import android.opengl.GLES20;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static studio.prismcut.Project.*;

/** Per-shot spatial effects and time-varying grain. */
final class Filters implements GlEffect {
    final float[] strength;
    final float block;
    Filters(Project.Clip c){strength=new float[]{c.sharpen*.015f,c.glow*.01f,c.fringe*.00008f,c.grain*.001f};block=c.pixel;}
    private static final String VERT="""
        attribute vec4 position;
        varying vec2 uv;
        void main(){gl_Position=position; uv=position.xy*.5+.5;}
        """;
    private static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec2 stepSize;
        uniform vec4 strength;
        uniform float block,seed;
        void main(){
            vec2 pos=uv;
            if(block>1.)pos=(floor(uv/(stepSize*block))+.5)*stepSize*block;
            vec4 source=texture2D(frame,pos);
            vec3 c=source.rgb;
            vec2 delta=(pos-.5)*strength.z*2.;
            if(strength.z>0.){
                c.r=texture2D(frame,pos+delta).r;
                c.b=texture2D(frame,pos-delta).b;
            }
            if(strength.x>0.||strength.y>0.){
                vec3 nearSum=vec3(0.),halo=vec3(0.);
                for(int i=0;i<8;i++){
                    float a=float(i)*.785398;
                    vec2 d=vec2(cos(a),sin(a))*stepSize;
                    nearSum+=texture2D(frame,pos+d).rgb;
                    halo+=max(vec3(0.),texture2D(frame,pos+d*5.).rgb-.55);
                }
                c+=(source.rgb-nearSum*.125)*strength.x+halo*.125*strength.y;
            }
            float noise=fract(sin(dot(gl_FragCoord.xy,vec2(12.9898,78.233))+seed)*43758.5453)-.5;
            c+=noise*strength.w*sqrt(max(c,vec3(.01)));
            gl_FragColor=vec4(clamp(c,0.,1.),source.a);
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(hdr);}
    final class Shader extends BaseGlShaderProgram{
        final GlProgram p;
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                p=new GlProgram(VERT,FRAG);
                p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                p.setFloatsUniform("strength",strength);
                p.setFloatUniform("block",block);
            }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h){
            p.setFloatsUniform("stepSize",new float[]{1f/w,1f/h});
            return new Size(w,h);
        }
        public void drawFrame(int texture,long time) throws VideoFrameProcessingException{
            try{
                p.use();p.setFloatUniform("seed",(time%10000000L)/10000f);p.setSamplerTexIdUniform("frame",texture,0);
                p.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
            }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void release() throws VideoFrameProcessingException{
            super.release();
            try{p.delete();}catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
        }
    }
}
