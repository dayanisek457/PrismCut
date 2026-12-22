package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import java.nio.*;
import static android.opengl.GLES20.*;

/** Two-frame motion-gated noise reduction, edge-aware spatial filter and translation correction. */
final class Clean implements GlEffect {
    final int mode,noise;
    Clean(Project.Clip c){mode=c.motionMode;noise=c.noise;}
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,history;
        uniform vec2 pixel,shift;
        uniform float amount,temporal,zoom;
        void main(){
            vec2 p=clamp((uv-.5)/zoom+.5+shift,vec2(0.),vec2(1.));
            vec4 source=texture2D(frame,p);
            vec3 c=source.rgb;
            if(amount>0.){
                vec3 sum=c;
                float norm=1.;
                for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
                    vec3 neighbor=texture2D(frame,p+pixel*vec2(float(i),float(j))).rgb;
                    vec3 d=neighbor-c;
                    float weight=1./(1.+500.*dot(d,d));
                    norm+=weight;sum+=weight*neighbor;
                }
                vec3 old=texture2D(history,p).rgb;
                float stillness=1.-smoothstep(.01,.1,length(old-c));
                c=mix(c,sum/norm,amount);
                c=mix(c,old,temporal*amount*stillness*.42);
            }
            gl_FragColor=vec4(c,source.a);
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(hdr);}
    final class Shader extends BaseGlShaderProgram{
        GlProgram small,main;
        int target,fbo,history,w,h;
        long last=Long.MIN_VALUE;
        final int[] saved=new int[1];
        int[] previous=new int[128*128],current=new int[128*128];
        final ByteBuffer pixels=Cutout.direct(128*128*4);
        final Motion path=new Motion();
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                main=new GlProgram(Cutout.VERT,FRAG);
                main.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                if(mode!=0){
                    small=new GlProgram(Cutout.VERT,Cutout.SAMPLE);
                    small.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                    target=GlUtil.createTexture(128,128,false);fbo=GlUtil.createFboForTexture(target);
                }
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int width,int height)throws VideoFrameProcessingException{
            w=width;h=height;last=Long.MIN_VALUE;
            try{
                if(history!=0)GlUtil.deleteTexture(history);
                if(noise>0)history=GlUtil.createTexture(w,h,false);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
            return new Size(w,h);
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                boolean consecutive=last!=Long.MIN_VALUE&&time>last&&time-last<200000;
                if(mode!=0){
                    glGetIntegerv(GL_FRAMEBUFFER_BINDING,saved,0);
                    try{
                        GlUtil.focusFramebufferUsingCurrentContext(fbo,128,128);
                        small.use();small.setSamplerTexIdUniform("frame",texture,0);
                        small.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
                        pixels.clear();glReadPixels(0,0,128,128,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
                    }finally{GlUtil.focusFramebufferUsingCurrentContext(saved[0],w,h);}
                    for(int i=0;i<current.length;i++)current[i]=pixels.get(i*4+1)&255;
                    if(consecutive)path.update(previous,current,mode);else path.x=path.y=0;
                    int[] tmp=previous;previous=current;current=tmp;
                }
                main.use();main.setSamplerTexIdUniform("frame",texture,0);
                main.setSamplerTexIdUniform("history",history==0?texture:history,1);
                main.setFloatsUniform("pixel",new float[]{1f/w,1f/h});
                main.setFloatsUniform("shift",new float[]{path.x/128,path.y/128});
                main.setFloatUniform("zoom",mode==0?1:mode==1?1.18f:1.55f);
                main.setFloatUniform("amount",noise*.01f);
                main.setFloatUniform("temporal",consecutive?1:0);
                main.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
                if(history!=0){
                    glBindTexture(GL_TEXTURE_2D,history);
                    glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,w,h);
                }
                last=time;GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void flush(){last=Long.MIN_VALUE;super.flush();}
        public void release()throws VideoFrameProcessingException{
            super.release();
            try{
                main.delete();if(history!=0)GlUtil.deleteTexture(history);
                if(small!=null){small.delete();GlUtil.deleteFbo(fbo);GlUtil.deleteTexture(target);}
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
