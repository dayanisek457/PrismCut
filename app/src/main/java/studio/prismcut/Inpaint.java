package studio.prismcut;
import ai.onnxruntime.*;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import java.util.*;
import java.nio.*;
import static android.opengl.GLES20.*;

/** MI-GAN on a square source-space crop. Preserve pixels outside the feathered mask. */
final class Inpaint implements GlEffect {
    static final int N=512,P=N*N;
    static final String CROP="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec4 crop;
        void main(){
            vec3 c=texture2D(frame,crop.xy+uv*crop.zw).rgb;
            gl_FragColor=vec4(pow(max(c,vec3(0.)),vec3(.454545)),1.);
        }
        """;
    static final String BLEND="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,patch;
        uniform vec4 crop,rect;
        void main(){
            vec2 d=abs((uv-rect.xy)/rect.zw);
            float a=1.-smoothstep(.435,.5,max(d.x,d.y));
            vec4 source=texture2D(frame,uv);
            vec3 filled=pow(texture2D(patch,(uv-crop.xy)/crop.zw).rgb,vec3(2.2));
            gl_FragColor=vec4(mix(source.rgb,filled,a),source.a);
        }
        """;
    final Project.Clip clip;
    Inpaint(Project.Clip c){clip=c.copy();}
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(ctx);}
    static float origin(float center,float edge){return edge>1?(1-edge)*.5f:Math.max(0,Math.min(1-edge,center-edge*.5f));}
    final class Shader extends BaseGlShaderProgram {
        final ByteBuffer pixels=Cutout.direct(4*P),rgb=Cutout.direct(3*P),mask=Cutout.direct(P);
        final int[] saved=new int[1];
        GlProgram crop,blend;
        OrtSession net;
        int target,fbo,patch,w,h;
        long first=Long.MIN_VALUE;
        Shader(Context ctx)throws VideoFrameProcessingException{
            super(false,1);
            try{
                crop=new GlProgram(Cutout.VERT,CROP);blend=new GlProgram(Cutout.VERT,BLEND);
                for(GlProgram g:new GlProgram[]{crop,blend})g.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                target=GlUtil.createTexture(N,N,false);fbo=GlUtil.createFboForTexture(target);
                patch=GlUtil.createTexture(N,N,false);
                net=LocalNet.open(ctx,"mi.onnx");
            }catch(Exception|LinkageError e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int width,int height){w=width;h=height;first=Long.MIN_VALUE;return new Size(w,h);}
        public void flush(){first=Long.MIN_VALUE;super.flush();}
        void infer(float[] area,float[] rect)throws Exception{
            int left=(int)Math.floor(N*(rect[0]-.5f*rect[2]-area[0])/area[2]);
            int right=(int)Math.ceil(N*(rect[0]+.5f*rect[2]-area[0])/area[2]);
            int low=(int)Math.floor(N*(rect[1]-.5f*rect[3]-area[1])/area[3]);
            int high=(int)Math.ceil(N*(rect[1]+.5f*rect[3]-area[1])/area[3]);
            for(int y=0;y<N;y++)for(int x=0;x<N;x++){
                int pos=(N-y-1)*N+x,idx=y*N+x;
                for(int k=0;k<3;k++)rgb.put(k*P+idx,pixels.get(pos*4+k));
                mask.put(idx,(byte)(x>=left&&x<right&&N-1-y>=low&&N-1-y<high?0:255));
            }
            rgb.rewind();mask.rewind();
            try(OnnxTensor im=OnnxTensor.createTensor(LocalNet.env,rgb,new long[]{1,3,N,N},OnnxJavaType.UINT8);
                OnnxTensor m=OnnxTensor.createTensor(LocalNet.env,mask,new long[]{1,1,N,N},OnnxJavaType.UINT8)){
                Map<String,OnnxTensor> args=new HashMap<>();args.put("image",im);args.put("mask",m);
                try(OrtSession.Result result=net.run(args)){
                    ByteBuffer out=((OnnxTensor)result.get(0)).getByteBuffer();
                    for(int y=0;y<N;y++)for(int x=0;x<N;x++){
                        int pos=(N-y-1)*N+x,idx=y*N+x;
                        for(int k=0;k<3;k++)pixels.put(pos*4+k,out.get(k*P+idx));
                    }
                }
            }
        }
        void draw(GlProgram g,int texture,float[] area)throws Exception{
            g.use();g.setFloatsUniform("crop",area);g.setSamplerTexIdUniform("frame",texture,0);
            g.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                if(first==Long.MIN_VALUE||time<first)first=time;
                float t=Math.min(1,(time-first)/(1000f*Math.max(1,clip.out-clip.in)));
                float x=.5f+.005f*(clip.rx+t*(clip.ex-clip.rx)),y=.5f-.005f*(clip.ry+t*(clip.ey-clip.ry));
                float[] rect={x,y,clip.rw*.01f,clip.rh*.01f};
                float edge=Math.max(Math.min(w,h)*.35f,Math.max(rect[2]*w,rect[3]*h)*2.4f);
                float[] area={origin(x,edge/w),origin(y,edge/h),edge/w,edge/h};
                glGetIntegerv(GL_FRAMEBUFFER_BINDING,saved,0);
                try{
                    GlUtil.focusFramebufferUsingCurrentContext(fbo,N,N);draw(crop,texture,area);
                    pixels.clear();glReadPixels(0,0,N,N,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
                }finally{GlUtil.focusFramebufferUsingCurrentContext(saved[0],w,h);}
                infer(area,rect);pixels.rewind();glBindTexture(GL_TEXTURE_2D,patch);
                glTexSubImage2D(GL_TEXTURE_2D,0,0,0,N,N,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
                blend.setSamplerTexIdUniform("patch",patch,1);blend.setFloatsUniform("rect",rect);
                draw(blend,texture,area);GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();
            try{net.close();crop.delete();blend.delete();GlUtil.deleteTexture(target);GlUtil.deleteFbo(fbo);GlUtil.deleteTexture(patch);}
            catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
