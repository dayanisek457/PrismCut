package studio.prismcut;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import java.util.zip.*;

final class SpeechPacks {
    static final String[] voices={"Lessac · English US","Ryan · English US","Siwis · French","Tom · French","Whisper Small · English & French"};
    static final String[] ids={"en_US-lessac-high","en_US-ryan-high","fr_FR-siwis-medium","fr_FR-tom-medium","whisper-small-int8"};
    static final int WHISPER=4;
    static final String[] sha={
        "1315b0b3746e9ff52f8ccc88d3d9eaa6c289001fc58951ed88c0fb3a0befe635",
        "4343c10fd88301574d2012b3d006fa5fc8fdf18d04ca9564ef399eed180d8788",
        "830f55d861ce7c8a442fd5593890ff5ee50c9d5efd4c4f42d24d537fe46d2d52",
        "68a48123f8b532974b75cd2bebaaaed190916ee00d00e809ea74b45ea3efabc7",
        "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9",
        "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee",
        "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"};
    static final String[] parts={"small-encoder.int8.onnx","small-decoder.int8.onnx","small-tokens.txt"};
    static final int[] mb={114,121,64,64,376};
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
    static void unpack(InputStream source,File d,int id,AtomicBoolean stop,IntConsumer progress)throws Exception{
        try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(source,65536))){
            byte[] buf=new byte[32768];long bytes=0;int last=-1;
            for(ZipEntry entry;(entry=in.getNextEntry())!=null;){
                check(stop);String name=entry.getName();
                if(name.equals(ids[id]+".tokens"))name="tokens.txt";
                else if(!name.startsWith("espeak-ng-data/")||entry.isDirectory())continue;
                File dest=new File(d,name);
                if(!dest.getCanonicalPath().startsWith(d.getCanonicalPath()+"/"))throw new IOException("Invalid entry");
                dest.getParentFile().mkdirs();
                try(OutputStream out=new FileOutputStream(dest)){
                    for(int n;(n=in.read(buf))!=-1;){
                        check(stop);out.write(buf,0,n);bytes+=n;
                        int stage=91+(int)Math.min(7,bytes/2300000);
                        if(stage!=last)progress.accept(last=stage);
                    }
                }
            }
        }
        check(stop);if(!valid(d,id))throw new IOException("Voice data incomplete. Retry installation.");
        progress.accept(99);
    }
    static String modelUrl(int id){
        return "https://huggingface.co/csukuangfj/vits-piper-"+ids[id]+"/resolve/main/"+ids[id]+".onnx";
    }
    static void voice(Editor e,File tmp,int id,AtomicBoolean stop,IntConsumer progress)throws Exception{
        File model=new File(tmp,ids[id]+".onnx");
        get(modelUrl(id),model,sha[id],mb[id]*1000000L,stop,n->progress.accept(Math.min(89,n*89/100)));
        check(stop);progress.accept(90);
        unpack(e.getAssets().open("phonemes.zip"),tmp,id,stop,progress);
    }
    static void ensure(Editor e,int id,Runnable done){
        if(ready(e,id)){done.run();return;}
        new android.app.AlertDialog.Builder(e).setTitle(voices[id])
            .setMessage("Download about "+mb[id]+" MB once for offline use? "+(id==WHISPER?"Whisper needs additional memory and takes longer than Quick captions.":"This voice uses Piper ONNX and its own pronunciation data."))
            .setNegativeButton("Cancel",null).setPositiveButton("Download",(dialog,i)->e.pro.run(voices[id],n->(id==WHISPER||n<90?"Downloading":n==90?"Verified model":n<99?"Setting up pronunciation":n==99?"Finishing":"Ready")+" · "+n+"%",(stop,progress)->{
                File dest=dir(e,id),tmp=new File(dest+".partial");
                clean(tmp);if(!tmp.mkdirs())throw new IOException("Cannot create voice folder");
                try{
                    int needed=id==WHISPER?410:mb[id]+40;
                    if(tmp.getUsableSpace()<needed*1000000L)throw new IOException("Free at least "+needed+" MB");
                    if(id==WHISPER){
                        int[] weights={0,30,99,100};
                        for(int k=0;k<parts.length;k++){
                            check(stop);int from=weights[k],span=weights[k+1]-from;
                            get("https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/"+parts[k],
                                new File(tmp,parts[k]),sha[id+k],280000000L,stop,n->progress.accept(from+n*span/100));
                        }
                    }else{
                        voice(e,tmp,id,stop,progress);
                    }
                    check(stop);clean(dest);
                    if(!tmp.renameTo(dest)||!new File(dest,"ready").createNewFile())throw new IOException("Cannot install model");
                    progress.accept(100);return done;
                }finally{clean(tmp);}
            })).show();
    }
}
