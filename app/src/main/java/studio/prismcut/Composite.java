package studio.prismcut;
import androidx.media3.common.*;
import androidx.media3.common.util.Size;
import androidx.media3.effect.*;
import androidx.media3.transformer.*;
import java.util.*;

/** Media3 draws the first video sequence on top. Invisible gaps preserve the lower track. */
final class Composite implements VideoCompositorSettings {
    private final Size canvas;
    private final List<List<Layer>> channels=new ArrayList<>();
    private final OverlaySettings normal=new StaticOverlaySettings.Builder().build();
    private final OverlaySettings clear=new StaticOverlaySettings.Builder().setAlphaScale(0).build();
    Composite(Project p,int w,int h){
        canvas=new Size(w,h);
        try{
            TreeMap<Integer,List<Layer>> grouped=new TreeMap<>(Collections.reverseOrder());
            for(Layer l:Project.load(p.save()).layers)if(l.at<p.total())
                grouped.computeIfAbsent(l.track,k->new ArrayList<>()).add(l);
            channels.addAll(grouped.values());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    void append(List<EditedMediaItemSequence> tracks,long duration){
        for(List<Layer> layers:channels)tracks.add(sequence(layers,duration));
    }
    EditedMediaItemSequence sequence(List<Layer> layers,long duration){
        EditedMediaItemSequence.Builder track=new EditedMediaItemSequence.Builder(Collections.singleton(C.TRACK_TYPE_VIDEO));
        long position=0;
        for(Layer l:layers){
            if(l.at>=duration)break;
            if(l.at>position)track.addGap((l.at-position)*1000);
            long length=Math.min(duration,l.end())-l.at;
            Project.Clip c=l.clip;
            List<Effect> effects=new ArrayList<>();
            if(l.bridge){
                for(int n=0;n<c.nodes.size();n++)if((c.disabled&(1<<n))==0&&!Arrays.equals(c.nodes.get(n),new int[Project.COUNT]))effects.add(Grade.effect(c.nodes.get(n)));
                if(c.turn!=0)effects.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-c.turn).build());
            }
            if(l.keyMode!=0)effects.add(new Cutout(l));
            if(c.blur>0)effects.add(new GaussianBlur(c.blur*.5f));
            if(c.style+c.skin+c.grain+c.sharpen+c.glow+c.fringe+c.pixel>0)effects.add(new Filters(c));
            if(c.lens.active())effects.add(c.lens.snapshot(true));
            if(l.custom||l.mode!=0)effects.add(new Fork(l));
            if(!l.custom)for(int[] pass:(l.mode==0?l.passes:l.post))if(pass[1]==0){
                if(pass[0]==5)effects.add(new GaussianBlur(pass[2]*.2f));
                else effects.add(new NodePass(pass));
            }
            if(!l.roto.disabled&&!l.roto.keys.isEmpty())effects.add(new Matte(l));
            if(!l.secondary.disabled&&!l.secondary.keys.isEmpty())effects.add(new Matte(l,l.secondary));
            effects.add(Presentation.createForWidthAndHeight(canvas.getWidth(),canvas.getHeight(),c.fill?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
            if(l.bridge){
                android.graphics.Matrix m=new android.graphics.Matrix();
                m.setScale(c.zoom*.01f*(c.flipX?-1:1),c.zoom*.01f*(c.flipY?-1:1));m.postTranslate(c.panX*.01f,-c.panY*.01f);
                effects.add((MatrixTransformation)us->m);
            }
            EditedMediaItem.Builder media=new EditedMediaItem.Builder(Render.source(c,c.in,c.in+length))
                .setDurationUs((c.still()?length:c.length)*1000).setRemoveAudio(true)
                .setEffects(new Effects(Collections.emptyList(),effects));
            if(c.still())media.setFrameRate(30);
            track.addItem(media.build());position=l.at+length;
        }
        if(duration>position)track.addGap((duration-position)*1000);
        return track.build();
    }
    public Size getOutputSize(List<Size> sizes){return canvas;}
    public OverlaySettings getOverlaySettings(int inputId,long timeUs){
        if(inputId>=channels.size())return normal;
        long ms=timeUs/1000;
        for(Layer l:channels.get(inputId))if(ms>=l.at&&ms<l.end()){
            float[] f=l.frame(ms);
            return new StaticOverlaySettings.Builder().setRotationDegrees(l.rotation).setScale(f[2],f[2]).setAlphaScale(f[3]).setBackgroundFrameAnchor(f[0],f[1]).build();
        }
        return clear;
    }
}
