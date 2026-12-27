package studio.prismcut;
import studio.prismcut.Project.Clip;

final class QuickStyles {
    static final String[] names={"Clean detail","Soft portrait","Analog print","Night glow","VHS tape","Dream haze","Neon outlines","Faded film"};
    // Creative look, strength, blur, sharpen, glow, grain, fringe, skin smoothing, noise reduction.
    private static final int[][] recipes={
        {0,100,0,24,0,0,0,0,14},{0,100,0,5,14,0,0,35,12},
        {5,28,0,10,7,30,4,0,0},{1,38,0,14,39,4,5,0,12},
        {4,45,1,7,5,32,28,0,0},{1,16,2,0,31,5,0,12,0},
        {8,55,0,12,21,0,9,0,0},{9,23,0,8,10,24,0,0,0}
    };
    static void apply(Clip c,int i){
        int[] v=recipes[i];c.style=v[0];c.intensity=v[1];c.blur=v[2];c.sharpen=v[3];c.glow=v[4];
        c.grain=v[5];c.fringe=v[6];c.skin=v[7];c.noise=v[8];c.pixel=0;
    }
}
