package tw.hrv.v9;

import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

final class PlaceLookup {
    private static final String ENDPOINT="https://photon.komoot.io/api/";
    private volatile HttpURLConnection current;
    private volatile boolean cancelled;

    void cancel(){
        cancelled=true;
        HttpURLConnection request=current;
        if(request!=null)request.disconnect();
    }
    List<Place> find(String query)throws IOException,JSONException{
        // Search only after submission, without sending a GPS fix or a device ID.
        URL url=new URL(ENDPOINT+"?q="+Place.encode(query)+"&limit=10&bbox=118,21,123,27");
        HttpURLConnection conn=(HttpURLConnection)url.openConnection();
        current=conn;
        try{
            if(cancelled)throw new InterruptedIOException();
            conn.setRequestProperty("User-Agent","HRV-V9/9.0.5 (Android; tw.hrv.v9)");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            conn.setUseCaches(false);
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){
                StringBuilder body=new StringBuilder();
                for(String line;(line=reader.readLine())!=null;)body.append(line);
                return parse(new JSONObject(body.toString()).getJSONArray("features"));
            }
        }finally{conn.disconnect();current=null;}
    }
    static List<Place> parse(JSONArray features){
        List<Place> results=new ArrayList<>();
        for(int i=0;i<features.length() && results.size()<5;i++){
            JSONObject item=features.optJSONObject(i);
            if(item==null)continue;
            JSONObject p=item.optJSONObject("properties"), g=item.optJSONObject("geometry");
            if(p==null || g==null || !"Point".equals(g.optString("type")))continue;
            JSONArray coords=g.optJSONArray("coordinates");
            if(coords==null)continue;
            double lon=coords.optDouble(0),lat=coords.optDouble(1);
            if(!(lon>=-180 && lon<=180 && lat>=-85 && lat<=85))continue;
            String name=p.optString("name","").trim();
            StringBuilder addr=new StringBuilder();
            for(String field:new String[]{"city","district","locality","street","housenumber"}){
                String value=p.optString(field,"").trim();
                if(!value.isEmpty() && !value.equals(name) && addr.indexOf(value)<0)addr.append(value);
            }
            if(p.has("housenumber") && !p.optString("housenumber").endsWith("號"))addr.append("號");
            if(name.isEmpty()){name=addr.toString();addr.setLength(0);}
            if(name.isEmpty())continue;
            boolean duplicate=false;
            for(Place old:results)if(old.name.equals(name) &&
                    Math.abs(lat-old.lat)<0.001 && Math.abs(lon-old.lon)<0.001)duplicate=true;
            if(!duplicate)results.add(new Place(name,addr.toString(),lat,lon));
        }
        return results;
    }
}
