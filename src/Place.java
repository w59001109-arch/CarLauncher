package tw.hrv.v9;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

final class Place {
    final String name,address;
    final double lat,lon;
    Place(String name,String address,double lat,double lon){
        this.name=name;
        this.address=address;
        this.lat=lat;
        this.lon=lon;
    }
    static String encode(String text){
        try{return URLEncoder.encode(text.trim(),"UTF-8").replace("+","%20");}
        catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}
    }
    static String searchUrl(String query){
        return "https://www.google.com/maps/search/?api=1&query="+encode(query);
    }
    String directions(){
        return "https://www.google.com/maps/dir/?api=1&destination="+
            encode(String.format(Locale.US,"%.7f,%.7f",lat,lon))+"&travelmode=driving";
    }
    double worldX(){return (lon+180)/360;}
    double worldY(){
        double r=Math.toRadians(Math.max(-85,Math.min(85,lat)));
        return (1-Math.log(Math.tan(Math.PI/4+r/2))/Math.PI)/2;
    }
}
