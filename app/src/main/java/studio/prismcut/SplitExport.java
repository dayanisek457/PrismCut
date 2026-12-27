package studio.prismcut;

import android.media.*;
import java.io.*;
import java.nio.ByteBuffer;

/** A muxer timeout can be inter-track backpressure. Encode each stream independently
 * and interleave compressed access units without another quality loss. */
final class SplitExport {
    File audio,video;
    void clear(){
        if(audio!=null)audio.delete();
        if(video!=null)video.delete();
    }
    static int select(MediaExtractor in,String prefix)throws IOException{
        for(int i=0;i<in.getTrackCount();i++){
            if(in.getTrackFormat(i).getString(MediaFormat.KEY_MIME).startsWith(prefix)){
                in.selectTrack(i);
                if(in.getSampleTrackIndex()>=0)return i;
                break;
            }
        }
        throw new IOException("Missing "+prefix+" samples");
    }
    static int next(long videoTime,long audioTime){
        if(videoTime<0)return audioTime<0?-1:1;
        return audioTime<0||videoTime<=audioTime?0:1;
    }
    void join(File output)throws IOException{
        MediaExtractor v=new MediaExtractor(),a=new MediaExtractor();
        MediaMuxer mux=null;
        try{
            v.setDataSource(video.getPath());a.setDataSource(audio.getPath());
            MediaFormat vf=v.getTrackFormat(select(v,"video/")),af=a.getTrackFormat(select(a,"audio/"));
            mux=new MediaMuxer(output.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            if(vf.containsKey(MediaFormat.KEY_ROTATION))mux.setOrientationHint(vf.getInteger(MediaFormat.KEY_ROTATION));
            int[] tracks={mux.addTrack(vf),mux.addTrack(af)};
            mux.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            ByteBuffer data=ByteBuffer.allocateDirect(1024*1024);
            for(;;){
                int which=next(v.getSampleTime(),a.getSampleTime());
                if(which<0)break;
                MediaExtractor in=which==0?v:a;
                long size=in.getSampleSize();
                if(size<=0||size>32*1024*1024)throw new IOException("Unexpected compressed sample size");
                if(size>data.capacity())data=ByteBuffer.allocateDirect((int)size);
                data.clear();
                int n=in.readSampleData(data,0);
                if(n!=size)throw new IOException("Incomplete sample");
                info.set(0,n,in.getSampleTime(),(in.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                mux.writeSampleData(tracks[which],data,info);
                in.advance();
            }
            mux.stop();
        }finally{
            v.release();a.release();
            if(mux!=null)mux.release();
        }
    }
}
