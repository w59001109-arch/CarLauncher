package tw.hrv.v9;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The optional launcher entry stays disabled during the first-run compatibility check. */
public final class SetupActivity extends Activity {
    private static final int GREEN=0xff71e8bd, WHITE=0xfff1f5fa, GREY=0xffb4c1cd;
    private SharedPreferences prefs;
    private final Map<String,TextView> choices=new LinkedHashMap<>();
    private String choice;
    private boolean window, fyt, first;
    private TextView explanation,location,media,assist;
    private Switch fuel,obd;
    private TextView deviceButton;
    private String obdAddress;
    private boolean pickingDevice;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int rim,int radius){
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);g.setCornerRadius(dp(radius));g.setStroke(dp(1),rim);
        return g;
    }
    private LinearLayout row(boolean vertical){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private TextView text(String label,int size,int color){
        TextView t=new TextView(this);
        t.setText(label);t.setTextColor(color);t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0,dp(4),0,dp(4));
        if(size>=19)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    private TextView action(String label,Runnable task){
        TextView t=text(label,16,WHITE);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setPadding(dp(10),dp(8),dp(10),dp(8));
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x3371e8bd),
                shape(0xff212831,0xff343e49,13),null));
        t.setFocusable(true);
        t.setOnClickListener(v->task.run());
        return t;
    }
    private void add(LinearLayout parent,View v,int gap){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(gap);
        parent.addView(v,p);
    }
    private void column(LinearLayout parent,View v,int gap){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.leftMargin=dp(gap);
        parent.addView(v,p);
    }
    private LinearLayout card(String title){
        LinearLayout card=row(true);
        card.setGravity(Gravity.TOP);
        card.setBackground(shape(0xff11161c,0xff303943,22));
        card.setPadding(dp(18),dp(12),dp(18),dp(16));
        add(card,text(title,21,WHITE),0);
        return card;
    }
    private void option(LinearLayout parent,String key,String name,boolean enabled){
        TextView t=action(name,()->select(key));
        choices.put(key,t);
        t.setEnabled(enabled);
        t.setAlpha(enabled?1f:.48f);
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setTag(name);
        add(parent,t,8);
    }
    private void select(String key){
        if(!choices.containsKey(key) || !choices.get(key).isEnabled())key="";
        choice=key;
        for(Map.Entry<String,TextView> entry:choices.entrySet()){
            boolean active=key.equals(entry.getKey());
            TextView t=entry.getValue();
            t.setSelected(active);
            t.setText((active?"●   ":"○   ")+t.getTag());
            t.setTextColor(active?GREEN:WHITE);
            t.setBackground(shape(active?0xff10332d:0xff1a2028,active?0xff449d82:0xff2b343e,13));
        }
        String detail=key.isEmpty()?
            "使用內建地圖。點底部「導航」可選其他 App。":
            key.equals("*")?"保留桌面地圖。點「導航」選 App，以一般方式開啟，返回時不會重開。":
            "每次回到 V9 嘗試開啟左框。若車機強制全螢幕，返回後改用桌面地圖。";
        explanation.setText(detail);
    }
    private Switch toggle(String label,boolean checked){
        Switch s=new Switch(this);
        s.setText(label);s.setTextColor(WHITE);s.setTextSize(16);s.setMinHeight(dp(48));
        s.setChecked(checked);
        return s;
    }
    private boolean granted(String name){return checkSelfPermission(name)==PackageManager.PERMISSION_GRANTED;}
    private void chooseDevice(){
        if(!ObdDevices.allowed(this)){
            pickingDevice=true;
            ObdDevices.request(this);
            return;
        }
        ObdDevices.choose(this,obdAddress,address->{
            obdAddress=address;
            obd.setChecked(!address.isEmpty());
            refreshDevice();
        });
    }
    private void refreshDevice(){
        if(deviceButton==null)return;
        String label=ObdDevices.summary(this,obdAddress);
        deviceButton.setText(obdAddress.isEmpty()?label:"更換裝置  ·  "+label);
    }
    private void open(String action){
        try{startActivity(new Intent(action));}
        catch(RuntimeException e){Toast.makeText(this,"這台車機沒有提供此設定頁",Toast.LENGTH_LONG).show();}
    }
    private void access(String title,String message,String action){
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("開啟設定",(d,i)->open(action)).setNegativeButton("取消",null).show();
    }
    private void help(){
        new AlertDialog.Builder(this).setTitle("高德地圖與廣播")
            .setMessage("若高德只顯示一角或定位點偏右下，先選「全螢幕開啟」。相容的車機可另用電腦版高德修正工具。\n\n"+
                "若回到高德後廣播中斷，在 FYT 車機的「通用設定 → 導航應用設定」選高德地圖。這會影響原廠導航鍵。\n\n"+
                "高德左框輔助只處理首頁面板與定位鍵，無法修正地圖尺寸。")
            .setPositiveButton("知道了",null).show();
    }
    private void homeSettings(){
        new AlertDialog.Builder(this).setTitle("加入桌面選單")
            .setMessage("請先確認返回、地圖和音訊都正常。繼續會將 V9 通用版加入候選清單，由你在系統選擇預設桌面。要還原請在同一頁選原來的桌面。")
            .setNegativeButton("取消",null).setPositiveButton("繼續",(d,i)->{
                try{
                    getPackageManager().setComponentEnabledSetting(new ComponentName(this,getPackageName()+".Home"),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
                    open(Settings.ACTION_HOME_SETTINGS);
                }catch(RuntimeException e){Toast.makeText(this,"車機不允許變更桌面",Toast.LENGTH_LONG).show();}
            }).show();
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        prefs=Universal.prefs(this);
        first=!prefs.getBoolean("ready",false);
        window=Universal.freeform(this)&&!isInMultiWindowMode();
        fyt=Universal.fyt(this);
        boolean google=Universal.installed(this,Main.GOOGLE),amap=Universal.installed(this,Main.AMAP);
        boolean narrow=getResources().getConfiguration().screenWidthDp<560;
        LinearLayout root=row(true);
        root.setBackgroundColor(0xff06090d);
        root.setPadding(dp(18),dp(8),dp(18),dp(12));
        LinearLayout head=row(false);
        head.addView(text("V9",28,GREEN));
        column(head,text(first?"車機相容性檢查":"通用版設定",22,WHITE),12);
        head.addView(text("Android "+Build.VERSION.RELEASE,15,GREY));
        add(root,head,0);
        ScrollView scroll=new ScrollView(this);
        scroll.setClipToPadding(false);scroll.setPadding(0,dp(8),0,dp(12));
        LinearLayout body=row(narrow);body.setGravity(Gravity.TOP);
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=card("導航顯示");
        add(nav,text(window?"偵測到自由視窗，可試用左框":"未偵測到自由視窗，使用內建或全螢幕",15,window?GREEN:GREY),0);
        option(nav,"","內建地圖",true);
        option(nav,Main.GOOGLE,"Google 地圖"+(!google?"  ·  未安裝":window?"  ·  左框":"  ·  無左框"),window&&google);
        option(nav,Main.AMAP,"高德地圖"+(!amap?"  ·  未安裝":window?"  ·  左框":"  ·  無左框"),window&&amap);
        String current=prefs.getString("map","");
        if(!current.isEmpty() && !choices.containsKey(current) && window && Universal.installed(this,current))
            option(nav,current,"其他導航  ·  左框",true);
        option(nav,"*","全螢幕開啟",true);
        explanation=text("",14,GREY);add(nav,explanation,8);
        String initial=prefs.getInt("mode",0)==Compatibility.FULL?"*":current;
        select(saved==null?initial:saved.getString("choice",initial));
        if(amap)add(nav,action("高德顯示與廣播說明",this::help),8);
        LinearLayout info=card("車輛與權限");
        add(info,text(fyt?"找到 FYT 服務，收到有效資料才顯示油耗":"未找到 FYT 服務，改用 GPS 行程面板",15,fyt?GREEN:GREY),0);
        fuel=toggle("HR-V 油耗與續航",fyt&&(saved==null?prefs.getBoolean("fuel",false):saved.getBoolean("fuel")));
        if(fyt){
            add(info,fuel,2);
            add(info,text("只適用相容的 Honda 解碼器，其他車型請保持關閉。",14,GREY),0);
        }
        obdAddress=saved==null?prefs.getString(ObdDevices.ADDRESS,""):saved.getString(ObdDevices.ADDRESS,"");
        pickingDevice=saved!=null && saved.getBoolean("pickingDevice");
        boolean enabled=saved==null?prefs.getBoolean(ObdDevices.ENABLED,false):saved.getBoolean("obd");
        obd=toggle("藍牙 OBDII",enabled && !obdAddress.isEmpty() && ObdDevices.allowed(this));
        if(getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)){
            add(info,obd,3);
            deviceButton=action("",this::chooseDevice);
            add(info,deviceButton,0);
            add(info,text("先在系統配對傳統藍牙 ELM327。選好後套用，即可自動連線。",14,GREY),2);
            obd.setOnCheckedChangeListener((v,on)->{
                if(on && (obdAddress.isEmpty() || !ObdDevices.allowed(this))){
                    obd.setChecked(false);
                    chooseDevice();
                }
            });
        }else{
            obd.setChecked(false);
            add(info,text("未偵測到傳統藍牙，無法連接 OBD。",14,GREY),4);
        }
        location=action("定位",()->{
            if(granted(Manifest.permission.ACCESS_FINE_LOCATION))open(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},1);
        });
        add(info,action("桌面風格",()->startActivity(new Intent(this,StyleActivity.class))),8);
        add(info,location,8);
        media=action("音樂與神盾",()->access("音樂與神盾","通知存取權可讀取其他通知。V9 用來取得播放資訊及顯示神盾提醒，不開啟也能使用桌面。",Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        add(info,media,8);
        if(amap&&window){
            assist=action("高德左框輔助",()->access("高德左框輔助","這項無障礙權限可讀取畫面元件及操作手勢。V9 只在左框高德首頁收合面板與按定位，可略過。",Settings.ACTION_ACCESSIBILITY_SETTINGS));
            add(info,assist,8);
        }
        if(!first){
            add(info,action("系統預設桌面",this::homeSettings),8);
            add(info,action("車機系統設定",()->open(Settings.ACTION_SETTINGS)),8);
        }
        if(narrow){add(body,nav,0);add(body,info,12);}
        else{column(body,nav,0);column(body,info,14);}
        LinearLayout foot=row(false);
        column(foot,text(first?"先以 App 試用，保留原桌面。":"長按「應用程式」可再開啟設定。",14,GREY),0);
        TextView save=action(first?"進入 V9":"套用設定",this::save);
        save.setBackground(shape(GREEN,GREEN,16));save.setTextColor(0xff07241e);
        save.setMinWidth(dp(148));save.setTypeface(Typeface.DEFAULT_BOLD);foot.addView(save);
        add(root,foot,6);
        setContentView(root);
    }
    private void save(){
        prefs.edit().putBoolean("ready",true).putBoolean("fuel",fyt&&fuel.isChecked())
            .putString(ObdDevices.ADDRESS,obdAddress)
            .putBoolean(ObdDevices.ENABLED,obd.isChecked()&&!obdAddress.isEmpty()&&ObdDevices.allowed(this))
            .putInt("mode","*".equals(choice)?Compatibility.FULL:Compatibility.AUTO)
            .putString("map","*".equals(choice)?"":choice).apply();
        finish();
    }
    @Override public void onBackPressed(){
        if(first)prefs.edit().putBoolean("ready",true).apply();
        finish();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        b.putString("choice",choice);b.putBoolean("fuel",fuel.isChecked());b.putBoolean("obd",obd.isChecked());
        b.putString(ObdDevices.ADDRESS,obdAddress);
        b.putBoolean("pickingDevice",pickingDevice);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==ObdDevices.REQUEST && pickingDevice){
            pickingDevice=false;
            if(ObdDevices.allowed(this))chooseDevice();
            else{
                obd.setChecked(false);
                ObdDevices.denied(this);
            }
        }
        refresh();
    }
    @Override protected void onResume(){super.onResume();refresh();}
    private void refresh(){
        refreshDevice();
        location.setText(granted(Manifest.permission.ACCESS_FINE_LOCATION)?"精確定位已允許":"允許定位與跟車");
        boolean allowed=false;
        try{allowed=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,Alerts.class));}
        catch(RuntimeException ignored){}
        media.setText("音樂與神盾  ·  "+(allowed?"已允許":"通知存取"));
        if(assist!=null)assist.setText("高德左框輔助  ·  "+("off".equals(MapAssist.status())?"選用":"已開啟"));
    }
}
