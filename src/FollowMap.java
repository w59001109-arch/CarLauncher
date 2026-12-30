package tw.hrv.v9;

import android.content.*;
import android.graphics.*;
import android.location.Location;
import android.net.http.HttpResponseCache;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.View;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class FollowMap extends View {
    private final Main app;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path arrow=new Path();
    private final RectF tile=new RectF();
    private final LruCache<String,Bitmap> cache=new LruCache<>(72);
    private final Set<String> pending=new HashSet<>();
    private final Map<String,Long> retry=new HashMap<>();
    private final ExecutorService pool=Executors.newFixedThreadPool(2);
    private final android.os.Handler bridge=new android.os.Handler(android.os.Looper.getMainLooper());
    private double x,y;
    private Place destination;
    private float bearing;
    private long fixTime;
    private int zoom=16, fixes,loaded;
    private boolean active;
    private final int side;

    FollowMap(Main context){
        super(context);
        app=context;
        side=context.dp(200);
        try{
            if(HttpResponseCache.getInstalled()==null)
                HttpResponseCache.install(new File(context.getCacheDir(),"tiles"),64L*1024*1024);
        } catch(IOException ignored) {}
        arrow.moveTo(0,-24);
        arrow.lineTo(17,18);
        arrow.lineTo(0,11);
        arrow.lineTo(-17,18);
        arrow.close();
    }
    void position(Location loc){
        if(loc.getElapsedRealtimeNanos()/1000000<=fixTime) return;
        fixTime=loc.getElapsedRealtimeNanos()/1000000;
        double lat=Math.toRadians(Math.max(-85,Math.min(85,loc.getLatitude())));
        x=(loc.getLongitude()+180)/360;
        y=(1-Math.log(Math.tan(Math.PI/4+lat/2))/Math.PI)/2;
        if(loc.hasBearing() && loc.getSpeed()>1) bearing=loc.getBearing();
        fixes++;
        invalidate();
    }
    void check(){
        if(!active) return;
        long age=SystemClock.elapsedRealtime()-fixTime;
        if(age>5000 || !retry.isEmpty())invalidate();
    }
    void resumeMap(){active=true;check();invalidate();}
    void pauseMap(){active=false;}
    void close(){active=false;pool.shutdownNow();}
    String stats(){return "GPS updates="+fixes+" tiles="+loaded+" pending="+pending.size()+" retry="+retry.size()+" zoom="+zoom;}
    void preview(Place place){
        destination=place;
        invalidate();
    }
    void changeZoom(int step){
        zoom=Math.min(18,Math.max(13,zoom+step));
        invalidate();
    }
    // Only request tiles intersecting the visible viewport. Keep fixes on the device.
    private Bitmap nightTile(InputStream in){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inMutable=true;
        options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap image=BitmapFactory.decodeStream(in,null,options);
        if(image==null)return null;
        int width=image.getWidth(),height=image.getHeight();
        int[] pixels=new int[width*height];
        image.getPixels(pixels,0,width,0,0,width,height);
        for(int i=0;i<pixels.length;i++)pixels[i]=NightPalette.map(pixels[i]);
        image.setPixels(pixels,0,width,0,0,width,height);
        return image;
    }
    private void fetch(String path){
        if(!active || pending.contains(path) || SystemClock.elapsedRealtime()<retry.getOrDefault(path,0L))return;
        pending.add(path);
        pool.execute(()->{
            HttpURLConnection conn=null;
            Bitmap result=null;
            try {
                conn=(HttpURLConnection)new URL("https://tile.openstreetmap.org/"+path+".png").openConnection();
                conn.setRequestProperty("User-Agent","HRV-V9/9.0.6 (Android; tw.hrv.v9)");
                conn.setConnectTimeout(4500);
                conn.setReadTimeout(5500);
                try(InputStream in=conn.getInputStream()){result=nightTile(in);}
            } catch(IOException ignored){} finally{if(conn!=null)conn.disconnect();}
            Bitmap image=result;
            bridge.post(()->{
                pending.remove(path);
                if(image==null) {
                    if(retry.size()>64)retry.clear();
                    retry.put(path,SystemClock.elapsedRealtime()+15000);
                } else {
                    cache.put(path,image);
                    loaded++;
                    retry.remove(path);
                }
                if(active)invalidate();
            });
        });
    }
    @Override protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();
        paint.setStyle(Paint.Style.FILL);
        c.drawColor(0xff18212d);
        paint.setColor(Main.MUTED);
        paint.setTextSize(app.dp(19));
        paint.setTextAlign(Paint.Align.CENTER);
        if(fixTime==0 && destination==null){
            c.drawText(app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==0?
                    "正在接收 GPS 訊號":"點地圖開啟精確定位",w/2f,h/2f,paint);
            return;
        }
        int n=1<<zoom;
        double cx=destination==null?x:destination.worldX();
        double cy=destination==null?y:destination.worldY();
        double left=cx*n-w/(2.0*side), top=cy*n-h*(destination==null?.59:.5)/side;
        for(int i=(int)Math.floor(left);i<left+w/(double)side;i++){
            for(int j=(int)Math.floor(top);j<top+h/(double)side;j++){
                if(j<0||j>=n)continue;
                String path=zoom+"/"+Math.floorMod(i,n)+"/"+j;
                Bitmap b=cache.get(path);
                if(b==null){fetch(path);continue;}
                int l=(int)Math.round((i-left)*side),t=(int)Math.round((j-top)*side);
                tile.set(l,t,l+side,t+side);
                c.drawBitmap(b,null,tile,paint);
            }
        }
        if(destination!=null){
            float px=w/2f,py=h/2f,r=app.dp(15);
            paint.setColor(Color.WHITE);
            c.drawCircle(px,py-r*1.65f,r+app.dp(3),paint);
            paint.setColor(0xffcd3345);
            Path point=new Path();
            point.moveTo(px,py);
            point.lineTo(px-r*.9f,py-r*1.25f);
            point.lineTo(px+r*.9f,py-r*1.25f);
            point.close();
            c.drawPath(point,paint);
            c.drawCircle(px,py-r*1.65f,r,paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(px,py-r*1.65f,r*.4f,paint);
            return;
        }
        c.save();
        c.translate(w/2f,h*.59f);
        c.scale(app.dp(24)/24f,app.dp(24)/24f);
        c.rotate(bearing);
        paint.setColor(0x48206bff);
        c.drawCircle(0,0,36,paint);
        paint.setColor(0xffffffff);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(6);
        c.drawPath(arrow,paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(SystemClock.elapsedRealtime()-fixTime>5000?0xff657589:0xff135df5);
        c.drawPath(arrow,paint);
        c.restore();
    }
}
