package studio.prismcut;
import studio.prismcut.Project.Clip;

final class QuickStyles {
    static final String[] names={"Clean detail","Soft portrait","Analog print","Night glow","VHS tape","Dream haze","Neon outlines","Faded film","Instant camera","After hours","Airy whites","Street chrome","Soft grain","Color drift","Retro monitor","Edge sketch","Velvet","Heat map","Night swim","Porcelain"};
    // Creative look, strength, blur, sharpen, glow, grain, fringe, skin smoothing, noise reduction.
    private static final int[][] recipes={
        {0,100,0,24,0,0,0,0,14},{0,100,0,5,14,0,0,35,12},
        {5,28,0,10,7,30,4,0,0},{1,38,0,14,39,4,5,0,12},
        {4,45,1,7,5,32,28,0,0},{1,16,2,0,31,5,0,12,0},
        {8,55,0,12,21,0,9,0,0},{9,23,0,8,10,24,0,0,0},
        {5,18,0,12,12,16,5,0,0},{1,75,0,18,22,10,10,0,18},
        {0,100,0,12,28,0,0,8,4},{9,59,0,38,5,16,0,0,0},
        {0,100,1,6,9,38,0,12,0},{0,100,0,12,8,5,40,0,0},
        {4,80,0,8,7,22,12,0,0},{8,85,0,25,0,8,0,0,0},
        {5,12,1,8,22,5,0,22,5},{10,80,0,22,12,0,10,0,0},
        {7,42,0,5,22,4,0,0,0},{0,100,0,14,9,0,0,48,20}
    };
    static void apply(Clip c,int i){
        int[] v=recipes[i];c.style=v[0];c.intensity=v[1];c.blur=v[2];c.sharpen=v[3];c.glow=v[4];
        c.grain=v[5];c.fringe=v[6];c.skin=v[7];c.noise=v[8];c.pixel=0;
    }
}
