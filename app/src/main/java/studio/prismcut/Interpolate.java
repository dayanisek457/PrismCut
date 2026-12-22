package studio.prismcut;
import android.content.Context;
import androidx.media3.common.*;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static android.opengl.GLES20.*;

/** One midpoint between adjacent frames. Estimate local flow from the 2x2 gradient tensor. */
final class Interpolate implements GlEffect {
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,history;
        uniform vec2 stepSize;
        uniform float midpoint;
        float luma(vec3 x){return dot(x,vec3(.2126,.7152,.0722));}
        void main(){
            vec4 now=texture2D(frame,uv);
            if(midpoint<.5){gl_FragColor=now;return;}
            vec2 dx=vec2(stepSize.x,0.),dy=vec2(0.,stepSize.y);
            float xx=.0002,yy=.0002,xy=0.,xt=0.,yt=0.;
            for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
                vec2 p=uv+vec2(float(x),float(y))*stepSize;
                float gx=luma(texture2D(history,p+dx).rgb-texture2D(history,p-dx).rgb)*.5;
                float gy=luma(texture2D(history,p+dy).rgb-texture2D(history,p-dy).rgb)*.5;
                float gt=luma(texture2D(frame,p).rgb-texture2D(history,p).rgb);
                xx+=gx*gx;yy+=gy*gy;xy+=gx*gy;xt+=gx*gt;yt+=gy*gt;
            }
            vec2 flow=vec2(xy*yt-yy*xt,xy*xt-xx*yt)/(xx*yy-xy*xy);
            vec2 shift=clamp(flow,vec2(-2.),vec2(2.))*stepSize*.5;
            vec4 a=texture2D(history,uv-shift),b=texture2D(frame,uv+shift);
            gl_FragColor=length(a.rgb-b.rgb)>.45?texture2D(history,uv):mix(a,b,.5);
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Program(hdr);}
    static final class Program extends BaseGlShaderProgram{
        final GlProgram program;
        int previous,w,h,free;long last=Long.MIN_VALUE;
        boolean middle;
        Program(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,2);
            try{
                program=new GlProgram(Cutout.VERT,FRAG);
                program.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        @Override public void setInputListener(InputListener upstream){
            free=0;
            super.setInputListener(new InputListener(){
                public void onReadyToAcceptInputFrame(){if(++free==2)upstream.onReadyToAcceptInputFrame();}
                public void onInputFrameProcessed(GlTextureInfo t){if(!middle)upstream.onInputFrameProcessed(t);}
                public void onFlush(){free=0;last=Long.MIN_VALUE;upstream.onFlush();}
            });
        }
        @Override public void queueInputFrame(GlObjectsProvider provider,GlTextureInfo texture,long us){
            if(w==texture.width&&h==texture.height&&last!=Long.MIN_VALUE&&us-last>1&&us-last<250000){
                middle=true;free--;super.queueInputFrame(provider,texture,last+(us-last)/2);
            }
            middle=false;free--;super.queueInputFrame(provider,texture,us);last=us;
        }
        @Override public void signalEndOfCurrentInputStream(){last=Long.MIN_VALUE;super.signalEndOfCurrentInputStream();}
        public Size configure(int width,int height)throws VideoFrameProcessingException{
            w=width;h=height;
            try{
                if(previous!=0)GlUtil.deleteTexture(previous);
                previous=GlUtil.createTexture(w,h,false);
                program.setFloatsUniform("stepSize",new float[]{2f/w,2f/h});
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
            return new Size(w,h);
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                program.use();program.setSamplerTexIdUniform("frame",texture,0);
                program.setSamplerTexIdUniform("history",previous,1);
                program.setFloatUniform("midpoint",middle?1:0);
                program.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
                if(!middle){glBindTexture(GL_TEXTURE_2D,previous);glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,w,h);}
                GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();
            try{program.delete();if(previous!=0)GlUtil.deleteTexture(previous);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
