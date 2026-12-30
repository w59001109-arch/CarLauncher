package tw.hrv.v9;

import android.location.Location;
import android.text.format.DateFormat;

enum Tile {
    CLOCK("時間"), DATE("日期"), WEATHER("天氣"),
    ALTITUDE("海拔"), COURSE("行車方向"), DURATION("行駛時間"),
    AVERAGE("平均速度"), VOLTAGE("電瓶電壓"), WATER("水溫"),
    APP("App 捷徑");
    static final Tile[] DEFAULTS={CLOCK,WEATHER,COURSE,DURATION};
    final String title;
    Tile(String title){this.title=title;}

    String value(Main app){
        Location fix=app.local.recent();
        switch(this){
            case CLOCK:return DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
            case DATE:return DateFormat.format("MM/dd EEE",System.currentTimeMillis()).toString();
            case WEATHER:return app.prefs.getBoolean("weatherAllowed",false)?
                    app.weather.current(app,fix):"點選啟用";
            case ALTITUDE:return fix!=null && fix.hasAltitude()?Math.round(fix.getAltitude())+" m":"等待定位";
            case COURSE:return fix==null?"等待定位":fix.hasBearing() && fix.hasSpeed() && fix.getSpeed()>=.8f?
                    TripStats.heading(fix.getBearing()):"等待行駛";
            case DURATION:return app.local.trip.duration();
            case AVERAGE:return app.local.trip.average();
            case VOLTAGE:return app.vehicle.voltage();
            case WATER:return app.vehicle.coolant();
            default:return "";
        }
    }
}
