package studio.prismcut;
import ai.onnxruntime.*;
import android.content.Context;
import java.io.*;

final class LocalNet {
    static final OrtEnvironment env=OrtEnvironment.getEnvironment();
    static OrtSession open(Context ctx,String asset)throws IOException,OrtException{
        try(InputStream in=ctx.getAssets().open(asset);OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
            options.setIntraOpNumThreads(3);options.setInterOpNumThreads(1);
            options.setMemoryPatternOptimization(false);
            byte[] data=new byte[in.available()];
            new DataInputStream(in).readFully(data);
            return env.createSession(data,options);
        }
    }
}
