package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static android.opengl.GLES20.*;

/** GPU inference and linear BT.2020 mastering. Each effect owns one pass. */
final class Finish implements GlEffect {
    static final String ZOOM="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec2 stepUV;
        float luma(vec2 p){return dot(texture2D(frame,p).rgb,vec3(.2126,.7152,.0722));}
        void main(){
            vec2 t=uv/stepUV;
            vec2 p=(floor(t)+.5)*stepUV;
            float m=luma(p);
            float x0=luma(p-stepUV)-m;
            float x1=luma(p-stepUV*vec2(0.,1.))-m;
            float x2=luma(p+stepUV*vec2(1.,-1.))-m;
            float x3=luma(p-stepUV*vec2(1.,0.))-m;
            float x5=luma(p+stepUV*vec2(1.,0.))-m;
            float x6=luma(p+stepUV*vec2(-1.,1.))-m;
            float x7=luma(p+stepUV*vec2(0.,1.))-m;
            float x8=luma(p+stepUV)-m;
            NETWORK
            vec2 q=step(vec2(.5),fract(t));
            float delta=mix(mix(residual.x,residual.y,q.x),mix(residual.z,residual.w,q.x),q.y);
            vec4 src=texture2D(frame,uv);
            gl_FragColor=vec4(clamp(src.rgb+vec3(m+delta-luma(uv)),0.,1.),src.a);
        }
        """;
    static final String FILL="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 rect;
        void main(){
            vec2 p=(uv-rect.xy)/rect.zw+.5;
            vec4 c=texture2D(frame,uv);
            float d=max(abs(p.x-.5),abs(p.y-.5));
            if(d>=.5){gl_FragColor=c;return;}
            vec2 a=rect.xy-.52*rect.zw,b=rect.xy+.52*rect.zw;
            vec3 x0=texture2D(frame,a).rgb;
            vec3 x1=texture2D(frame,vec2(uv.x,a.y)).rgb;
            vec3 x2=texture2D(frame,vec2(b.x,a.y)).rgb;
            vec3 x3=texture2D(frame,vec2(b.x,uv.y)).rgb;
            vec3 x4=texture2D(frame,b).rgb;
            vec3 x5=texture2D(frame,vec2(uv.x,b.y)).rgb;
            vec3 x6=texture2D(frame,vec2(a.x,b.y)).rgb;
            vec3 x7=texture2D(frame,vec2(a.x,uv.y)).rgb;
            vec3 base=.5*(mix(x7,x3,p.x)+mix(x1,x5,p.y));
            x0-=base;x1-=base;x2-=base;x3-=base;x4-=base;x5-=base;x6-=base;x7-=base;
            vec3 x8=vec3(p.x-.5),x9=vec3(p.y-.5);
            NETWORK
            gl_FragColor=vec4(mix(clamp(base+residual,0.,1.),c.rgb,smoothstep(.42,.5,d)),c.a);
        }
        """;
    static final String MASTER="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 trim;
        void main(){
            vec4 c=texture2D(frame,uv);
            vec3 rgb=max(c.rgb*exp2(trim.x),vec3(0.));
            float y=dot(rgb,vec3(.2627,.6780,.0593));
            rgb=max(vec3(0.),mix(vec3(y),rgb,trim.y));
            float hi=max(max(rgb.r,rgb.g),rgb.b);
            float k=trim.z*trim.w;
            if(hi>k){
                float span=max(.000001,trim.z-k);
                rgb*=(k+span*(1.-exp((k-hi)/span)))/hi;
            }
            gl_FragColor=vec4(min(rgb,vec3(trim.z)),c.a);
        }
        """;
    static final String MONITOR="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 calibration,response;
        float compensate(float y){
            if(response.w<=0.)return y;
            if(y<.01)return response.x*y/.01;
            if(y<.0203)return mix(response.x,response.y,(y-.01)/.0103);
            if(y<.04)return mix(response.y,response.z,(y-.0203)/.0197);
            if(y<.1)return mix(response.z,response.w,(y-.04)/.06);
            return response.w+(y-.1)*(1.-response.w)/.9;
        }
        void main(){
            vec3 c=texture2D(frame,uv).rgb;
            if(calibration.w>0.5){
                float x=uv.x;
                float patch=x<.2?0.:x<.4?.01:x<.6?.0203:x<.8?.04:.1;
                c=vec3(patch);
            }
            float y=dot(c,vec3(.2627,.678,.0593));
            if(y>.000001)c*=compensate(y)/y;
            gl_FragColor=vec4(clamp(c*calibration.rgb,0.,1.),1.);
        }
        """;
    float[] response=new float[4];
    Finish(Project p,boolean patches){
        if(p.response!=null)response=p.response.clone();
        code=MONITOR;duration=0;
        settings=new float[]{p.red*.001f,p.green*.001f,p.blue*.001f,patches?1:0};
    }
    final String code;
    final float[] settings;
    final long duration;
    Finish(Project.Clip c){
        code=FILL;duration=Math.max(1,c.out-c.in)*1000;
        settings=new float[]{c.rx,c.ry,c.rw,c.rh,c.ex,c.ey};
    }
    Finish(){code=ZOOM;settings=null;duration=0;}
    Finish(Project p){
        code=MASTER;duration=0;
        settings=new float[]{p.ev*.01f,p.chroma*.01f,p.peak*.001f,p.knee*.01f};
    }
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{
        if((code==MASTER||code==MONITOR)&&!hdr)throw new VideoFrameProcessingException(new IOException("HDR pipeline required"));
        return new Shader(ctx,hdr);
    }
    final class Shader extends BaseGlShaderProgram {
        final GlProgram program;
        Shader(Context ctx,boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                String src=code;
                if(code!=MASTER&&code!=MONITOR)try(BufferedReader r=new BufferedReader(new InputStreamReader(ctx.getAssets().open(code==ZOOM?"zoom.glsl":"fill.glsl"),StandardCharsets.UTF_8))){
                    StringBuilder b=new StringBuilder();for(String line;(line=r.readLine())!=null;)b.append(line).append('\n');
                    src=src.replace("NETWORK",b);
                }
                program=new GlProgram(Cutout.VERT,src);
                program.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                if(code==MONITOR){program.setFloatsUniform("calibration",settings);program.setFloatsUniform("response",response);}
                if(code==MASTER)program.setFloatsUniform("trim",settings);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int w,int h)throws VideoFrameProcessingException{
            if(code==ZOOM){
                program.setFloatsUniform("stepUV",new float[]{1f/w,1f/h});
                int[] limit=new int[1];glGetIntegerv(GL_MAX_TEXTURE_SIZE,limit,0);
                if(w>2048||h>2048||Math.max(w,h)*2>limit[0])
                    throw new VideoFrameProcessingException(new IOException("Neural 2× needs a smaller input. Disable it for this shot."));
                return new Size(w*2,h*2);
            }
            return new Size(w,h);
        }
        long first=Long.MIN_VALUE;
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                if(code==FILL){
                    if(first==Long.MIN_VALUE||time<first)first=time;
                    float t=Math.min(1,(time-first)/(float)duration);
                    float x=settings[0]+t*(settings[4]-settings[0]),y=settings[1]+t*(settings[5]-settings[1]);
                    program.setFloatsUniform("rect",new float[]{.5f+.005f*x,.5f-.005f*y,settings[2]*.01f,settings[3]*.01f});
                }
                program.use();program.setSamplerTexIdUniform("frame",texture,0);
                program.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();try{program.delete();}catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
