package studio.prismcut;
import android.content.Context;
import android.opengl.GLES20;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import java.nio.*;
import java.io.*;
import org.tensorflow.lite.Interpreter;
import static android.opengl.GLES20.*;

/** Local semantic matte. Frame and matte stay in GL bottom-up order, tensor rows are top-down. */
final class Cutout implements GlEffect {
    static final int N=257,PIX=N*N;
    static final String[] names={"Off","Green screen","Blue screen","Person","Dog","Cat","Car","Aeroplane","Bicycle","Motorbike","Bird","Boat","Bus","Horse","Train"};
    static final int[] classes={0,0,0,15,12,8,7,1,2,14,3,4,6,13,19};
    final int mode,edge,backdrop;
    Cutout(Layer l){mode=l.keyMode;edge=l.edge;backdrop=-1;}
    Cutout(Project.Clip c){mode=c.subject;edge=c.threshold;backdrop=c.backdrop;}
    static final String VERT="""
        attribute vec4 position;
        varying vec2 uv;
        void main(){gl_Position=position;uv=.5+.5*position.xy;}
        """;
    static final String SAMPLE="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        void main(){gl_FragColor=vec4(pow(max(texture2D(frame,uv).rgb,vec3(0.)),vec3(.454545)),1.);}
        """;
    static final String FRAG="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,matte;
        uniform float mode,edge,backdrop;
        void main(){
            vec4 c=texture2D(frame,uv);
            float a;
            if(mode>2.5){
                a=smoothstep(.15,.85,texture2D(matte,uv).r);
            }else{
                float d=mode<1.5?c.g-max(c.r,c.b):c.b-max(c.r,c.g);
                a=1.-smoothstep(edge*.5,edge+.04,d);
            }
            if(backdrop<0.){
                gl_FragColor=vec4(c.rgb,c.a*a);
            }else{
                vec3 bg=backdrop<.5?vec3(0.):backdrop<1.5?vec3(1.):vec3(0.,1.,0.);
                if(backdrop>2.5){
                    bg=vec3(0.);
                    for(int i=-2;i<=2;++i)for(int j=-2;j<=2;++j){
                        vec2 offset=vec2(float(i),float(j))*.012;
                        bg+=texture2D(frame,clamp(uv+offset,0.,1.)).rgb*.04;
                    }
                    bg*=.54;
                }
                gl_FragColor=vec4(mix(bg,c.rgb,a),1.);
            }
        }
        """;
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{
        return new Shader(ctx,hdr);
    }
    static ByteBuffer direct(int n){return ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder());}
    final class Shader extends BaseGlShaderProgram{
        GlProgram down,blend;
        Interpreter net;
        int target,fbo,mask,w,h;
        ByteBuffer rgba,input,output;
        final int[] saved=new int[1];
        Shader(Context ctx,boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                blend=new GlProgram(VERT,FRAG);
                blend.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                blend.setFloatUniform("backdrop",backdrop);blend.setFloatUniform("mode",mode);blend.setFloatUniform("edge",edge*.005f);
                if(mode>=3){
                    down=new GlProgram(VERT,SAMPLE);
                    down.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
                    try(InputStream s=ctx.getAssets().open("deeplab_v3.tflite")){
                        ByteBuffer model=direct(s.available());byte[] buf=new byte[16384];
                        for(int n;(n=s.read(buf))!=-1;)model.put(buf,0,n);
                        model.rewind();net=new Interpreter(model,new Interpreter.Options().setNumThreads(3));
                    }
                    rgba=direct(PIX*4);input=direct(PIX*12);output=direct(PIX*21*4);
                    target=GlUtil.createTexture(N,N,false);fbo=GlUtil.createFboForTexture(target);
                    mask=GlUtil.createTexture(N,N,false);
                }
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public Size configure(int width,int height){w=width;h=height;return new Size(w,h);}
        void infer(){
            input.clear();
            for(int y=N-1;y>=0;y--)for(int x=0;x<N;x++){
                int pos=(y*N+x)*4;
                for(int c=0;c<3;c++)input.putFloat((rgba.get(pos+c)&255)/127.5f-1);
            }
            input.rewind();output.clear();net.run(input,output);output.rewind();
            FloatBuffer scores=output.asFloatBuffer();
            int id=classes[mode];float bias=(edge-50)*.1f;
            for(int y=N-1;y>=0;y--)for(int x=0;x<N;x++){
                float best=-Float.MAX_VALUE,subject=0;
                for(int j=0;j<21;j++){
                    float v=scores.get();if(j==id)subject=v;else best=Math.max(best,v);
                }
                int value=Math.max(0,Math.min(255,Math.round(128+(subject-best-bias)*64)));
                rgba.put((y*N+x)*4,(byte)value);
            }
            rgba.rewind();
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                if(net!=null){
                    glGetIntegerv(GL_FRAMEBUFFER_BINDING,saved,0);
                    try{
                        GlUtil.focusFramebufferUsingCurrentContext(fbo,N,N);
                        down.use();down.setSamplerTexIdUniform("frame",texture,0);
                        down.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
                        rgba.clear();glReadPixels(0,0,N,N,GL_RGBA,GL_UNSIGNED_BYTE,rgba);
                        infer();glBindTexture(GL_TEXTURE_2D,mask);
                        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,N,N,GL_RGBA,GL_UNSIGNED_BYTE,rgba);
                    }finally{GlUtil.focusFramebufferUsingCurrentContext(saved[0],w,h);}
                }
                blend.use();blend.setSamplerTexIdUniform("frame",texture,0);
                blend.setSamplerTexIdUniform("matte",net==null?texture:mask,1);
                blend.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
                GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            if(net!=null)net.close();
            super.release();
            try{
                blend.delete();
                if(down!=null){down.delete();GlUtil.deleteFbo(fbo);GlUtil.deleteTexture(target);GlUtil.deleteTexture(mask);}
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
