package studio.prismcut;

final class Limits {
    static int[] fit(int width,int height,int maxEdge,long area){
        if(width<1||height<1)throw new IllegalArgumentException("Wait for a visible frame");
        double k=Math.min(1,Math.min(maxEdge/(double)Math.max(width,height),Math.sqrt(area/((double)width*height))));
        return new int[]{Math.max(1,(int)(width*k)),Math.max(1,(int)(height*k))};
    }
    static int[] capture(int width,int height,boolean upscale){
        return fit(width,height,upscale?1280:2160,upscale?921600:2073600);
    }
}
