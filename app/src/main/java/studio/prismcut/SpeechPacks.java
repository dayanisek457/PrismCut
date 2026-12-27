package studio.prismcut;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.*;

final class SpeechPacks {
    static final String[] voices={"Lessac · English US","Ryan · English US","Siwis · French","Tom · French","Whisper Small · English & French"};
    static final String[] ids={"en_US-lessac-high","en_US-ryan-high","fr_FR-siwis-medium","fr_FR-tom-medium","whisper-small-int8"};
    static final int WHISPER=4;
    static final String[] sha={
        "8619d204c7005866fe4f420181dfa79622af6a6222389f0b0818d2af31e0db0e",
        "6a71edf4d308b9cb2eaeadc8d1f3c6bf96120ecb7fe52c29a2b6e139c59760ed",
        "375909aa30842b3a4efa10b1beb1d761af792960ae6873b4d53889f96c66195b",
        "3d8258ef8466b5d5f2cc46c06e1415d3d01c9cbaeed8b6d5b3d152073672472c",
        "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9",
        "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee",
        "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"};
    static final String[] parts={"small-encoder.int8.onnx","small-decoder.int8.onnx","small-tokens.txt"};
    static final int[] mb={116,116,68,68,376};
    static File dir(Editor e,int id){return new File(e.getFilesDir(),"speech-v1-"+ids[id]);}
    static boolean ready(Editor e,int id){return new File(dir(e,id),"ready").isFile()&&valid(dir(e,id),id);}
    static boolean valid(File d,int id){
        if(id==WHISPER){
            for(String part:parts)if(new File(d,part).length()==0)return false;
            return true;
        }
        return new File(d,ids[id]+".onnx").length()>1000000&&new File(d,"tokens.txt").length()>0&&new File(d,"espeak-ng-data/phontab").isFile();
    }
    static void clean(File d){
        File[] children=d.listFiles();if(children!=null)for(File f:children)clean(f);
        d.delete();
    }
    static void check(AtomicBoolean stop)throws IOException{if(stop.get())throw new InterruptedIOException();}
    static void get(String url,File file,String hash,long limit,AtomicBoolean stop,IntConsumer progress)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(20000);c.setReadTimeout(45000);c.setRequestProperty("Accept-Encoding","identity");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try{
            if(c.getResponseCode()!=200||!"https".equals(c.getURL().getProtocol()))throw new IOException("Model server unavailable");
            long size=c.getContentLengthLong(),total=0;int last=-1;
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(file)){
                byte[] b=new byte[65536];
                for(int n;(n=in.read(b))!=-1;){
                    check(stop);if((total+=n)>limit)throw new IOException("Unexpected model size");
                    digest.update(b,0,n);out.write(b,0,n);
                    int current=(int)(100*total/(size>0?size:limit));
                    if(current!=last)progress.accept(last=current);
                }
            }
        }finally{c.disconnect();}
        StringBuilder found=new StringBuilder();for(byte b:digest.digest())found.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!hash.equals(found.toString()))throw new IOException("Model checksum failed. Retry download.");
    }
    static void unpack(File file,File d,int id,AtomicBoolean stop)throws Exception{
        String root="vits-piper-"+ids[id]+"/";
        try(TarArchiveInputStream in=new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(file),131072)))){
            byte[] buf=new byte[65536];
            for(TarArchiveEntry t;(t=in.getNextEntry())!=null;){
                check(stop);if(!t.isFile()||t.isSymbolicLink()||t.isLink()||!t.getName().startsWith(root))continue;
                File dest=new File(d,t.getName().substring(root.length()));
                if(!dest.getCanonicalPath().startsWith(d.getCanonicalPath()+"/"))throw new IOException("Invalid entry");
                dest.getParentFile().mkdirs();
                try(OutputStream out=new FileOutputStream(dest)){
                    for(int n;(n=in.read(buf))!=-1;){check(stop);out.write(buf,0,n);}
                }
            }
        }
        if(!valid(d,id))throw new IOException("Missing voice data");
    }
    static void ensure(Editor e,int id,Runnable done){
        if(ready(e,id)){done.run();return;}
        new android.app.AlertDialog.Builder(e).setTitle(voices[id])
            .setMessage("Download about "+mb[id]+" MB once for offline use? "+(id==WHISPER?"Whisper needs additional memory and takes longer than Quick captions.":"This voice uses Piper ONNX and its own pronunciation data."))
            .setNegativeButton("Cancel",null).setPositiveButton("Download",(dialog,i)->e.pro.run("Installing "+voices[id],(stop,progress)->{
                File dest=dir(e,id),tmp=new File(dest+".partial");
                clean(tmp);if(!tmp.mkdirs())throw new IOException("Cannot create voice folder");
                try{
                    if(tmp.getUsableSpace()<500000000L)throw new IOException("Free at least 500 MB");
                    if(id==WHISPER){
                        int[] weights={0,30,99,100};
                        for(int k=0;k<parts.length;k++){
                            check(stop);int from=weights[k],span=weights[k+1]-from;
                            get("https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/"+parts[k],
                                new File(tmp,parts[k]),sha[id+k],280000000L,stop,n->progress.accept(from+n*span/100));
                        }
                    }else{
                        File archive=new File(tmp,"voice.tar.bz2");
                        get("https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-"+ids[id]+".tar.bz2",
                            archive,sha[id],130000000L,stop,n->progress.accept(n*85/100));
                        unpack(archive,tmp,id,stop);archive.delete();
                    }
                    check(stop);clean(dest);
                    if(!tmp.renameTo(dest)||!new File(dest,"ready").createNewFile())throw new IOException("Cannot install model");
                    return done;
                }finally{clean(tmp);}
            })).show();
    }
}
