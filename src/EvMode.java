package tw.hrv.v9;

import tw.hrv.v9.ObdValues.Motion;

/** Conservative inference from fresh, read-only OBD samples. */
final class EvMode {
    private static final long MAX_AGE_MS=2500;
    private static final long GPS_AGE_MS=2000;
    private static final int GPS_MIN_KMH=6;
    private long last=-1;
    private long gpsAt=-1;
    private int gpsSpeed=-1;
    private boolean confirmed,usingGps;
    private String reason="waiting";
    private int entries,gpsSamples,missingEngine,missingRoad,conflicts;

    void gps(int kmh,long fix){
        gpsSpeed=kmh;
        gpsAt=fix;
        if(usingGps && kmh<GPS_MIN_KMH)reject("gps-slow");
    }
    private boolean gpsMoving(long now){
        return gpsSpeed>=GPS_MIN_KMH && gpsAt>=0 && now>=gpsAt && now-gpsAt<=GPS_AGE_MS;
    }
    boolean sample(long now,long start,HybridData pack,Motion engine,Motion road){
        if(now<start || now-start>MAX_AGE_MS)return reject("late");
        if(!pack.hasPower() || pack.kw()<.05)return reject("no-discharge");
        if(engine==Motion.CONFLICT || road==Motion.CONFLICT){
            conflicts++;
            return reject("conflicting-frames");
        }
        if(engine==Motion.UNKNOWN){missingEngine++;return reject("rpm-unavailable");}
        if(engine!=Motion.ZERO)return reject("engine-running");
        if(road==Motion.ZERO)return reject("stationary");
        usingGps=road==Motion.UNKNOWN;
        if(usingGps){
            missingRoad++;
            if(!gpsMoving(now))return reject("no-speed");
            gpsSamples++;
        }
        // Compare consecutive completions. Using the previous request's start
        // here charged the latency of both requests against a single interval.
        boolean next=last>=0 && now>last && now-last<=MAX_AGE_MS;
        if(next && !confirmed)entries++;
        confirmed=next;
        last=now;
        reason=(confirmed?"on-":"pending-")+(usingGps?"gps":"obd");
        return confirmed;
    }
    boolean active(long now){
        if(last<0)return false;
        if(now<last || now-last>MAX_AGE_MS)return reject("expired");
        if(usingGps && !gpsMoving(now))return reject("gps-expired");
        return confirmed;
    }
    private boolean reject(String why){
        last=-1;
        confirmed=false;
        usingGps=false;
        reason=why;
        return false;
    }
    void clear(){reject("offline");}
    String status(){
        return "EV="+reason+" entries="+entries+" gpsUsed="+gpsSamples+
                " missingRPM="+missingEngine+" missingSpeed="+missingRoad+" conflicts="+conflicts;
    }
}
