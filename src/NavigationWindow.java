package tw.hrv.v9;

import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;

/** Opens the navigation app as a separately touchable window on the home display. */
final class NavigationWindow {
    private final Main app;
    private final Runnable launch=this::open;
    private final Runnable verified=this::clearTrial;
    private boolean pending;
    private Intent route;
    private long opened;
    private int launches;
    private String state="idle";

    NavigationWindow(Main app){this.app=app;}

    private void clearTrial(){
        app.ui.removeCallbacks(verified);
        if(app.universal)app.prefs.edit().remove("tryingWindow").apply();
    }
    void leavingForSetup(){
        clearTrial();
        opened=0;
        pending=false;
        app.ui.removeCallbacks(launch);
    }
    private void external(String pkg,Intent intent){
        leavingForSetup();
        route=null;
        if(!app.selected.isEmpty())app.rememberMap("");
        state="external";
        if(intent==null)intent=app.getPackageManager().getLaunchIntentForPackage(pkg);
        if(intent==null){app.toast("找不到導航 App");return;}
        try{
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            app.startActivity(intent);
            launches++;
        }catch(RuntimeException e){app.toast("無法開啟"+app.navName(pkg));}
    }

    void choose(String pkg,Intent destination){
        if(!pkg.isEmpty() && app.getPackageManager().getLaunchIntentForPackage(pkg)==null){
            app.toast("找不到導航 App");
            return;
        }
        if(app.universal && Universal.target(app,pkg)==Compatibility.Target.EXTERNAL){
            external(pkg,destination);
            return;
        }
        boolean wasExternal=!app.selected.isEmpty();
        clearTrial();
        app.ui.removeCallbacks(launch);
        pending=false;
        opened=0;
        route=destination;
        app.rememberMap(pkg);
        if(wasExternal){
            // Put the previous freeform window behind HOME before placing the next one.
            // Otherwise Android offsets overlapping tasks and covers part of the gauges.
            Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if(app.universal)home=new Intent(app,Main.class).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            android.content.ComponentName component=home.resolveActivity(app.getPackageManager());
            if(component!=null && app.getPackageName().equals(component.getPackageName())){
                try{app.startActivity(home);}catch(RuntimeException ignored){}
            }
        }
        home();
    }

    void home(){
        app.ui.removeCallbacks(launch);
        pending=!app.selected.isEmpty();
        if(pending)focused();
        else state="built-in";
    }
    void focused(){
        if(!pending || !app.started)return;
        app.ui.removeCallbacks(launch);
        app.ui.postDelayed(launch,220);
    }
    private void fallback(String message){
        clearTrial();
        pending=false;
        opened=0;
        route=null;
        state=message;
        app.rememberMap("");
        app.toast(message);
    }
    private void open(){
        if(!pending || !app.started || !app.hasWindowFocus() || app.isFinishing())return;
        if(app.isInMultiWindowMode()){
            if(app.universal)fallback("分割畫面下使用內建地圖");
            return;
        }
        if(app.map.getWidth()<=0 || app.map.getHeight()<=0)return;
        pending=false;
        if(!Universal.freeform(app)){
            fallback("車機未啟用自由視窗");
            return;
        }
        Intent intent=route;
        route=null;
        if(intent==null)intent=app.getPackageManager().getLaunchIntentForPackage(app.selected);
        if(intent==null){fallback("找不到導航 App");return;}
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int[] pos=new int[2];
        app.map.getLocationOnScreen(pos);
        Rect bounds=new Rect(pos[0],pos[1],pos[0]+app.map.getWidth(),pos[1]+app.map.getHeight());
        try{
            ActivityOptions options=ActivityOptions.makeBasic()
                    .setLaunchDisplayId(app.map.getDisplay().getDisplayId())
                    .setLaunchBounds(bounds);
            Bundle request=options.toBundle();
            // Android 13 on this FYT unit defaults to fullscreen for an existing task.
            // Supply the freeform mode along with the public launch bounds.
            request.putInt("android.activity.windowingMode",5);
            opened=SystemClock.elapsedRealtime();
            if(app.universal){
                app.prefs.edit().putString("tryingWindow",app.selected).apply();
                app.ui.removeCallbacks(verified);
                app.ui.postDelayed(verified,Compatibility.TRIAL_MS);
            }
            app.startActivity(intent,request);
            launches++;
            state=bounds.toShortString();
            if(Main.AMAP.equals(app.selected) && Intent.ACTION_MAIN.equals(intent.getAction()))
                MapAssist.opened(app);
        }catch(RuntimeException denied){
            if(app.universal){
                String pkg=app.selected;
                Universal.useExternal(app);
                app.toast("左框不可用，改用全螢幕");
                external(pkg,intent);
            }else fallback("無法在左框開啟"+app.navName(app.selected));
        }
    }
    void stop(){
        app.ui.removeCallbacks(launch);
        pending=false;
        route=null;
        // A fullscreen-only app can immediately hide HOME. Do not reopen it in a loop.
        if(Compatibility.lostWindow(opened,SystemClock.elapsedRealtime(),app.universal)){
            state="fullscreen fallback";
            if(app.universal)Universal.useExternal(app);
            app.rememberMap("");
        }
        clearTrial();
        opened=0;
    }
    String status(){return "window="+state+" launches="+launches+" pending="+pending;}
}
