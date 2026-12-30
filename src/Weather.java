package tw.hrv.v9;

import android.location.Location;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.util.Locale;
import org.json.JSONObject;

final class Weather {
    private long nextAttempt,expires;
    private String reading;
    private String status="等待定位";
    private boolean loading;
    private int generation;

    void reset(){
        generation++;
        loading=false;
        reading=null;
        nextAttempt=0;
        status="等待定位";
    }
    String current(Main app,Location fix){
        long now=SystemClock.elapsedRealtime();
        if(fix!=null && !loading && now>=nextAttempt){
            loading=true;
            status="更新中";
            int request=generation;
            String url=String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&current=temperature_2m,weather_code",
                fix.getLatitude(),fix.getLongitude());
            new Thread(()->{
                String value=fetch(url);
                app.ui.post(()->{
                    if(request!=generation)return;
                    loading=false;
                    long time=SystemClock.elapsedRealtime();
                    nextAttempt=time+(value==null?120000:900000);
                    if(value==null)status="連線失敗";
                    else{
                        reading=value;
                        expires=time+1800000;
                    }
                });
            },"V9-Weather").start();
        }
        if(reading!=null && now<expires)return reading;
        return fix==null && !loading?"等待定位":status;
    }
    private static String fetch(String url){
        HttpURLConnection connection=null;
        try{
            connection=(HttpURLConnection)new URL(url).openConnection();
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(6000);
            try(BufferedReader in=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))){
                StringBuilder body=new StringBuilder();
                String line;
                while((line=in.readLine())!=null)body.append(line);
                JSONObject current=new JSONObject(body.toString()).getJSONObject("current");
                return condition(current.getInt("weather_code"))+" "+Math.round(current.getDouble("temperature_2m"))+"°C";
            }
        }catch(IOException | org.json.JSONException error){return null;}
        finally{if(connection!=null)connection.disconnect();}
    }
    private static String condition(int code){
        if(code==0)return "晴";
        if(code<=2)return "多雲";
        if(code==3)return "陰";
        if(code==45 || code==48)return "霧";
        if(code>=95)return "雷雨";
        if(code==85 || code==86 || (code>=71 && code<=77))return "雪";
        if(code>=80)return "陣雨";
        if(code>=51 && code<=57)return "細雨";
        return "雨";
    }
}
