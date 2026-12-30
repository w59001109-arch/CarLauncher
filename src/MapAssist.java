package tw.hrv.v9;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.lang.ref.WeakReference;
import java.util.List;

/** A bounded, one-shot action for AMap's home sheet in V9's left window. */
public final class MapAssist extends AccessibilityService {
    private static final String ID=Main.AMAP+":id/";
    private static WeakReference<Main> host=new WeakReference<>(null);
    private static MapAssist service;
    private static long openedAt;
    private final Runnable check=this::inspect;
    private final Rect previous=new Rect();
    private boolean manual,dragged,running;
    private long deadline;
    private int folds,locations;
    private String result="idle";

    static void opened(Main app){
        host=new WeakReference<>(app);
        openedAt=SystemClock.uptimeMillis();
        if(service!=null)service.begin(false);
    }
    static void leave(Main app){
        if(host.get()!=app)return;
        if(service!=null)service.stop("left");
        host.clear();
    }
    static void locate(Main app){
        if(service==null){app.toast("高德左框服務尚未啟用");return;}
        if(!Main.AMAP.equals(app.selected))return;
        host=new WeakReference<>(app);
        service.begin(true);
    }
    static String status(){
        MapAssist s=service;
        return s==null?"off":s.result+" folds="+s.folds+" locations="+s.locations;
    }
    @Override protected void onServiceConnected(){
        service=this;
        if(host.get()!=null && SystemClock.uptimeMillis()-openedAt<10000)begin(false);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        // A user click during startup takes precedence. Never read entered text.
        if(running && event.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED)stop("user");
    }
    @Override public void onInterrupt(){stop("interrupted");}
    private void detach(){
        stop("off");
        if(service==this)service=null;
    }
    @Override public boolean onUnbind(Intent intent){detach();return super.onUnbind(intent);}
    @Override public void onDestroy(){detach();super.onDestroy();}

    private void stop(String reason){
        Main app=host.get();
        if(app!=null)app.ui.removeCallbacks(check);
        running=false;
        result=reason;
    }
    private void begin(boolean user){
        Main app=host.get();
        if(app==null)return;
        stop("waiting");
        manual=user;
        dragged=false;
        running=true;
        previous.setEmpty();
        deadline=SystemClock.uptimeMillis()+(user?2600:9000);
        app.ui.postDelayed(check,user?150:650);
    }
    private void retry(String why,int delay){
        Main app=host.get();
        if(!running || app==null)return;
        if(SystemClock.uptimeMillis()+delay>=deadline){
            stop(why);
            if(manual)app.toast("請在高德首頁使用「我的位置」");
            return;
        }
        result=why;
        app.ui.postDelayed(check,delay);
    }
    private static Rect bounds(AccessibilityNodeInfo n){
        Rect b=new Rect();
        n.getBoundsInScreen(b);
        return b;
    }
    private static AccessibilityNodeInfo unique(AccessibilityNodeInfo root,String id){
        List<AccessibilityNodeInfo> found=root.findAccessibilityNodeInfosByViewId(ID+id);
        AccessibilityNodeInfo match=null;
        for(AccessibilityNodeInfo n:found){
            if(!n.isVisibleToUser())continue;
            if(match!=null)return null;
            match=n;
        }
        return match;
    }
    private static AccessibilityNodeInfo location(AccessibilityNodeInfo root,Rect frame){
        for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText("我的位置")){
            if(!"我的位置".contentEquals(node.getContentDescription()==null?"":node.getContentDescription())
                    || !node.isClickable() || !node.isVisibleToUser() || !node.isEnabled())continue;
            Rect b=bounds(node);
            if(frame.contains(b) && b.centerX()>frame.right-frame.width()/4 &&
                    b.width()<frame.width()/5 && b.height()<frame.height()/5)return node;
        }
        return null;
    }
    private AccessibilityNodeInfo leftWindow(Rect frame){
        Rect screen=new Rect();
        // Windows are ordered front to back. Don't read other windows' view trees.
        for(AccessibilityWindowInfo w:getWindows()){
            w.getBoundsInScreen(screen);
            if(!Rect.intersects(frame,screen))continue;
            if(w.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD)return null;
            if(w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;
            if(!screen.equals(frame) || (!manual && !w.isActive()))return null;
            AccessibilityNodeInfo root=w.getRoot();
            if(root==null || !Main.AMAP.contentEquals(root.getPackageName()) ||
                    !bounds(root).equals(frame))return null;
            return root;
        }
        return null;
    }
    private void inspect(){
        if(!running || service!=this)return;
        Main app=host.get();
        if(app==null || !app.started || app.isFinishing() || !Main.AMAP.equals(app.selected)
                || app.isInMultiWindowMode() || app.appDrawer!=null || app.mapMenu!=null ||
                !app.map.isShown() || app.map.getDisplay()==null ||
                app.map.getDisplay().getDisplayId()!=Display.DEFAULT_DISPLAY){stop("inactive");return;}
        try{
            int[] pos=new int[2];
            app.map.getLocationOnScreen(pos);
            Rect frame=new Rect(pos[0],pos[1],pos[0]+app.map.getWidth(),pos[1]+app.map.getHeight());
            AccessibilityNodeInfo root=leftWindow(frame);
            if(root==null){retry("window",350);return;}
            AccessibilityNodeInfo bar=unique(root,"maphome_searchbar_bg");
            if(bar==null || !bar.isClickable()){retry("no-search-bar",400);return;}
            if(unique(root,"quickservice")==null){retry("no-sheet",400);return;}
            int tabs=0;
            for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByViewId(ID+"tab_bar_item_parent"))
                if(n.isVisibleToUser())tabs++;
            if(tabs<4){retry("no-tabs",400);return;}
            // AMap's native location ListView can hold focus even without text entry.
            AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(focused!=null && focused.isEditable()){stop("editing");return;}
            Rect r=bounds(bar);
            if(!frame.contains(r) || r.width()<frame.width()*0.65f || r.height()<app.dp(25)
                    || r.height()>frame.height()/5){stop("unfamiliar");return;}
            AccessibilityNodeInfo gps=location(root,frame);
            if(gps==null){retry("no-button",400);return;}
            // Require two identical frames. A moving panel may be under the user's finger.
            if(!previous.equals(r)){previous.set(r);retry("settling",230);return;}
            if(r.top-frame.top<frame.height()*0.62f){
                if(dragged){retry("folding",300);return;}
                if(!bar.refresh() || !r.equals(bounds(bar)) || !bar.isVisibleToUser()){
                    stop("changed");return;
                }
                Path path=new Path();
                path.moveTo(r.centerX(),r.centerY());
                path.lineTo(r.centerX(),frame.bottom-app.dp(40));
                GestureDescription swipe=new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(path,0,380)).build();
                if(!dispatchGesture(swipe,null,null)){stop("gesture-unavailable");return;}
                dragged=true;
                folds++;
                previous.setEmpty();
                retry("folding",850);
                return;
            }
            // Click AMap's native semantic target, never the overlapping screen coordinates.
            stop("locating");
            if(gps.refresh() && gps.isVisibleToUser() && gps.isClickable() &&
                    gps.performAction(AccessibilityNodeInfo.ACTION_CLICK)){
                locations++;
                result="located";
            }else{
                result="click-failed";
                if(manual)app.toast("高德暫時無法定位");
            }
        }catch(RuntimeException changed){
            // A window can be destroyed by Android at any time during inspection.
            stop("unavailable");
        }
    }
}
