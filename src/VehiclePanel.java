package tw.hrv.v9;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import static tw.hrv.v9.ObdValues.UNKNOWN;
import tw.hrv.v9.ObdValues.Motion;
import static tw.hrv.v9.ObdLink.Reading.*;

final class VehiclePanel extends LinearLayout {
    private final Main app;
    private final EnergyMeter meter;
    private final LinearLayout journey;
    private View separator;
    private int arrangement=-1;
    private final TextView speed,distance;
    private int water=UNKNOWN,supply=UNKNOWN,soc=UNKNOWN;
    private HybridData hv=HybridData.NONE;
    private final EvMode ev=new EvMode();
    private String motion="idle";
    private boolean foreground;
    private ObdLink current;
    private long received;
    private int samples;
    private String state;
    private volatile String batteryReply="";
    private final Runnable retry=this::connect;

    VehiclePanel(Main main){
        super(main);
        app=main;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        meter=new EnergyMeter(main);
        app.add(this,meter,1,0);
        journey=app.line(true);
        speed=reading("GPS 車速",Main.BLUE);
        if(app.universal){separator=new View(app);separator.setBackground(app.ruleColor(0xff50565d));journey.addView(separator);}
        else app.divider(journey,false);
        distance=reading("本趟里程",Main.MINT);
        if(app.universal)wide(false);
        app.add(this,journey,1,0);
        display();
        setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33ffffff),null,app.box(0xffffffff,14)));
        setOnClickListener(v->options());
        setFocusable(true);
    }
    private TextView reading(String title,int color){
        LinearLayout parent=journey;
        if(app.universal){
            parent=app.line(true);
            app.add(journey,parent,1,0);
        }
        app.add(parent,app.label(title,19,color),1,0);
        TextView value=app.label("—",34,Main.TEXT);
        app.add(parent,value,1.75f,0);
        return value;
    }
    void wide(boolean wide){
        int orientation=wide?HORIZONTAL:VERTICAL;
        if(separator==null || arrangement==orientation)return;
        arrangement=orientation;
        journey.setOrientation(orientation);
        for(int i=0;i<journey.getChildCount();i++){
            View child=journey.getChildAt(i);
            if(child==separator)child.setLayoutParams(new LayoutParams(wide?app.dp(1):-1,wide?-1:app.dp(1)));
            else child.setLayoutParams(new LayoutParams(wide?0:-1,wide?-1:0,1));
        }
    }
    void gps(int kmh,float metres,long fix){
        ev.gps(kmh,fix);
        app.setElectric(ev.active(SystemClock.elapsedRealtime()));
        speed.setText(kmh<0?"— km/h":kmh+" km/h");
        distance.setText(String.format(Locale.US,"%.1f km",metres/1000f));
    }
    private void display(){
        boolean fallback=water==UNKNOWN && soc==UNKNOWN && !hv.hasPower();
        meter.setVisibility(fallback?GONE:VISIBLE);
        journey.setVisibility(fallback?VISIBLE:GONE);
        meter.set(water,soc,hv,state);
    }
    private boolean enabled(){return app.prefs.getBoolean("obdEnabled",!app.universal);}
    private boolean allowed(){
        return Build.VERSION.SDK_INT<31 || app.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
            ==PackageManager.PERMISSION_GRANTED;
    }
    private void options(){
        boolean on=enabled();
        new AlertDialog.Builder(app).setTitle("車輛資訊  ·  OBDII")
                .setMessage("水溫  "+ObdValues.value(water)+" °C\n"+
                        "大電池電量  "+HybridData.percent(soc)+"\n高壓電池  "+hv.voltage()+" V     "+hv.amps()+" A\n"+
                        "電池端  "+hv.flow()+"   "+hv.power()+" kW\nOBD 插座  "+ObdValues.volts(supply)+" V\n\n"+state+
                        "\n\n箭頭向左為充電，向右為放電。開啟 Torque 前請先暫停連線。")
                .setPositiveButton(on?"暫停連線":"啟用連線",(d,i)->{
                    app.prefs.edit().putBoolean("obdEnabled",!on).apply();
                    reset();
                    if(!on&&!allowed())app.requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},2);
                    else connect();
                }).setNeutralButton(allowed()?"重新連線":"允許藍牙",(d,i)->{
                    app.prefs.edit().putBoolean("obdEnabled",true).apply();
                    reset();
                    if(!allowed())app.requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},2);
                    else connect();
                }).setNegativeButton("關閉",null).show();
    }
    private void empty(String message){
        state=message;
        received=0;
        water=supply=soc=UNKNOWN;
        hv=HybridData.NONE;
        motion="idle";
        ev.clear();
        app.setElectric(false);
        display();
    }
    private void render(int c,int mv,int level,HybridData pack,long start,Motion engine,Motion road){
        if(c==UNKNOWN && mv==UNKNOWN && level==UNKNOWN && !pack.hasPower()){
            empty("等待 ECU");return;
        }
        water=c;
        supply=mv;
        soc=level;
        hv=pack;
        received=SystemClock.elapsedRealtime();
        motion="engine="+(pack.kw()>=.05?engine.name():"SKIPPED")+
                " road="+(engine==Motion.ZERO?road.name():"SKIPPED")+" latencyMs="+(received-start);
        app.setElectric(ev.sample(received,start,pack,engine,road));
        samples++;
        state=pack.hasPower()?"OBD 已連線":level==UNKNOWN?"等待大電池資料":"功率未提供";
        display();
    }
    void start(){
        foreground=true;
        if(current==null)connect();
    }
    private void connect(){
        app.ui.removeCallbacks(retry);
        if(!foreground || current!=null)return;
        if(!enabled()){empty("OBD 已暫停");return;}
        if(!allowed()){empty("點此允許藍牙");return;}
        empty("OBD 連線中");
        ObdLink link=new ObdLink();
        current=link;
        new Thread(()->sample(link),"V9-OBD").start();
    }
    private void sample(ObdLink link){
        String message="OBD 未連線";
        int missing=0;
        try(ObdLink session=link){
            session.open(app.getApplicationContext());
            if(!session.read(DEVICE).toUpperCase(Locale.ROOT).contains("ELM327"))
                throw new IOException("讀取器未就緒");
            long slow=0,diagnostic=0;
            int c=UNKNOWN,level=UNKNOWN,mv=UNKNOWN;
            while(!session.isClosed()){
                long now=SystemClock.elapsedRealtime();
                if(now>=slow){
                    c=ObdValues.temperature(session.read(COOLANT));
                    level=HybridData.percent10(session.read(CHARGE));
                    slow=now+3000;
                }
                if(now>=diagnostic){
                    mv=ObdValues.voltage(session.read(VOLTS));
                    diagnostic=now+5000;
                }
                long start=SystemClock.elapsedRealtime();
                String reply=session.read(BATTERY);
                HybridData pack=HybridData.decode(reply);
                Motion engine=pack.kw()>=.05?ObdValues.engine(session.read(ENGINE_SPEED)):Motion.UNKNOWN;
                Motion road=engine==Motion.ZERO?ObdValues.road(session.read(ROAD_SPEED)):Motion.UNKNOWN;
                batteryReply=pack.hasPower()?"":reply.replace('\n','|').replace('\r','|');
                final int temp=c,v=mv,charge=level;
                app.ui.post(()->{if(current==link)render(temp,v,charge,pack,start,engine,road);});
                if(!pack.hasPower() && c==UNKNOWN && level==UNKNOWN)missing++;
                else missing=0;
                if(missing>=6){message="等待 ECU";break;}
                Thread.sleep(500);
            }
        }catch(SecurityException denied){message="需要藍牙權限";}
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
        catch(IOException | RuntimeException unavailable){message="OBD 未連線";}
        String reason=message;
        app.ui.post(()->{
            if(current!=link)return;
            current=null;
            empty(reason);
            if(foreground && enabled())app.ui.postDelayed(retry,15000);
        });
    }
    void check(long now){
        app.setElectric(ev.active(now));
        if(received!=0 && now-received>7000)empty("OBD 資料逾時");
    }
    private void reset(){
        app.ui.removeCallbacks(retry);
        ObdLink old=current;
        current=null;
        if(old!=null)old.close();
        empty("OBD 已暫停");
    }
    void stop(){foreground=false;reset();}
    String coolant(){return water==UNKNOWN?"—":water+"°C";}
    String voltage(){return supply==UNKNOWN?"—":ObdValues.volts(supply)+" V";}
    String status(){
        return "panel="+(journey.getVisibility()==VISIBLE?"GPS":"OBD")+" speed="+speed.getText()+
            " distance="+distance.getText()+" OBD="+state+" samples="+samples+" coolant="+ObdValues.value(water)+
            " supply="+ObdValues.volts(supply)+" soc="+HybridData.percent(soc)+
            " hvV="+hv.voltage()+" hvA="+hv.amps()+" flow="+hv.flow()+" kW="+hv.power()+
            " "+ev.status()+" "+motion+
            (batteryReply.isEmpty()?"":" PID019A="+batteryReply);
    }
}
