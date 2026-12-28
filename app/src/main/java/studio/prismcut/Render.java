package studio.prismcut;

import android.graphics.*;
import android.net.Uri;
import androidx.media3.common.*;
import androidx.media3.common.audio.*;
import androidx.media3.effect.*;
import androidx.media3.transformer.*;
import java.util.*;
import studio.prismcut.Project.Clip;

/** Builds a fresh graph for each player or encoder. Never share stateful audio processors. */
final class Render {
    static MediaItem source(Clip clip,long from,long to){
        MediaItem.Builder b=new MediaItem.Builder().setUri(Uri.parse(clip.uri)).setMimeType(clip.mime);
        if(clip.still())b.setImageDurationMs(to-from);
        else if(from!=0||to!=clip.length)b.setClippingConfiguration(
            new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(from).setEndPositionMs(to).build());
        return b.build();
    }
    static List<AudioProcessor> audio(android.content.Context ctx,Clip clip,int volume,long duration,int fade){
        return audio(ctx,clip,volume,duration,fade,0);
    }
    static List<AudioProcessor> audio(android.content.Context ctx,Clip clip,int volume,long duration,int fade,long offsetMs){
        List<AudioProcessor> chain=new ArrayList<>();
        if(clip.stem!=0)chain.add(new SpeechNet(ctx,clip.stem));
        if(clip.voice>0)chain.add(new VoiceProcessor(clip.voice));
        if(!Arrays.equals(clip.strip,new int[5]))chain.add(new StripProcessor(clip.strip));
        if(clip.pan!=0||clip.mapping!=0)chain.add(new MatrixAudio(clip));
        if(volume==100 && fade==0)return chain;
        float gain=volume/100f;
        DefaultGainProvider.Builder b=new DefaultGainProvider.Builder(gain);
        long f=Math.min(fade*1000L,duration*500L);
        if(f>1){
            b.addFadeAt(offsetMs*1000L,f,(i,n)->gain*i/n);
            b.addFadeAt((offsetMs+duration)*1000L-f,f,(i,n)->gain*(1f-(float)i/n));
        }
        chain.add(new GainProcessor(b.build()));return chain;
    }
    static OverlayEffect caption(Clip c,int w,int h){
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        pen.setTextSize(h*c.textSize/100f);
        float max=w*.9f;
        if(pen.measureText(c.title)>max)pen.setTextSize(pen.getTextSize()*max/pen.measureText(c.title));
        int bw=Math.max(2,(int)Math.ceil(pen.measureText(c.title)+pen.getTextSize()*.7f));
        int bh=Math.max(2,(int)Math.ceil(pen.getTextSize()*1.55f));
        Bitmap bitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        pen.setColor(0x94000000);canvas.drawRoundRect(0,0,bw,bh,6,6,pen);
        pen.setColor(Color.WHITE);pen.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(c.title,bw*.5f,(bh-pen.ascent()-pen.descent())*.5f,pen);
        float anchor=Math.max(-1f+bh/(float)h,Math.min(1f-bh/(float)h,1-c.textY*.02f));
        StaticOverlaySettings settings=new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0,anchor).build();
        return new OverlayEffect(Collections.singletonList(BitmapOverlay.createStaticBitmapOverlay(bitmap,settings)));
    }
    static Composition graph(android.content.Context ctx,Project p, boolean bypass, boolean preview){
        return graph(ctx,p,bypass,preview,-1);
    }
    static final int PICTURE_ONLY=-2;
    static Composition graph(android.content.Context ctx,Project p,boolean bypass,boolean preview,int bus){
        boolean pictureOnly=bus==PICTURE_ONLY;
        boolean audioOnly=bus>=0;
        boolean live=p.studio.liveMix&&(bus<0||bus==4)&&Submix.supported(p);
        EditedMediaItemSequence.Builder sound=new EditedMediaItemSequence.Builder(Collections.singleton(C.TRACK_TYPE_AUDIO));
        boolean high=p.hdr&&(!preview||p.monitor);
        int w=p.width(),h=p.height();
        if(preview && p.resolution>720){w=w*720/p.resolution;h=h*720/p.resolution;}
        ArrayList<EditedMediaItem> list=new ArrayList<>();
        long[] starts=new long[p.cuts.size()+1],fades=new long[p.cuts.size()];
        Clip[] shots=new Clip[p.cuts.size()];
        int index=0;
        for(Clip c:p.cuts){
            if(audioOnly&&(c.still()||bus<4&&c.bus!=bus)){
                sound.addGap(c.duration()*1000L);continue;
            }
            ArrayList<Effect> fx=new ArrayList<>();
            if(!audioOnly){
            if(preview)fx.add(new MatrixTransformation(){
                final Matrix identity=new Matrix();
                public Matrix getMatrix(long time){return identity;}
                public androidx.media3.common.util.Size configure(int width,int height){
                    int[] s=Limits.fit(width,height,1440,1200000);
                    return new androidx.media3.common.util.Size(s[0],s[1]);
                }
            });
            if(c.flow&&!c.still())fx.add(new Interpolate());
            if(c.noise>0||c.motionMode!=0)fx.add(new Clean(c));
            if(c.repair)fx.add(c.gan&&!preview?new Inpaint(c):new Finish(c));
            if(c.ai&&!preview)fx.add(new Finish());
            if(!preview&&(c.ai||c.repair&&c.gan)&&c.stability>0)fx.add(new Temporal(c.stability));
            if(high&&p.master)fx.add(new Finish(p));
            if(high&&preview)fx.add(new Finish(p,p.patches));
            if(!bypass)for(int n=0;n<c.nodes.size();n++){
                int[] settings=c.nodes.get(n);
                if((c.disabled&(1<<n))==0&&!Arrays.equals(settings,new int[Project.COUNT]))fx.add(Grade.effect(settings));
            }
            if(!bypass&&!c.lut.isEmpty()&&c.amount>0)try{
                int[] rgb=Cube.load(new java.io.File(c.lut),c.amount);
                int n=(int)Math.round(Math.cbrt(rgb.length));
                fx.add(SingleColorLut.createFromBitmap(Bitmap.createBitmap(rgb,n,n*n,Bitmap.Config.ARGB_8888)));
            }catch(java.io.IOException e){throw new IllegalStateException("Remove or reimport missing LUT",e);}
            if(c.subject!=0)fx.add(new Cutout(c));
            if(c.lens.active())fx.add(c.lens.snapshot(false));
            if(c.turn!=0)fx.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-c.turn).build());
            fx.add(Presentation.createForWidthAndHeight(w,h,c.fill?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
            if(c.flipX||c.flipY||!c.animated()&&(c.zoom!=100||c.panX!=0||c.panY!=0)){
                Matrix matrix=new Matrix();float scale=c.animated()?1:c.zoom*.01f;
                matrix.setScale(c.flipX?-scale:scale,c.flipY?-scale:scale);
                if(!c.animated())matrix.postTranslate(c.panX*.01f,-c.panY*.01f);
                fx.add((MatrixTransformation)time->matrix);
            }
            if(c.blur>0)fx.add(new GaussianBlur(c.blur*.5f));
            if(c.style+c.skin+c.grain+c.sharpen+c.glow+c.fringe+c.pixel>0)fx.add(new Filters(c));
            if(!c.title.isEmpty())fx.add(caption(c,w,h));
            }
            EditedMediaItem.Builder item=new EditedMediaItem.Builder(source(preview&&ctx instanceof Editor ed?ed.deliver.preview(c):c,c.in,c.out).buildUpon().setMediaId("cut-"+index).build()).setRemoveVideo(audioOnly)
                .setDurationUs((c.still()?c.out-c.in:c.length)*1000L)
                .setEffects(new Effects(c.still()?Collections.emptyList():Submix.route(audio(ctx,c,p.studio.gain(c,c.gain),c.out-c.in,c.soundFade),c.bus,live),fx));
            if(c.still()||p.fps>0)item.setFrameRate(p.fps==0?30:p.fps);
            if(c.speed!=100||c.endRate!=0){
                Ramp ramp=new Ramp(c);long first=c.in,last=c.out;
                item.setSpeed(new SpeedParameters(new SpeedProvider(){
                    public float getSpeed(long t){return ramp.rate(first+t/1000)*.01f;}
                    public long getNextSpeedChangeTimeUs(long t){
                        long next=ramp.next(first+t/1000);
                        return next>=last?C.TIME_UNSET:(next-first)*1000;
                    }
                },true));
            }
            if(pictureOnly)item.setRemoveAudio(true);
            if(audioOnly){sound.addItem(item.build());continue;}
            list.add(item.build());
            shots[index]=c.copy();
            fades[index]=Math.min(c.fade*1000L,c.duration()*500L);
            starts[index+1]=starts[index]+c.duration()*1000L; index++;
        }
        List<EditedMediaItemSequence> tracks=new ArrayList<>();
        Composite overlay=!audioOnly&&p.layered()?new Composite(p,w,h):null;
        if(overlay!=null)overlay.append(tracks,p.total());
        boolean stills=p.cuts.stream().allMatch(Clip::still);
        boolean alignedMaster=audioOnly&&bus==4&&stills&&
            (p.music!=null&&p.music.aligned!=null||p.audio.stream().anyMatch(b->b.clip.aligned!=null));
        if(!alignedMaster)tracks.add(audioOnly?sound.build():stills||pictureOnly?EditedMediaItemSequence.withVideoFrom(list):EditedMediaItemSequence.withAudioAndVideoFrom(list));
        if(!pictureOnly&&p.music!=null && p.musicStart<p.total()&&(!audioOnly||bus==4||p.music.bus==bus)){
            Clip song=p.music;
            Clip input=song.aligned==null?song:song.aligned;
            long offset=song.aligned==null?0:p.musicStart;
            long len=Math.min(p.total()-p.musicStart,song.out-song.in);
            List<AudioProcessor> music=audio(ctx,song,p.studio.gain(song,p.musicGain),len,p.musicFade,offset);
            if(p.duck>0){
                Duck duck=new Duck(p);
                if(!duck.windows.isEmpty()){
                    DefaultGainProvider.Builder control=new DefaultGainProvider.Builder(1f);
                    control.addFadeAt(offset*1000L,len*1000L,(i,n)->duck.gain((long)(len*(i/(double)Math.max(1,n)))));
                    music.add(new GainProcessor(control.build()));
                }
            }
            EditedMediaItem bg=new EditedMediaItem.Builder(source(input,input.in,song.aligned==null?song.in+len:input.out))
                .setDurationUs(input.length*1000L).setRemoveVideo(true)
                .setEffects(new Effects(Submix.route(music,song.bus,live),Collections.emptyList())).build();
            EditedMediaItemSequence.Builder track=new EditedMediaItemSequence.Builder(Collections.singleton(C.TRACK_TYPE_AUDIO));
            if(song.aligned==null&&p.musicStart>0)track.addGap(p.musicStart*1000L);
            tracks.add(track.addItem(bg).build());
        }
        for(Bed bed:p.audio)if(!pictureOnly&&bed.at<p.total()&&(!audioOnly||bus==4||bed.clip.bus==bus)){
            Clip song=bed.clip;
            Clip input=song.aligned==null?song:song.aligned;
            long offset=song.aligned==null?0:bed.at;
            long len=Math.min(p.total()-bed.at,song.out-song.in);
            EditedMediaItem extra=new EditedMediaItem.Builder(source(input,input.in,song.aligned==null?song.in+len:input.out))
                .setDurationUs(input.length*1000L).setRemoveVideo(true)
                .setEffects(new Effects(Submix.route(audio(ctx,song,p.studio.gain(song,song.gain),len,song.soundFade,offset),song.bus,live),Collections.emptyList())).build();
            EditedMediaItemSequence.Builder lane=new EditedMediaItemSequence.Builder(Collections.singleton(C.TRACK_TYPE_AUDIO));
            if(song.aligned==null&&bed.at>0)lane.addGap(bed.at*1000L);
            tracks.add(lane.addItem(extra).build());
        }
        Composition.Builder composition=new Composition.Builder(tracks)
            .setHdrMode(high?Composition.HDR_MODE_KEEP_HDR:Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL);
        int[] eq=p.studio.fx[audioOnly?bus:4];
        List<AudioProcessor> post=new ArrayList<>();
        if(!pictureOnly&&live)post.add(new Submix(p.studio));
        if(!pictureOnly&&!Arrays.equals(eq,new int[5]))post.add(new StripProcessor(eq));
        if(audioOnly)return composition.setEffects(new Effects(post,Collections.emptyList())).build();
        List<Effect> finish=new ArrayList<>();
        if(overlay!=null)composition.setVideoCompositorSettings(overlay);
        // Project-time movement also works after seeking or changing clip speed.
        if(Arrays.stream(shots).anyMatch(c->c.animated()||c.transition>=2&&c.fade>0)){
            finish.add((MatrixTransformation)us->{
                int k=Arrays.binarySearch(starts,us);
                int i=Math.max(0,Math.min(shots.length-1,k<0?-k-2:k));
                Clip shot=shots[i];
                float[] frame=shot.pose(us-starts[i]);
                float squeeze=1;float z=frame[0]*.01f,x=frame[1]*.01f,y=-frame[2]*.01f;
                if(shot.transition>=2&&fades[i]>0){
                    float enter=1-Math.max(0,Math.min(1,(us-starts[i])/(float)fades[i]));
                    float exit=1-Math.max(0,Math.min(1,(starts[i+1]-us)/(float)fades[i]));
                    float delta=enter*enter-exit*exit;
                    if(shot.transition==2)x+=2*delta;
                    else if(shot.transition==3)y-=2*delta;
                    else switch(shot.transition){
                        case 5 -> x-=2*delta;
                        case 6 -> y+=2*delta;
                        case 7 -> {frame[3]+=110*delta;z*=1+.7f*Math.abs(delta);}
                        case 8 -> z*=1-.8f*Math.abs(delta);
                        case 9 -> { /* Horizontal scale applied after pose. */ }
                        case 10 -> {frame[3]-=18*delta;x+=delta;}
                        case 11 -> {x+=2*delta;y-=2*delta;}
                        case 13 -> {x+=2*delta;y+=2*delta;}
                        case 14 -> {x-=2*delta;y-=2*delta;}
                        case 15 -> {frame[3]-=160*delta;z*=1-.88f*Math.abs(delta);}
                        case 16 -> x+=2*delta+.18f*(float)Math.sin(12*delta);
                        case 17 -> {frame[3]+=34*delta;z*=1+1.6f*Math.abs(delta);}
                        case 18 -> {squeeze=1-.95f*Math.abs(delta);x+=delta;}
                        case 12 -> z*=1+.35f*(float)Math.sin(5*Math.abs(delta));
                        default -> z*=1+.6f*Math.abs(delta);
                    }
                    if(shot.transition==9)squeeze=1-.98f*Math.abs(delta);
                }
                Matrix m=new Matrix();m.setScale(z*squeeze,z);if(frame[3]!=0){float aspect=p.width()/(float)p.height();m.postScale(aspect,1);m.postRotate(-frame[3]);m.postScale(1/aspect,1);}m.postTranslate(x,y);return m;
            });
        }
        if(Arrays.stream(fades).anyMatch(f->f>0)||Arrays.stream(shots).anyMatch(c->!c.keys.points.isEmpty())){
            RgbMatrix dip=(us,hdr)->{
                int k=Arrays.binarySearch(starts,us);
                int i=Math.max(0,Math.min(fades.length-1,k<0?-k-2:k));
                float a=fades[i]==0?1:Math.min(1f,Math.max(0f,(float)Math.min(us-starts[i],starts[i+1]-us)/fades[i]));
                if(shots[i].transition==2||shots[i].transition==3||shots[i].transition==5||shots[i].transition==6||shots[i].transition==11||shots[i].transition==13||shots[i].transition==14||shots[i].transition==16)a=1;
                float white=shots[i].transition==1?1-a:0;
                if(!shots[i].keys.points.isEmpty()){
                    float[] key=shots[i].pose(us-starts[i]);
                    a*=key[4]*.01f*(float)Math.pow(2,key[5]/100f);
                }
                return new float[]{a,0,0,0,0,a,0,0,0,0,a,0,white,white,white,1};
            };
            finish.add(dip);
        }
        List<Cue> lines=Cue.display(p);
        if(!(preview&&ctx instanceof Editor&&((Editor)ctx).page==7)&&(p.hasTitles()||p.burn&&!lines.isEmpty()))finish.add(new OverlayEffect(Collections.singletonList(new Captions(p,p.burn?lines:Collections.emptyList()))));
        if(!finish.isEmpty()||!post.isEmpty())composition.setEffects(new Effects(post,finish));
        return composition.build();
    }
}
