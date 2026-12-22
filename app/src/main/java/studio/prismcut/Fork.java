package studio.prismcut;
import android.content.Context;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.*;
import androidx.media3.effect.*;
import static android.opengl.GLES20.*;
import java.util.*;

final class Fork implements GlEffect {
    static final String[] modes={"Serial","B over A","Screen","Multiply","Add","B as matte"};
    static final String MERGE="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame,other;
        uniform vec2 mixMode;
        void main(){
            vec4 a=texture2D(frame,uv),b=texture2D(other,uv);
            float mode=mixMode.x;
            float beta=b.a*mixMode.y;
            vec3 blend=b.rgb;
            if(mode>4.5){
                gl_FragColor=vec4(a.rgb,a.a*mix(1.,b.a,mixMode.y));return;
            }
            if(mode>3.5)blend=min(vec3(1.),a.rgb+b.rgb);
            else if(mode>2.5)blend=a.rgb*b.rgb;
            else if(mode>1.5)blend=a.rgb+b.rgb-a.rgb*b.rgb;
            float alpha=beta+a.a*(1.-beta);
            vec3 premul=beta*mix(b.rgb,blend,a.a)+(1.-beta)*a.a*a.rgb;
            gl_FragColor=vec4(premul/max(alpha,.00001),alpha);
        }
        """;
    static final String BLUR="""
        precision highp float;
        varying vec2 uv;
        uniform sampler2D frame;
        uniform vec2 offset;
        void main(){
            vec4 v=vec4(0.);
            float total=0.;
            for(int i=-6;i<=6;i++){
                float k=float(i);
                float weight=exp(-k*k*.125);
                v+=texture2D(frame,uv+k*offset)*weight;total+=weight;
            }
            gl_FragColor=v/total;
        }
        """;
    final Layer layer;
    Fork(Layer l){layer=l;}
    public GlShaderProgram toGlShaderProgram(Context ctx,boolean hdr)throws VideoFrameProcessingException{return new Shader(hdr);}
    final class Shader extends BaseGlShaderProgram {
        final GlProgram node,blur,merge;
        final int[] textures=new int[3],fb=new int[3],saved=new int[1];
        int w,h;
        GlProgram program(String source)throws Exception{
            GlProgram p=new GlProgram(Cutout.VERT,source);
            p.setBufferAttribute("position",GlUtil.getNormalizedCoordinateBounds(),4);
            return p;
        }
        Shader(boolean hdr)throws VideoFrameProcessingException{
            super(hdr,1);
            try{
                node=program(NodePass.FRAG);blur=program(BLUR);merge=program(MERGE);
                merge.setFloatsUniform("mixMode",new float[]{layer.mode,layer.mix*.01f});
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        void free()throws Exception{
            for(int i=0;i<3;i++){
                if(fb[i]!=0)GlUtil.deleteFbo(fb[i]);
                if(textures[i]!=0)GlUtil.deleteTexture(textures[i]);
                fb[i]=textures[i]=0;
            }
        }
        public Size configure(int width,int height)throws VideoFrameProcessingException{
            try{
                w=width;h=height;free();
                for(int i=0;i<3;i++){
                    textures[i]=GlUtil.createTexture(w,h,false);fb[i]=GlUtil.createFboForTexture(textures[i]);
                }
                return new Size(w,h);
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        void draw(GlProgram p,int input)throws Exception{
            p.use();p.setSamplerTexIdUniform("frame",input,0);p.bindAttributesAndUniforms();glDrawArrays(GL_TRIANGLE_STRIP,0,4);
        }
        int branch(List<int[]> list,int input,int keep)throws Exception{
            for(int[] v:list)if(v[1]==0){
                for(int axis=0;axis<(v[0]==5?2:1);axis++){
                    int target=0;
                    while(textures[target]==input||textures[target]==keep)target++;
                    GlUtil.focusFramebufferUsingCurrentContext(fb[target],w,h);
                    if(v[0]==5){
                        blur.setFloatsUniform("offset",new float[]{axis==0?v[2]*.1f/w:0,axis==1?v[2]*.1f/h:0});
                        draw(blur,input);
                    }else{
                        node.setFloatsUniform("rect",new float[]{.5f+v[3]*.005f,.5f-v[4]*.005f,v[5]*.005f,v[6]*.005f});
                        node.setFloatsUniform("params",new float[]{v[0],v[2]*.01f,Math.max(.001f,v[7]*.01f),v[8]});
                        draw(node,input);
                    }
                    input=textures[target];
                }
            }
            return input;
        }
        public void drawFrame(int texture,long time)throws VideoFrameProcessingException{
            try{
                glGetIntegerv(GL_FRAMEBUFFER_BINDING,saved,0);
                int a,b;
                try{a=branch(layer.passes,texture,0);b=branch(layer.branch,texture,a);}
                finally{GlUtil.focusFramebufferUsingCurrentContext(saved[0],w,h);}
                merge.setSamplerTexIdUniform("other",b,1);draw(merge,a);GlUtil.checkGlError();
            }catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
        public void release()throws VideoFrameProcessingException{
            super.release();
            try{free();node.delete();blur.delete();merge.delete();}catch(Exception e){throw new VideoFrameProcessingException(e);}
        }
    }
}
