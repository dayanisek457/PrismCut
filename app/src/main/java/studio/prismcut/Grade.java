package studio.prismcut;

import android.content.Context;
import android.opengl.GLES20;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static studio.prismcut.Project.*;

/** Linear-light exposure and white balance, perceptual contrast and three tonal color ranges. */
final class Grade implements GlEffect {
    // A simple exposure / white balance / saturation correction needs no custom
    // texture round trip. Keep the full shader for masks, curves and tonal ranges.
    static androidx.media3.common.Effect effect(int[] g){
        for(int i=0;i<COUNT;i++)
            if(i!=EXP&&i!=TEMP&&i!=TINT&&i!=SAT&&i!=MIX&&g[i]!=0)return new Grade(g);
        if(g[SAT]<-10||g[SAT]>10||Math.abs(g[EXP])>16||Math.abs(g[TEMP])>4||Math.abs(g[TINT])>4)return new Grade(g);
        float[] matrix=balanceMatrix(g);
        return (RgbMatrix)(time,hdr)->matrix;
    }
    static float[] balanceMatrix(int[] g){
        float gain=(float)Math.pow(2,g[EXP]/50.0),w=g[TEMP]*.004f,t=g[TINT]*.003f;
        float[] gains={gain*(1+w+t*.5f),gain*(1-t),gain*(1-w+t*.5f)};
        float mix=1-g[MIX]*.01f,sat=1+g[SAT]*.01f;
        float[] y={.2126f,.7152f,.0722f};
        float[] m=new float[16];m[15]=1;
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)
            m[4*i+j]=(i==j?1-mix:0)+mix*gains[i]*((i==j?sat:0)+(1-sat)*y[i]);
        return m;
    }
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
        uniform vec3 balance,low,mid,high,offset,curve,redCurve,greenCurve,blueCurve,qualifier;
        uniform vec4 windowMask,ranges;
        uniform vec2 softnessInvert;
        float gate(float x,float lowLimit,float upperTrim){
            float f=max(.00001,softnessInvert.x);
            float lower=lowLimit<=0.?1.:smoothstep(lowLimit-f,lowLimit,x);
            float upper=upperTrim<=0.?1.:1.-smoothstep(1.-upperTrim,1.-upperTrim+f,x);
            return lower*upper;
        }
        float mapTone(float x,vec3 points){
            if(x<.25)return mix(0.,points.x,x*4.);
            if(x<.5)return mix(points.x,points.y,x*4.-1.);
            if(x<.75)return mix(points.y,points.z,x*4.-2.);
            return mix(points.z,1.,x*4.-3.);
        }
        float hueGate(vec3 rgb){
            if(qualifier.y<=0.)return 1.;
            vec2 chroma=vec2(2.*rgb.r-rgb.g-rgb.b,1.73205*(rgb.g-rgb.b));
            if(length(chroma)<.003)return 0.;
            float angle=atan(chroma.y,chroma.x);
            float distanceToHue=abs(atan(sin(angle-qualifier.x),cos(angle-qualifier.x)));
            return (1.-smoothstep(qualifier.y*.6,qualifier.y,distanceToHue))*smoothstep(.0,.08,length(chroma));
        }
        uniform float contrast,saturation,vignette;
        void main(){
            vec4 source=texture2D(frame,uv);
            vec3 c=pow(max(source.rgb*balance,vec3(0.0)),vec3(0.454545));
            const vec3 luma=vec3(.2126,.7152,.0722);
            float y=clamp(dot(c,luma),0.,1.);
            float a=1.-smoothstep(.0,.56,y);
            float b=smoothstep(.44,1.,y);
            c+=offset+low*a+mid*(1.-a-b)+high*b;
            c=(c-.46)*contrast+.46;
            c=mix(vec3(dot(c,luma)),c,saturation);
            c*=1.-vignette*smoothstep(.16,.71,distance(uv,vec2(.5)));
            c=clamp(c,0.,1.);
            c=vec3(mapTone(mapTone(c.r,curve),redCurve),
                   mapTone(mapTone(c.g,curve),greenCurve),
                   mapTone(mapTone(c.b,curve),blueCurve));
            float windowWeight=1.;
            if(windowMask.w!=0.){
                float outWeight=smoothstep(.72,1.,length(uv-windowMask.xy)/windowMask.z);
                windowWeight=windowMask.w>0.?1.-outWeight:outWeight;
            }
            vec3 display=pow(max(source.rgb,vec3(0.)),vec3(.454545));
            float hi=max(display.r,max(display.g,display.b));
            float lo=min(display.r,min(display.g,display.b));
            float sat=(hi-lo)/max(.00001,1.-abs(hi+lo-1.));
            float key=hueGate(source.rgb)*gate(sat,ranges.x,ranges.y)*gate(dot(display,luma),ranges.z,ranges.w);
            float weight=windowWeight*mix(key,1.-key,softnessInvert.y)*qualifier.z;
            gl_FragColor=vec4(mix(source.rgb,pow(c,vec3(2.2)),weight),source.a);
        }
        """;
    static float[] points(int[] values,int channel){
        float[] p=new float[3];
        for(int i=0;i<3;i++)p[i]=Math.max(0,Math.min(1,(i+1)*.25f+values[channel+i]*.01f));
        return p;
    }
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
                p.setFloatsUniform("offset",tone(g,OFFSET_X,OFFSET));
                p.setFloatsUniform("curve",points(g,CURVE));
                p.setFloatsUniform("redCurve",points(g,RED));
                p.setFloatsUniform("greenCurve",points(g,GREEN));
                p.setFloatsUniform("blueCurve",points(g,BLUE));
                p.setFloatsUniform("qualifier",new float[]{(float)Math.toRadians(g[HUE]),(float)Math.toRadians(g[WIDTH]),1-g[MIX]*.01f});
                p.setFloatsUniform("ranges",new float[]{g[SAT_MIN]*.01f,g[SAT_CUT]*.01f,g[LUM_MIN]*.01f,g[LUM_CUT]*.01f});
                p.setFloatsUniform("softnessInvert",new float[]{g[SOFT]*.01f,g[INVERT]});
                p.setFloatsUniform("windowMask",new float[]{.5f+.005f*g[CX],.5f-.005f*g[CY],.35f+.005f*g[RADIUS],g[WINDOW]});
                p.setFloatUniform("contrast",1+g[CONTRAST]*.01f);
                p.setFloatUniform("saturation",1+g[SAT]*.01f);
                p.setFloatUniform("vignette",g[VIGNETTE]*.01f);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h){return new Size(w,h);}
        public void drawFrame(int texture,long time) throws VideoFrameProcessingException{
            try{
                p.use();p.setSamplerTexIdUniform("frame",texture,0);
                p.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void release() throws VideoFrameProcessingException{
            super.release();
            try{p.delete();}catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
