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
    final float block,skin,style,intensity;
    Filters(Project.Clip c){strength=new float[]{c.sharpen*.015f,c.glow*.01f,c.fringe*.00008f,c.grain*.001f};block=c.pixel;style=c.style;intensity=c.intensity*.01f;skin=c.skin*.01f;}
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
        uniform float block,seed,skin,style,intensity;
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
            if(skin>0.){
                float warm=smoothstep(.02,.13,c.r-c.b)*smoothstep(.0,.08,c.r-c.g)*(1.-smoothstep(.3,.55,c.r-c.b));
                vec3 sum=c;float weight=1.;
                for(int i=0;i<12;i++){
                    float a=float(i)*.523599;
                    vec3 s=texture2D(frame,pos+stepSize*vec2(cos(a),sin(a))*(1.5+mod(float(i),2.)*2.)).rgb;
                    float k=1.-smoothstep(.03,.16,length(s-c));sum+=s*k;weight+=k;
                }
                c=mix(c,sum/weight,warm*skin);
            }
            if(style>.5){
                float l=dot(c,vec3(.2126,.7152,.0722));
                vec3 fx=c;
                if(style<1.5) fx=mix(vec3(.065,.04,.26),vec3(1.,.72,.44),smoothstep(.0,.85,l));
                else if(style<2.5) fx=floor(c*5.+.5)/5.;
                else if(style<3.5) fx=1.-c;
                else if(style<4.5) fx=c*(.74+.26*sin(gl_FragCoord.y*2.0944))*vec3(.89,1.08,1.14);
                else if(style<5.5) fx=l*vec3(1.22,1.,.73);
                else if(style<6.5) fx=texture2D(frame,vec2(.5-abs(pos.x-.5),pos.y)).rgb;
                else if(style<7.5) fx=texture2D(frame,clamp(pos+vec2(.014*sin(42.*pos.y+seed*.03141593),0.),0.,1.)).rgb;
                else if(style<8.5){
                    vec3 dx=texture2D(frame,pos+vec2(stepSize.x,0.)).rgb-source.rgb;
                    vec3 dy=texture2D(frame,pos+vec2(0.,stepSize.y)).rgb-source.rgb;
                    fx=vec3(.03,.012,.09)+vec3(.23,.94,1.)*min(1.,3.*(length(dx)+length(dy)));
                }else if(style<9.5) fx=(mix(c,vec3(l),.62)-.4)*1.5+.4;
                else fx=clamp(1.5-abs(4.*l-vec3(3.,2.,1.)),0.,1.);
                c=mix(c,fx,intensity);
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
                p.setFloatUniform("block",block);p.setFloatUniform("skin",skin);
                p.setFloatUniform("style",style);p.setFloatUniform("intensity",intensity);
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
