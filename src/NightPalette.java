package tw.hrv.v9;

/** Recolour the standard raster tiles after decoding. Keep labels bright against the night palette. */
final class NightPalette {
    private NightPalette(){}
    static int map(int argb){
        int r=argb>>16&255,g=argb>>8&255,b=argb&255;
        int l=(r*3+g*6+b)/10;
        int chroma=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
        if(l<112){
            // Text, outlines and map symbols.
            int v=237-l;
            return rgb(v-9,v-3,Math.min(255,v+12));
        }
        if(chroma<=4 && l>=248){
            // White local roads and the light halo surrounding text.
            int v=65+(l-248)*5;
            return rgb(v-7,v+10,v+31);
        }
        if(r>235 && b<196 && r-b>49){
            int v=98+(r-b)/4;
            return rgb(v-15,v,v+20);
        }
        if(b>r+22 && b>g+5)return rgb(15,50,71);
        if(g>r+7 && g>b+7)return rgb(22,46,46);
        if(chroma>75)return rgb(92,138,180);
        int v=l<180?47:(l<204?24:l<229?12:18);
        return rgb(v+7,v+15,v+28);
    }
    private static int rgb(int r,int g,int b){return 0xff000000|r<<16|g<<8|b;}
}
