package studio.prismcut;
import java.io.*;
import java.util.*;

/** .cube with red varying fastest. The cache uses a flattened Media3 RGB cube. */
final class Cube {
    static int quant(float x)throws IOException{
        if(!Float.isFinite(x))throw new IOException("Non-finite LUT entry");
        return Math.max(0,Math.min(255,Math.round(255*x)));
    }
    static int[] parse(Reader reader)throws IOException{
        BufferedReader in=new BufferedReader(reader);int n=0,i=0;
        int[] pixels=null;
        for(String line;(line=in.readLine())!=null;){
            line=line.split("#",2)[0].replace("\ufeff","").trim();
            if(line.isEmpty()||line.startsWith("TITLE"))continue;
            String[] s=line.split("\\s+");
            if(s[0].equals("LUT_3D_SIZE")&&s.length==2&&pixels==null){
                n=Integer.parseInt(s[1]);
                if(n<2||n>33)throw new IOException("Use a 2–33 point 3D LUT");
                pixels=new int[n*n*n];continue;
            }
            if(s.length==4&&(s[0].equals("DOMAIN_MIN")||s[0].equals("DOMAIN_MAX"))){
                for(int k=1;k<4;k++)if(Float.parseFloat(s[k])!=(s[0].endsWith("MIN")?0:1))
                    throw new IOException("Only normalized domains are supported");
                continue;
            }
            if(pixels==null||s.length!=3||i>=pixels.length)throw new IOException("Invalid .cube data");
            int rgb=0xff000000;
            for(int j=0;j<3;j++)rgb|=quant(Float.parseFloat(s[j]))<<(16-8*j);
            pixels[(i%n)*n*n+(i/n%n)*n+i/(n*n)]=rgb;i++;
        }
        if(pixels==null||pixels.length!=i)throw new IOException("Incomplete LUT");
        return pixels;
    }
    static void store(int[] rgb,File f)throws IOException{
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))){
            for(int v:rgb)out.writeInt(v);
        }
    }
    static int[] load(File f,int strength)throws IOException{
        int n=(int)Math.round(Math.cbrt(f.length()/4));
        if(n<2||n>33||f.length()!=4L*n*n*n)throw new IOException("Missing or damaged LUT");
        int[] rgb=new int[n*n*n];
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            for(int i=0;i<rgb.length;i++){
                int color=in.readInt(),v=0xff000000,idx=i;
                for(int k=0;k<24;k+=8){
                    float base=(idx%n)*255f/(n-1);idx/=n;
                    v|=Math.round(base+(((color>>>k)&255)-base)*strength*.01f)<<k;
                }
                rgb[i]=v;
            }
        }
        return rgb;
    }
}
