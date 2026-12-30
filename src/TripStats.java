package tw.hrv.v9;

import java.util.Locale;

final class TripStats {
    private static final String[] DIRECTIONS={"北","東北","東","東南","南","西南","西","西北"};
    long movingMs;
    float metres,previousMetres;

    void add(float previous,float speed,long interval){
        if(interval<=0 || interval>5000)return;
        if(previous>0 || speed>0){
            movingMs+=interval;
            metres+=(speed+previous)*.5f*interval/1000f;
        }
    }
    String duration(){
        long seconds=movingMs/1000;
        return String.format(Locale.US,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    String average(){
        return movingMs==0?"—":String.format(Locale.US,"%.1f km/h",(metres-previousMetres)*3600/movingMs);
    }
    static String heading(float bearing){
        int angle=Math.round(bearing)%360;
        return DIRECTIONS[((angle+22)/45)%8]+" "+angle+"°";
    }
}
