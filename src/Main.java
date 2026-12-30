package tw.hrv.v9;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.*;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.*;

import android.widget.*;
import java.util.*;

public class Main extends Activity {
    Appearance style;
    private View desktop;
    private final WeakHashMap<Glass,Boolean> surfaces=new WeakHashMap<>();
    private final WeakHashMap<TextView,Integer> labels=new WeakHashMap<>();
    private final WeakHashMap<GradientDrawable,Integer> rules=new WeakHashMap<>();
    Glass glass(int corner,boolean strip){
        Glass g=new Glass(dp(corner),strip,style);
        surfaces.put(g,true);
        return g;
    }
    GradientDrawable ruleColor(int old){
        GradientDrawable line=box(style.divider(old),0);
        rules.put(line,old);
        return line;
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener styleChanges=(p,key)->{
        if(!Appearance.KEY.equals(key)||desktop==null)return;
        Appearance previous=style;
        style=Appearance.load(p.getString(key,null));
        for(Map.Entry<TextView,Integer> entry:labels.entrySet()){
            TextView t=entry.getKey();
            int original=entry.getValue();
            if(t.getCurrentTextColor()==previous.text(original))t.setTextColor(style.text(original));
        }
        desktop.setBackgroundColor(style.background());
        for(Glass g:surfaces.keySet())g.apply(style);
        for(Map.Entry<GradientDrawable,Integer> e:rules.entrySet())
            e.getKey().setColor(style.divider(e.getValue()));
        repaintStyle(desktop);
    };
    private void repaintStyle(View v){
        if(v instanceof EnergyMeter || v instanceof MediaStrip)v.invalidate();
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++)repaintStyle(group.getChildAt(i));
        }
    }
    static final int BG=0xff020203, PANEL=0xff151519, DEEP=0xff151e29, TEXT=0xfffbfbfb,
            MUTED=0xffc9cacf, MINT=0xff54e4a3, BLUE=0xff86d6ff;
    static final String GOOGLE="com.google.android.apps.maps", AMAP="com.autonavi.minimap",
            MUSIC="com.google.android.apps.youtube.music", RADAR="tw.com.ainvest.outpack";
    static final String C4="hrv:c4";
    private static final int LARGE_CORNER_DP=31, PANEL_GAP_DP=11;
    final String[] defaults={"com.google.android.youtube",MUSIC,"com.syu.fourcamera2",
            C4,"com.syu.eq","com.android.settings"};
    final String[] names={"YouTube","YouTube Music","360 環景","C4","DSP","設定"};
    SharedPreferences prefs;
    boolean universal,compact;
    private View fuelStack,fuelRule;
    private final Map<TextView,View[]> metricRows=new LinkedHashMap<>();
    TextView instant,average,trip,range,notice,mapAction;
    View dashboard;
    Gauge gauge;
    FrameLayout map,rightPane;
    FollowMap follow;
    NavigationWindow navigator;
    TextView reopen;
    LinearLayout dockBar,instruments,appDrawer;
    PopupWindow mapMenu;
    DestinationSearch search;
    Car car;
    Local local;
    VehiclePanel vehicle;
    int[] data;
    private boolean electric;
    String selected;
    MediaController controller;
    MediaStrip media;
    boolean watching,started;
    long nextSessionCheck;
    final MediaController.Callback tracks=new MediaController.Callback(){
        @Override public void onMetadataChanged(MediaMetadata meta){
            if(controller!=null)media.metadata(controller.getMetadata());
        }
        @Override public void onPlaybackStateChanged(PlaybackState state){musicSession();}
        @Override public void onSessionDestroyed(){musicSession();}
    };
    private void disconnectMusic(){
        if(watching)getSystemService(MediaSessionManager.class).removeOnActiveSessionsChangedListener(sessionChanges);
        watching=false;
        if(controller!=null)controller.unregisterCallback(tracks);
        controller=null;
    }
    void musicSession(){
        if(!started)return;
        nextSessionCheck=SystemClock.elapsedRealtime()+3000;
        try{
            MediaSessionManager manager=getSystemService(MediaSessionManager.class);
            ComponentName listener=new ComponentName(this,Alerts.class);
            if(!watching){
                manager.addOnActiveSessionsChangedListener(sessionChanges,listener,ui);
                watching=true;
            }
            MediaController current=null;
            int best=0;
            for(MediaController candidate:manager.getActiveSessions(listener)){
                PlaybackState state=candidate.getPlaybackState();
                if(state==null)continue;
                int code=state.getState();
                int score=code==PlaybackState.STATE_PLAYING?3:
                        code==PlaybackState.STATE_BUFFERING || code==PlaybackState.STATE_CONNECTING?2:
                        code==PlaybackState.STATE_PAUSED || code==PlaybackState.STATE_STOPPED?1:0;
                if(score>best){current=candidate;best=score;}
                if(best==3)break;
            }
            if(controller!=null && current!=null && controller.getSessionToken().equals(current.getSessionToken())){
                media.refresh();
                return;
            }
            if(controller!=null)controller.unregisterCallback(tracks);
            controller=current;
            if(controller!=null) controller.registerCallback(tracks,ui);
            media.metadata(current==null?null:current.getMetadata());
        }catch(SecurityException denied){
            disconnectMusic();
            media.accessNeeded();
        }
    }
    final MediaSessionManager.OnActiveSessionsChangedListener sessionChanges=list->musicSession();
    final Handler ui = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() {
        public void run() {
            long now=SystemClock.elapsedRealtime();
            if(selected.isEmpty())follow.check();
            vehicle.check(now);
            if(now>=nextSessionCheck)musicSession();
            else media.refresh();
            local.check(now);
            if(universal)updateTiles();
            boolean alert=now<Alerts.until;
            notice.setText(alert ? Alerts.warning : "");
            notice.setVisibility(alert?View.VISIBLE:View.GONE);
            dashboard.setVisibility(alert?View.INVISIBLE:View.VISIBLE);
            if(universal)fuelPanel(alert);
            ui.postDelayed(this,500);
        }
    };

    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    GradientDrawable box(int color,int radius){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(vertical?1:0);
        l.setGravity(Gravity.CENTER);
        return l;
    }
    void add(LinearLayout parent,View child,float weight,int margin){
        boolean vertical=parent.getOrientation()==1;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(vertical?-1:0,vertical?0:-1,weight);
        p.setMargins(dp(margin),dp(margin),dp(margin),dp(margin));
        parent.addView(child,p);
    }
    TextView label(String title,int size,int color){
        TextView t=new TextView(this);
        t.setText(title);
        t.setGravity(Gravity.CENTER);
        if(color==TEXT || color==MUTED || color==0xffe3e0df)labels.put(t,color);
        t.setTextColor(style.text(color));
        t.setTextSize(size);
        t.setIncludeFontPadding(false);
        if(size>=16 || (compact && size>=12))t.setAutoSizeTextTypeUniformWithConfiguration(compact?11:Math.max(12,size*7/10),size,1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }
    TextView button(String title,int size,Runnable action){
        TextView b=label(title,size,TEXT);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4467ceff),box(PANEL,16),null));
        b.setOnClickListener(v->action.run());
        return b;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void launch(String pkg){
        if(universal && "com.android.settings".equals(pkg)){
            try{startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}
            catch(RuntimeException e){toast("車機未提供系統設定");}
            return;
        }
        if(navigationApps().contains(pkg)){chooseMap(pkg);return;}
        Intent intent=getPackageManager().getLaunchIntentForPackage(pkg);
        if(intent==null) {toast("找不到應用程式，長按可更換");return;}
        try {startActivity(intent);} catch(RuntimeException e){toast("無法開啟應用程式");}
    }
    String title(String pkg) {
        try {
            PackageManager pm=getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();
        } catch(Exception e){return pkg;}
    }
    interface Pick {void choose(String pkg);}
    void setup(){
        if(!universal)return;
        closeDrawer();
        MapAssist.leave(this);
        navigator.leavingForSetup();
        startActivity(new Intent(this,SetupActivity.class));
    }
    void closeDrawer(){
        if(appDrawer==null)return;
        rightPane.removeView(appDrawer);
        appDrawer=null;
        instruments.setVisibility(View.VISIBLE);
    }
    void editShortcut(String key,String name,Runnable refresh){
        boolean empty=name==null;
        apps(empty?"新增捷徑":"更換捷徑 · "+name,p->{
            SharedPreferences.Editor edit=prefs.edit();
            if(p==null)edit.putString(key,"");
            else edit.putString(key,p);
            edit.apply();
            refresh.run();
        },!empty);
    }
    void apps(String heading,Pick pick) {
        apps(heading,pick,false);
    }
    void apps(String heading,Pick pick,boolean removable) {
        closeDrawer();
        PackageManager pm=getPackageManager();
        List<ResolveInfo> items=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER),0);
        items.sort(new ResolveInfo.DisplayNameComparator(pm));
        LinkedHashMap<String,String> packages=new LinkedHashMap<>();
        for(ResolveInfo r:items) {
            String id=r.activityInfo.packageName;
            if (!id.equals(getPackageName())) packages.put(id,r.loadLabel(pm).toString());
        }
        String[] ids=packages.keySet().toArray(new String[0]);
        // Navigation owns a separate window above HOME. Keep the picker entirely
        // in the right column so the map can stay open without covering any apps.
        LinearLayout drawer=line(true);
        drawer.setBackground(glass(LARGE_CORNER_DP,false));
        drawer.setPadding(dp(14),dp(10),dp(14),dp(14));
        LinearLayout header=line(false);
        TextView caption=label(heading,19,TEXT);
        caption.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        caption.setPadding(dp(12),0,0,0);
        add(header,caption,1,0);
        if(removable){
            TextView remove=button("移除捷徑",15,()->{
                closeDrawer();
                pick.choose(null);
            });
            header.addView(remove,dp(90),dp(48));
        }
        TextView close=button("關閉",17,this::closeDrawer);
        close.setTextColor(MINT);
        header.addView(close,dp(88),dp(48));
        drawer.addView(header,-1,dp(54));
        divider(drawer,false);
        GridView grid=new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(128));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalScrollBarEnabled(true);
        add(drawer,grid,1,0);
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return ids.length;}
            public String getItem(int i){return ids[i];}
            public long getItemId(int i){return i;}
            public View getView(int i,View v,ViewGroup parent){
                TextView item;
                if(v instanceof TextView)item=(TextView)v;
                else {
                    item=label("",16,TEXT);
                    item.setHeight(dp(104));
                    item.setPadding(dp(4),dp(12),dp(4),dp(4));
                    item.setCompoundDrawablePadding(dp(6));
                }
                item.setText(packages.get(ids[i]));
                setIcon(item,ids[i],42);
                return item;
            }
        });
        grid.setOnItemClickListener((p,v,i,id)->{
            if(appDrawer!=drawer)return;
            closeDrawer();
            pick.choose(ids[i]);
        });
        appDrawer=drawer;
        instruments.setVisibility(View.INVISIBLE);
        rightPane.addView(drawer,new FrameLayout.LayoutParams(-1,-1));
    }
    void dock(LinearLayout row){
        dockBar=row;
        row.removeAllViews();
        row.setBackground(glass(31,true));
        row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        GradientDrawable rule=ruleColor(0xff77777a);
        rule.setSize(dp(1),dp(1));
        row.setDividerDrawable(rule);
        row.setDividerPadding(dp(16));
        for(int i=0;i<DockSlots.COUNT;i++){
            boolean drawer=i==0;
            boolean settings=universal && i==DockSlots.COUNT-1;
            String key=DockSlots.key(i);
            String fallback=DockSlots.vehicleDefault(i,defaults);
            String pkg=universal?DockSlots.universalTarget(i,prefs.getString(key,"")):prefs.getString(key,fallback);
            boolean navigation=DockSlots.NAV.equals(pkg);
            boolean vacant=universal && DockSlots.editable(i) && !navigation && !Universal.installed(this,pkg);
            String name=drawer?"應用程式":settings?"V9 設定":vacant?"新增捷徑":
                    navigation?"導航 ▴":universal?title(pkg):pkg.equals(fallback)?names[DockSlots.legacyIndex(i)]:title(pkg);
            FrameLayout slot=new FrameLayout(this);
            slot.setOnClickListener(v->{
                if(drawer){
                    if(appDrawer!=null)closeDrawer();
                    else apps("應用程式",this::launch);
                    return;
                }
                closeDrawer();
                if(navigation)selector(v);
                else if(settings)setup();
                else if(vacant)
                    editShortcut(key,null,()->dock(row));
                else if(pkg.equals(C4))toast("C4 尚未連接，長按可指定 App");
                else launch(pkg);
            });
            slot.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),
                    null,box(Color.WHITE,20)));
            // Center the icon and caption together while keeping the full slot tappable.
            TextView item=label(MUSIC.equals(pkg)?"YT Music":name,compact?13:15,TEXT);
            if(universal && drawer)slot.setOnLongClickListener(v->{setup();return true;});
            item.setContentDescription(name);
            item.setPadding(dp(2),0,dp(2),0);
            if(drawer)item.setTextColor(MINT);
            Drawable icon;
            if(vacant){
                icon=getDrawable(android.R.drawable.ic_input_add);
                icon.setTint(MUTED);
                icon.setBounds(0,0,dp(25),dp(25));
            }else if(navigation){
                setIcon(item,selected,compact?21:29);
                icon=item.getCompoundDrawables()[1];
                item.setContentDescription("切換導航，目前"+(selected.isEmpty()?"V9 桌面地圖":navName(selected)));
            }else if(drawer || C4.equals(pkg)){
                icon=new DockIcon(this,drawer);
            }else{
                try{
                    icon=settings?getApplicationInfo().loadIcon(getPackageManager()):getPackageManager().getApplicationIcon(pkg);
                    icon.setBounds(0,0,dp(29),dp(29));
                }catch(PackageManager.NameNotFoundException missing){
                    icon=getDrawable(android.R.drawable.ic_menu_help);
                    if(icon!=null)icon.setBounds(0,0,dp(29),dp(29));
                }
            }
            if(compact && icon!=null)icon.setBounds(0,0,dp(21),dp(21));
            item.setCompoundDrawables(null,icon,null,null);
            item.setCompoundDrawablePadding(dp(compact?3:6));
            slot.addView(item,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
            if(!drawer && !(universal && navigation))slot.setOnLongClickListener(v->{
                if(settings){launch("com.android.settings");return true;}
                if(universal)
                    editShortcut(key,vacant?null:name,()->dock(row));
                else if(navigation){
                    if(!AMAP.equals(selected))return false;
                    closeDrawer();
                    MapAssist.locate(this);
                }else apps("更換捷徑 · "+name,p->{prefs.edit().putString(key,p).apply();dock(row);});
                return true;
            });
            add(row,slot,1,3);
        }
    }
    void history(){
        if(data==null) return;
        StringBuilder s=new StringBuilder();
        for(int i=0;i<3;i++) {
            int id=110+i*2;
            s.append("紀錄 ").append(i+1).append("       ").append(Fuel.tenth(data[id]))
             .append(" km          ").append(Fuel.average(data,id+1)).append(" km/L\n\n");
        }
        new AlertDialog.Builder(this).setTitle("里程 A 油耗紀錄")
                .setMessage("目前     "+Fuel.tenth(data[102])+" km          "+Fuel.average(data,101)+" km/L\n\n"+s)
                .setPositiveButton("關閉",null).setNeutralButton("原車資訊",(d,w)->{
                    try{startActivity(new Intent(Intent.ACTION_MAIN).setClassName("com.syu.canbus",
                            "com.syu.carinfo.honda.HondaIndexActi"));}
                    catch(RuntimeException e){launch("com.syu.canbus");}
                }).show();
    }
    void divider(LinearLayout view,boolean vertical){
        View rule=new View(this);
        rule.setBackground(ruleColor(vertical?0xff97979b:0xff68686b));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(vertical?dp(1):-1,vertical?-1:dp(1));
        if(vertical && compact)p.setMargins(dp(8),dp(12),dp(6),dp(10));
        else if(vertical)p.setMargins(dp(18),dp(26),dp(13),dp(15));
        view.addView(rule,p);
    }
    TextView metric(LinearLayout parent,String key){
        divider(parent,false);
        View rule=parent.getChildAt(parent.getChildCount()-1);
        LinearLayout row=line(false);
        TextView caption=label(key,21,TEXT);
        caption.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        caption.setPadding(dp(4),0,0,0);
        add(row,caption,1.12f,0);
        TextView value=label("—",22,TEXT);
        value.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        add(row,value,1,0);
        add(parent,row,1,0);
        if(universal)metricRows.put(value,new View[]{rule,row});
        return value;
    }
    View economy(){
        FrameLayout card=new FrameLayout(this);
        card.setBackground(glass(LARGE_CORNER_DP,false));
        LinearLayout split=line(false);
        if(compact)split.setPadding(dp(13),dp(5),dp(10),dp(6));
        else split.setPadding(dp(28),dp(9),dp(15),dp(15));
        LinearLayout fuel=line(true);
        dashboard=fuel;
        instant=label("",22,TEXT);
        instant.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        showInstant(-1);
        add(fuel,instant,1,0);
        gauge=new Gauge(this);
        add(fuel,gauge,1.68f,2);
        average=metric(fuel,"本次平均");
        trip=metric(fuel,"里程 A 平均");
        range=metric(fuel,"預估續航");
        divider(fuel,false);
        fuel.setOnClickListener(v->history());

        notice=label("",25,Color.WHITE);
        notice.setMaxLines(4);
        notice.setPadding(dp(14),dp(8),dp(14),dp(8));
        notice.setBackground(box(0xff9f381d,22));
        notice.setVisibility(View.GONE);
        notice.setOnClickListener(v->launch(RADAR));

        FrameLayout stack=new FrameLayout(this);
        stack.addView(fuel);
        stack.addView(notice);
        add(split,stack,56,0);
        divider(split,true);
        fuelStack=stack;
        fuelRule=split.getChildAt(split.getChildCount()-1);
        vehicle=new VehiclePanel(this);
        add(split,vehicle,41,0);
        if(universal)fuelPanel(false);
        card.addView(split);
        return card;
    }
    String unit(String value,String unit){return value.equals("—")?value:value+" "+unit;}
    void setElectric(boolean active){
        if(electric==active)return;
        electric=active;
        refreshInstant();
    }
    private void refreshInstant(){
        float value=data==null?-1:Fuel.instant(data);
        gauge.show(electric?-1:value);
        showInstant(value<0?-1:data[98]);
    }
    private void showInstant(int raw){
        String caption="瞬間油耗 ";
        String reading=electric?"EV 純電":raw<0?"—":raw>21?"21+":Integer.toString(raw);
        String line=caption+reading+(electric?"":" km/L");
        if(line.contentEquals(instant.getText()))return;
        int start=caption.length(),end=start+reading.length();
        int color=electric?MINT:raw<0?MUTED:raw<10?0xff56efad:0xff71daff;
        SpannableString heading=new SpannableString(line);
        heading.setSpan(new ForegroundColorSpan(color),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        heading.setSpan(new RelativeSizeSpan(23f/22f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        instant.setText(heading);
    }
    void update(int[] d,String status){
        data=d;
        refreshInstant();
        average.setText(unit(Fuel.average(d,99),"km/L"));
        trip.setText(unit(Fuel.average(d,101),"km/L"));
        range.setText(unit(Fuel.range(d),"km"));
        if(universal)fuelPanel(notice.getVisibility()==View.VISIBLE);
    }
    private void fuelPanel(boolean alert){
        boolean fuel=Compatibility.fuelAvailable(data);
        int visible=fuel||alert?View.VISIBLE:View.GONE;
        fuelStack.setVisibility(visible);
        fuelRule.setVisibility(visible);
        vehicle.wide(visible==View.GONE);
        if(!fuel)return;
        int reading=Compatibility.usable(data,98)?View.VISIBLE:View.GONE;
        instant.setVisibility(reading);
        gauge.setVisibility(reading);
        for(Map.Entry<TextView,View[]> e:metricRows.entrySet()){
            TextView value=e.getKey();
            int field=value==average?99:value==trip?101:103;
            int show=Compatibility.usable(data,field)?View.VISIBLE:View.GONE;
            for(View v:e.getValue())v.setVisibility(show);
        }
    }
    void key(int code){
        if(controller!=null){
            MediaController.TransportControls transport=controller.getTransportControls();
            PlaybackState state=controller.getPlaybackState();
            if(state!=null){
                long actions=state.getActions();
                if(code==KeyEvent.KEYCODE_MEDIA_PREVIOUS && (actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0){
                    transport.skipToPrevious();return;
                }
                if(code==KeyEvent.KEYCODE_MEDIA_NEXT && (actions&PlaybackState.ACTION_SKIP_TO_NEXT)!=0){
                    transport.skipToNext();return;
                }
                if(code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){
                    if(state.getState()==PlaybackState.STATE_PLAYING && (actions&PlaybackState.ACTION_PAUSE)!=0){
                        transport.pause();return;
                    }
                    if(state.getState()==PlaybackState.STATE_PAUSED && (actions&PlaybackState.ACTION_PLAY)!=0){
                        transport.play();return;
                    }
                }
            }
        }
        AudioManager audio=getSystemService(AudioManager.class);
        for(int action:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP})
            audio.dispatchMediaKeyEvent(new KeyEvent(action,code));
    }
    void mediaSettings(){
        new AlertDialog.Builder(this).setTitle("神盾與音樂")
            .setItems(new String[]{"開啟神盾","開啟通知存取設定","音樂播放器"},(d,i)->{
                if(i==0) launch(RADAR);
                else if(i==1) {
                    try{startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
                    catch(RuntimeException e){toast("請至系統設定開啟通知存取");}
                } else launch("com.syu.media");
            }).show();
    }
    LinkedHashSet<String> navigationApps(){
        LinkedHashSet<String> choices=new LinkedHashSet<>(Arrays.asList(GOOGLE,AMAP));
        PackageManager pm=getPackageManager();
        Intent geo=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("geo:0,0"));
        for(ResolveInfo r:pm.queryIntentActivities(geo,0)){
            String pkg=r.activityInfo.packageName;
            if(!pkg.equals(getPackageName()) && pm.getLaunchIntentForPackage(pkg)!=null)choices.add(pkg);
        }
        String other=prefs.getString("other",null);
        if(other!=null)choices.add(other);
        return choices;
    }
    void chooseMap(String pkg){
        navigator.choose(pkg,null);
    }
    void rememberMap(String pkg){
        MapAssist.leave(this);
        selected=pkg;
        prefs.edit().putString("map",pkg).apply();
        if(search.editing() || search.previewing())search.clear();
        else loadMap();
    }
    void selector(View anchor) {
        closeDrawer();
        if(dockBar.getWidth()==0 || mapMenu!=null)return;
        // Keep the entire chooser within the dock, even when the C4 feed is available.
        LinearLayout list=line(false);
        list.setBackground(glass(31,true));
        int pad=dp(compact?2:6);
        list.setPadding(dp(7),pad,dp(7),pad);
        HorizontalScrollView scroll=new HorizontalScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(list,-2,-1);
        PopupWindow menu=new PopupWindow(scroll,dockBar.getWidth(),dockBar.getHeight(),true);
        mapMenu=menu;
        menu.setOnDismissListener(()->mapMenu=null);
        menu.setOutsideTouchable(true);
        menu.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinkedHashSet<String> choices=navigationApps();
        choices.removeIf(pkg->getPackageManager().getLaunchIntentForPackage(pkg)==null);
        boolean amap=AMAP.equals(selected);
        int width=Math.max(dp(compact?96:132),(dockBar.getWidth()-dp(14))/(choices.size()+(amap?4:3)));
        TextView close=button("‹  返回",17,menu::dismiss);
        close.setTextColor(MINT);
        list.addView(close,width,-1);
        if(amap){
            TextView locate=button("我的位置",17,()->{menu.dismiss();MapAssist.locate(this);});
            locate.setTextColor(MINT);
            list.addView(locate,width,-1);
        }
        choices.add("");
        for(String pkg:choices){
            FrameLayout cell=new FrameLayout(this);
            TextView item=label(pkg.isEmpty()?"V9 桌面地圖":navName(pkg),16,pkg.equals(selected)?MINT:TEXT);
            item.setCompoundDrawablePadding(dp(compact?2:6));
            setIcon(item,pkg,compact?20:29);
            cell.addView(item,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
            cell.setOnClickListener(v->{menu.dismiss();chooseMap(pkg);});
            list.addView(cell,width,-1);
        }
        list.addView(button("＋  其他導航",16,()->{menu.dismiss();addMap();}),width,-1);
        int[] pos=new int[2];
        dockBar.getLocationInWindow(pos);
        menu.showAtLocation(dockBar,Gravity.TOP|Gravity.LEFT,pos[0],pos[1]);
    }
    void addMap(){
        apps("選擇其他導航",p->{prefs.edit().putString("other",p).apply();chooseMap(p);});
    }
    void askGPS(){
        if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==0) {
            toast("GPS 跟車  ·  右下切換導航");
            return;
        }
        requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.ACCESS_FINE_LOCATION},1);
    }
    String navName(String pkg){
        return pkg.equals(GOOGLE)?"Google 地圖":pkg.equals(AMAP)?"高德地圖":title(pkg);
    }
    void loadMap(){
        mapAction.setContentDescription("切換導航");
        boolean external=!selected.isEmpty();
        if(dockBar!=null)dock(dockBar);
        reopen.setVisibility(external?View.VISIBLE:View.GONE);
        if(external){
            follow.pauseMap();
            reopen.setText("開啟 "+navName(selected));
            setIcon(reopen,selected,48);
        }else if(started)follow.resumeMap();
    }
    void mapButton(String text,int top,int change){
        TextView control=button(text,26,()->follow.changeZoom(change));
        control.setBackground(box(0xe4111214,22));
        int edge=dp(compact?44:54);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(edge,edge,Gravity.TOP|Gravity.RIGHT);
        p.rightMargin=dp(12);
        p.topMargin=dp(top);
        map.addView(control,p);
    }
    View navigation(){
        // The map app owns a rectangular window. Keep its whole touch surface
        // inside the rounded glass so that no controls need to be masked.
        FrameLayout card=new FrameLayout(this);
        card.setBackground(glass(LARGE_CORNER_DP,false));
        int inset=dp(compact?6:PANEL_GAP_DP);
        card.setPadding(inset,inset,inset,inset);
        map=new FrameLayout(this);
        card.addView(map,new FrameLayout.LayoutParams(-1,-1));
        map.setBackgroundColor(DEEP);
        follow=new FollowMap(this);
        follow.setOnClickListener(v->{
            if(search.editing())search.collapse();
            else if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=0)askGPS();
            else search.openSearch();
        });
        map.addView(follow,new FrameLayout.LayoutParams(-1,-1));
        mapAction=button("☰",25,()->{});
        mapAction.setOnClickListener(this::selector);
        mapAction.setBackground(box(0xe4111214,22));
        mapAction.setTextColor(TEXT);
        int edge=dp(compact?44:54);
        FrameLayout.LayoutParams expand=new FrameLayout.LayoutParams(edge,edge,Gravity.TOP|Gravity.RIGHT);
        expand.rightMargin=dp(12);
        expand.topMargin=dp(12);
        map.addView(mapAction,expand);
        mapButton("＋",compact?61:76,1);
        mapButton("−",compact?110:136,-1);
        TextView credit=label(" © OpenStreetMap contributors ",13,TEXT);
        credit.setBackgroundColor(0xee142135);
        credit.setOnClickListener(v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/copyright")));}
            catch(RuntimeException unavailable){toast("© OpenStreetMap contributors · ODbL");}
        });
        map.addView(credit,new FrameLayout.LayoutParams(-2,dp(28),Gravity.BOTTOM|Gravity.LEFT));
        TextView switcher=button("切換導航  ▾",16,()->{});
        switcher.setContentDescription("切換導航");
        GradientDrawable semi=box(0xeb101114,0);
        float radius=dp(52);
        semi.setCornerRadii(new float[]{0,0,0,0,radius,radius,radius,radius});
        switcher.setBackground(semi);
        switcher.setOnClickListener(this::selector);
        switcher.setOnLongClickListener(v->{addMap();return true;});
        FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(dp(100),dp(46),Gravity.BOTTOM|Gravity.RIGHT);
        pos.rightMargin=dp(85);
        pos.bottomMargin=0;
        if(!compact)map.addView(switcher,pos);
        search=new DestinationSearch(this);
        map.addView(search,new FrameLayout.LayoutParams(-1,-1));
        reopen=button("",21,()->chooseMap(selected));
        reopen.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4467ceff),
                new ColorDrawable(PANEL),null));
        reopen.setGravity(Gravity.CENTER);
        reopen.setCompoundDrawablePadding(dp(12));
        reopen.setOnLongClickListener(v->{selector(v);return true;});
        FrameLayout.LayoutParams fill=new FrameLayout.LayoutParams(-1,-1);
        map.addView(reopen,fill);
        return card;
    }
    void setIcon(TextView key,String pkg,int size){
        Drawable icon;
        try{icon=pkg.isEmpty()?getDrawable(android.R.drawable.ic_menu_compass):getPackageManager().getApplicationIcon(pkg);}
        catch(PackageManager.NameNotFoundException e){icon=getDrawable(android.R.drawable.ic_menu_compass);}
        icon.setBounds(0,0,dp(size),dp(size));
        key.setCompoundDrawables(null,icon,null,null);
    }
    LinearLayout tiles;
    final Weather weather=new Weather();
    final Tile[] selection=new Tile[4];
    final TextView[] values=new TextView[4];
    void updateTiles(){
        for(int i=0;i<4;i++){
            if(values[i]==null)continue;
            String value=selection[i].value(this);
            if(!value.contentEquals(values[i].getText()))values[i].setText(value);
        }
    }
    void weatherConsent(){
        new AlertDialog.Builder(this).setTitle("啟用當地天氣？")
            .setMessage("顯示天氣時，V9 會將 GPS 經緯度四捨五入到小數一位，透過網路送到 Open-Meteo 查詢天氣與氣溫。約每 15 分鐘更新，可長按天氣格停用。")
            .setPositiveButton("啟用",(d,w)->{
                prefs.edit().putBoolean("weatherAllowed",true).apply();
                if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=0)askGPS();
                updateTiles();
            }).setNegativeButton("取消",null).show();
    }
    void chooseTile(int index){
        String key="quickApp"+index, widget="widget"+index;
        LinearLayout grid=line(true);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("右側第 "+(index+1)+" 格")
                .setView(grid).setNegativeButton("取消",null);
        if(selection[index]==Tile.WEATHER && prefs.getBoolean("weatherAllowed",false))
            builder.setNeutralButton("停用天氣",(d,w)->{
                prefs.edit().putBoolean("weatherAllowed",false).apply();
                weather.reset();
                updateTiles();
            });
        AlertDialog dialog=builder.create();
        LinearLayout row=null;
        for(Tile option:Tile.values()){
            if(option.ordinal()%3==0){
                row=line(false);
                grid.addView(row,-1,dp(compact?48:62));
            }
            Button item=new Button(this);
            item.setAllCaps(false);
            item.setText((option==selection[index]?"✓ ":"")+option.title);
            item.setOnClickListener(v->{
                dialog.dismiss();
                if(option==Tile.APP){
                    apps("選擇 App",pkg->{
                        prefs.edit().putString(key,pkg).remove(widget).apply();
                        refreshTiles();
                    });
                }else{
                    prefs.edit().remove(key).putString(widget,option.name()).apply();
                    refreshTiles();
                }
            });
            add(row,item,1,1);
        }
        dialog.show();
    }
    void refreshTiles(){
        tiles.removeAllViews();
        for(int i=0;i<4;i++){
            final int index=i;
            String pkg=prefs.getString("quickApp"+i,"");
            Tile kind=Tile.DEFAULTS[i];
            for(Tile option:Tile.values())
                if(option!=Tile.APP && option.name().equals(prefs.getString("widget"+i,"")))kind=option;
            if(Universal.installed(this,pkg))kind=Tile.APP;
            selection[i]=kind;
            View tile;
            if(kind==Tile.APP){
                values[i]=null;
                String name=title(pkg);
                TextView icon=label(compact?"":name,15,TEXT);
                icon.setContentDescription(name);
                setIcon(icon,pkg,compact?24:32);
                icon.setCompoundDrawablePadding(dp(compact?0:6));
                icon.setOnClickListener(v->launch(pkg));
                tile=icon;
            }else{
                LinearLayout info=line(true);
                TextView caption=label(kind==Tile.WEATHER?"天氣 · Open-Meteo":kind.title,compact?12:16,MUTED);
                info.addView(caption,-1,dp(compact?16:24));
                values[i]=label("",compact?18:26,TEXT);
                info.addView(values[i],-1,dp(compact?22:38));
                info.setOnClickListener(v->{
                    Tile current=selection[index];
                    if(current==Tile.WEATHER && !prefs.getBoolean("weatherAllowed",false))weatherConsent();
                    else if((current==Tile.WEATHER || current==Tile.ALTITUDE || current==Tile.COURSE ||
                            current==Tile.DURATION || current==Tile.AVERAGE) &&
                            checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=0)askGPS();
                    else chooseTile(index);
                });
                tile=info;
            }
            tile.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),
                    glass(compact?14:22,false),null));
            tile.setOnLongClickListener(v->{chooseTile(index);return true;});
            add(tiles,tile,1,0);
            if(i<3)tiles.addView(new View(this),dp(compact?5:PANEL_GAP_DP),-1);
        }
        if(started)updateTiles();
    }
    View c4Panel(){
        if(universal){
            tiles=line(false);
            refreshTiles();
            return tiles;
        }
        FrameLayout panel=new FrameLayout(this);
        panel.setBackground(glass(26,false));
        panel.setContentDescription("C4 駕駛畫面預留區，尚未連線");
        TextView placeholder=label("駕駛畫面預留區",17,MUTED);
        DockIcon icon=new DockIcon(this,false);
        int size=dp(compact?24:36);
        icon.setBounds(0,0,size,size);
        if(compact)placeholder.setCompoundDrawables(icon,null,null,null);
        else placeholder.setCompoundDrawables(null,icon,null,null);
        placeholder.setCompoundDrawablePadding(dp(9));
        panel.addView(placeholder,new FrameLayout.LayoutParams(compact?-2:-1,-2,Gravity.CENTER));
        return panel;
    }
    View dashboardView(){
        selected=universal?Universal.initialMap(this):prefs.getString("map",GOOGLE);
        if(!selected.isEmpty() && getPackageManager().getLaunchIntentForPackage(selected)==null)selected="";
        navigator=new NavigationWindow(this);
        LinearLayout root=line(true);
        root.setBackgroundColor(style.background());
        int gap=dp(compact?5:PANEL_GAP_DP);
        if(compact)root.setPadding(dp(4),dp(3),dp(4),dp(4));
        else root.setPadding(dp(7),dp(7),dp(7),dp(9));
        LinearLayout body=line(false);
        add(body,navigation(),52.5f,0);
        rightPane=new FrameLayout(this);
        rightPane.setPadding(gap,0,0,0);
        instruments=line(true);
        add(instruments,economy(),66,0);
        instruments.addView(new View(this),-1,gap);
        if(compact)instruments.addView(c4Panel(),-1,dp(42));
        else add(instruments,c4Panel(),34,0);
        instruments.addView(new View(this),-1,gap);
        media=new MediaStrip(this);
        instruments.addView(media,-1,dp(compact?58:88));
        rightPane.addView(instruments,new FrameLayout.LayoutParams(-1,-1));
        add(body,rightPane,47.5f,0);
        add(root,body,85,0);
        root.addView(new View(this),-1,dp(compact?5:10));
        LinearLayout bar=line(false);
        dock(bar);
        if(compact)root.addView(bar,-1,dp(54));
        else add(root,bar,15,0);
        loadMap();
        return root;
    }
    private void migrateNavigationSlot(){
        if(!prefs.contains("slot0"))return;
        String oldApp=prefs.getString("slot0","");
        String target=DockSlots.moveTarget(oldApp,prefs.getAll());
        SharedPreferences.Editor edit=prefs.edit();
        if(target!=null)edit.putString(target,oldApp);
        // Keep the old preference as a backup when all nine slots are occupied.
        edit.putString("previousSlot0",oldApp).remove("slot0").apply();
    }

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        universal=Universal.ID.equals(getPackageName());
        compact=universal && getResources().getConfiguration().screenHeightDp<480;
        prefs=universal?Universal.prefs(this):getPreferences(0);
        if(universal){
            migrateNavigationSlot();
            if(prefs.contains("tryingWindow"))Universal.useExternal(this);
        }
        if(prefs.contains("skyLabel") || prefs.contains("automaticWeather")){
            prefs.edit().remove("automaticWeather").remove("skyLabel").remove("skyCity").remove("skyTime").apply();
        }

        style=Appearance.load(prefs.getString(Appearance.KEY,null));
        desktop=dashboardView();
        setContentView(desktop);
        prefs.registerOnSharedPreferenceChangeListener(styleChanges);
        car=new Car(this,this::update);
        local=new Local(this);
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        if(Intent.ACTION_MAIN.equals(intent.getAction())){
            closeDrawer();
            if(mapMenu!=null)mapMenu.dismiss();
            setIntent(intent);
            if(search.editing())search.collapse();
            if(search.previewing())search.clear();
            navigator.home();
        }
    }
    float down;
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getAction()==0) down=e.getY();
        if(appDrawer==null && e.getAction()==MotionEvent.ACTION_UP &&
                down>getWindow().getDecorView().getHeight()*.8f && down-e.getY()>dp(95)){
            apps("應用程式",this::launch);
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public void onBackPressed(){
        if(appDrawer!=null)closeDrawer();
        else if(search.editing())search.collapse();
        else if(search.previewing())search.clear();
        else if(universal)moveTaskToBack(true);
        else if(!selected.isEmpty())navigator.home();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grant){
        super.onRequestPermissionsResult(code,permissions,grant);
        if(code==1) local.start();
        if(code==2){
            if(universal && (grant.length==0 || grant[0]!=PackageManager.PERMISSION_GRANTED))
                prefs.edit().putBoolean("obdEnabled",false).apply();
            vehicle.start();
        }
    }
    @Override protected void onStart(){
        super.onStart();
        if(universal){
            if(!prefs.getBoolean("ready",false)){setup();return;}
            // A shortcut target may have been uninstalled while HOME was stopped.
            refreshTiles();
            dock(dockBar);
            String next=Universal.initialMap(this);
            if(!selected.equals(next)){
                selected=next;
                if(search.previewing())search.clear();
                loadMap();
            }
        }
        if(!universal || (prefs.getBoolean("fuel",false)&&Universal.fyt(this)))car.start();
        started=true;
        nextSessionCheck=0;
        tick.run();
        local.start();
        vehicle.start();
        if(selected.isEmpty())follow.resumeMap();
        navigator.home();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused && navigator!=null)navigator.focused();
    }
    @Override protected void onStop(){
        MapAssist.leave(this);
        closeDrawer();
        if(mapMenu!=null)mapMenu.dismiss();
        ui.removeCallbacks(tick);
        started=false;
        navigator.stop();
        disconnectMusic();
        vehicle.stop();
        local.stop();
        car.stop();
        search.stop();
        follow.pauseMap();
        super.onStop();
    }
    @Override public void dump(String prefix,java.io.FileDescriptor fd,java.io.PrintWriter out,String[] args){
        if(universal)out.println(prefix+"universal ready="+prefs.getBoolean("ready",false)+
            " freeform="+Universal.freeform(this)+" mode="+prefs.getInt("mode",0)+
            " fuelVisible="+(fuelStack.getVisibility()==View.VISIBLE)+" fyt="+Universal.fyt(this));
        if(follow!=null)out.println(prefix+follow.stats());
        if(media!=null)out.println(prefix+media.status()+" listener="+watching);
        out.println(prefix+"map="+selected+" split="+isInMultiWindowMode()+" "+navigator.status());
        out.println(prefix+"amapAssist="+MapAssist.status());
        if(appDrawer!=null){
            Rect bounds=new Rect();
            appDrawer.getGlobalVisibleRect(bounds);
            out.println(prefix+"drawer="+bounds.toShortString());
        }
        if(vehicle!=null)out.println(prefix+vehicle.status());
        if(instant!=null)out.println(prefix+"B版 "+instant.getText()+" 本次="+average.getText()+
                " 里程A="+trip.getText()+" 續航="+range.getText());
        super.dump(prefix,fd,out,args);
    }
    @Override protected void onDestroy(){
        prefs.unregisterOnSharedPreferenceChangeListener(styleChanges);
        search.close();
        follow.close();
        super.onDestroy();
    }
}
