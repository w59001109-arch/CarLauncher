package tw.hrv.v9;

import android.location.*;
import android.os.*;
import android.Manifest;

final class Local implements LocationListener {
    private final Main app;
    private final LocationManager lm;
    private boolean running;
    private long lastFix,lastSave;
    private float previousSpeed;
    final TripStats trip=new TripStats();
    private Location latest;
    Location recent(){
        if(latest==null || SystemClock.elapsedRealtime()-latest.getElapsedRealtimeNanos()/1000000>=5000)return null;
        return latest;
    }
    Local(Main app) {
        this.app=app;
        lm=app.getSystemService(LocationManager.class);
        long saved=app.prefs.getLong("driveTime",0);
        long gap=SystemClock.elapsedRealtime()-saved;
        if(saved>0 && gap>=0 && gap<900000 && app.prefs.getInt("driveBoot",-1)==boot()){
            trip.metres=app.prefs.getFloat("driveMetres",0);
            trip.movingMs=app.prefs.getLong("driveMovingMs",0);
            trip.previousMetres=app.prefs.getFloat("drivePreviousMetres",trip.movingMs==0?trip.metres:0);
        }
        clearSpeed();
    }
    private int boot(){
        return android.provider.Settings.Global.getInt(app.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT,-1);
    }
    private void save(){
        if(lastFix==0)return;
        app.prefs.edit().putLong("driveTime",lastFix).putInt("driveBoot",boot())
                .putFloat("driveMetres",trip.metres).putLong("driveMovingMs",trip.movingMs)
                .putFloat("drivePreviousMetres",trip.previousMetres).apply();
        lastSave=lastFix;
    }
    void clearSpeed(){
        save();
        lastFix=0;
        latest=null;
        app.vehicle.gps(-1,trip.metres,-1);
    }
    void check(long now){
        if(lastFix!=0 && now-lastFix>=5000)clearSpeed();
    }
    void start(){
        if(running || app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=0)return;
        try{
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);
            running=true;
            Location last=lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if(last!=null)onLocationChanged(last);
        }catch(RuntimeException unavailable){clearSpeed();}
    }
    void stop(){
        if(running)lm.removeUpdates(this);
        running=false;
        clearSpeed();
    }
    public void onLocationChanged(Location loc){
        if(!running)return;
        long now=SystemClock.elapsedRealtime();
        long age=now-loc.getElapsedRealtimeNanos()/1_000_000;
        if(age<0 || age>=5000)return;
        latest=loc;
        if(loc.hasSpeed() && (!loc.hasSpeedAccuracy() || loc.getSpeedAccuracyMetersPerSecond()<=3)){
            long fix=now-age;
            if(fix<=lastFix)return;
            float speed=loc.getSpeed()<0.8f?0:loc.getSpeed();
            // Integrate GPS speed only across continuous fixes, excluding gaps and stationary drift.
            if(lastFix>0)trip.add(previousSpeed,speed,fix-lastFix);
            previousSpeed=speed;
            lastFix=fix;
            if(fix-lastSave>=15000)save();
            app.vehicle.gps(Math.round(speed*3.6f),trip.metres,fix);
        }
        app.maps.follow.position(loc);
    }
    public void onStatusChanged(String p,int status,Bundle b){}
    public void onProviderEnabled(String p){}
    public void onProviderDisabled(String p){clearSpeed();}
}
