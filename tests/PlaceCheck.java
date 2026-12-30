package tw.hrv.v9;

import java.util.Locale;

public final class PlaceCheck {
    public static void main(String[] args){
        Locale.setDefault(Locale.GERMANY);
        Place tower=new Place("台北101","台北市信義區信義路五段7號",25.0338352,121.5644995);
        assert Math.abs(tower.worldX()-0.83767916528)<0.000001;
        assert tower.worldY()>0.42 && tower.worldY()<0.44;
        assert tower.directions().contains("25.0338352%2C121.5644995");
        assert tower.directions().endsWith("travelmode=driving");
        assert Place.searchUrl(" 台北101 & A+B ").endsWith("query=%E5%8F%B0%E5%8C%97101%20%26%20A%2BB");
        assert new Place("","",0,0).worldY()==0.5;
        System.out.println("Place checks passed");
    }
}
