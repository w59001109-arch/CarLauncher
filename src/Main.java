package tw.hrv.v9;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Map;
import java.util.WeakHashMap;

/** Owns the home activity lifecycle, shared styles and dashboard layout. */
public class Main extends Activity {
    static final int BG = 0xff020203, PANEL = 0xff151519, DEEP = 0xff151e29, TEXT = 0xfffbfbfb,
            MUTED = 0xffc9cacf, MINT = 0xff54e4a3, BLUE = 0xff86d6ff;
    static final String GOOGLE = "com.google.android.apps.maps", AMAP = "com.autonavi.minimap",
            MUSIC = "com.google.android.apps.youtube.music", RADAR = "tw.com.ainvest.outpack";
    static final int LARGE_CORNER_DP = 31, PANEL_GAP_DP = 11;

    final Handler ui = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    boolean universal, compact, started;
    MapPanel maps;
    AppDrawer drawer;
    ShortcutDock dock;
    FuelPanel fuel;
    VehiclePanel vehicle;
    Local local;
    private MusicSessions music;
    private TilePanel tiles;
    private Car car;
    private float down;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime();
            maps.check();
            vehicle.check(now);
            music.check(now);
            local.check(now);
            if (universal) tiles.update();
            fuel.checkAlerts(now);
            ui.postDelayed(this, 500);
        }
    };

    Appearance style;
    private View desktop;
    private final WeakHashMap<Glass, Boolean> surfaces = new WeakHashMap<>();
    private final WeakHashMap<TextView, Integer> labels = new WeakHashMap<>();
    private final WeakHashMap<GradientDrawable, Integer> rules = new WeakHashMap<>();
    Glass glass(int corner, boolean strip) {
        Glass g = new Glass(dp(corner), strip, style);
        surfaces.put(g, true);
        return g;
    }

    GradientDrawable ruleColor(int old) {
        GradientDrawable line = box(style.divider(old), 0);
        rules.put(line, old);
        return line;
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener styleChanges = (p, key) -> {
        if (!Appearance.KEY.equals(key) || desktop == null) return;
        Appearance previous = style;
        style = Appearance.load(p.getString(key, null));
        for (Map.Entry<TextView, Integer> entry : labels.entrySet()) {
            TextView t = entry.getKey();
            int original = entry.getValue();
            if (t.getCurrentTextColor() == previous.text(original)) t.setTextColor(style.text(original));
        }
        desktop.setBackgroundColor(style.background());
        for (Glass g : surfaces.keySet()) g.apply(style);
        for (Map.Entry<GradientDrawable, Integer> e : rules.entrySet())
            e.getKey().setColor(style.divider(e.getValue()));
        repaintStyle(desktop);
    };
    private void repaintStyle(View v) {
        if (v instanceof EnergyMeter || v instanceof MediaStrip) v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) repaintStyle(group.getChildAt(i));
        }
    }

    int dp(int x) { return Math.round(x*getResources().getDisplayMetrics().density); }
    GradientDrawable box(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    LinearLayout line(boolean vertical) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER);
        return layout;
    }

    void add(LinearLayout parent, View child, float weight, int margin) {
        boolean vertical = parent.getOrientation() == LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(vertical ? -1 : 0, vertical ? 0 : -1, weight);
        p.setMargins(dp(margin), dp(margin), dp(margin), dp(margin));
        parent.addView(child, p);
    }

    TextView label(String title, int size, int color) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setGravity(Gravity.CENTER);
        if (color == TEXT || color == MUTED || color == 0xffe3e0df) labels.put(t, color);
        t.setTextColor(style.text(color));
        t.setTextSize(size);
        t.setIncludeFontPadding(false);
        if (size >= 16 || (compact && size >= 12)) {
            int minimum = compact ? 11 : Math.max(12, size * 7 / 10);
            t.setAutoSizeTextTypeUniformWithConfiguration(minimum, size, 1, android.util.TypedValue.COMPLEX_UNIT_DIP);
        }
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    TextView button(String title, int size, Runnable action) {
        TextView b = label(title, size, TEXT);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4467ceff), box(PANEL, 16), null));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void launch(String pkg) {
        if (universal && "com.android.settings".equals(pkg)) {
            try { startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); }
            catch (RuntimeException e) { toast("車機未提供系統設定"); }
            return;
        }
        if (maps.navigationApps().contains(pkg)) {
            maps.chooseMap(pkg);
            return;
        }
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent == null) { toast("找不到應用程式，長按可更換"); return; }
        try { startActivity(intent); } catch (RuntimeException e) { toast("無法開啟應用程式"); }
    }

    String title(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return pkg; }
    }

    void setup() {
        if (!universal) return;
        drawer.close();
        MapAssist.leave(this);
        maps.navigator.leavingForSetup();
        startActivity(new Intent(this, SetupActivity.class));
    }

    View divider(LinearLayout view, boolean vertical) {
        View rule = new View(this);
        rule.setBackground(ruleColor(vertical ? 0xff97979b : 0xff68686b));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(vertical ? dp(1) : -1, vertical ? -1 : dp(1));
        if (vertical && compact) p.setMargins(dp(8), dp(12), dp(6), dp(10));
        else if (vertical) p.setMargins(dp(18), dp(26), dp(13), dp(15));
        view.addView(rule, p);
        return rule;
    }

    void askGPS() {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == 0) {
            toast("GPS 跟車  ·  右下切換導航");
            return;
        }
        requestPermissions(new String[]{ android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.ACCESS_FINE_LOCATION }, 1);
    }

    void setIcon(TextView key, String pkg, int size) {
        Drawable icon;
        try {
            icon = pkg.isEmpty() ? getDrawable(android.R.drawable.ic_menu_compass)
                    : getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            icon = getDrawable(android.R.drawable.ic_menu_compass);
        }
        icon.setBounds(0, 0, dp(size), dp(size));
        key.setCompoundDrawables(null, icon, null, null);
    }

    private View dashboardView() {
        LinearLayout root = line(true);
        root.setBackgroundColor(style.background());
        int gap = dp(compact ? 5 : PANEL_GAP_DP);
        if (compact) root.setPadding(dp(4), dp(3), dp(4), dp(4));
        else root.setPadding(dp(7), dp(7), dp(7), dp(9));
        LinearLayout body = line(false);
        maps = new MapPanel(this);
        add(body, maps, 52.5f, 0);

        FrameLayout rightPane = new FrameLayout(this);
        rightPane.setPadding(gap, 0, 0, 0);
        LinearLayout instruments = line(true);
        drawer = new AppDrawer(this, rightPane, instruments);
        vehicle = new VehiclePanel(this);
        fuel = new FuelPanel(this, vehicle);
        add(instruments, fuel, 66, 0);
        instruments.addView(new View(this), -1, gap);
        tiles = new TilePanel(this);
        if (compact) instruments.addView(tiles.view(), -1, dp(42));
        else add(instruments, tiles.view(), 34, 0);
        instruments.addView(new View(this), -1, gap);
        music = new MusicSessions(this);
        instruments.addView(music.strip, -1, dp(compact ? 58 : 88));
        rightPane.addView(instruments, new FrameLayout.LayoutParams(-1, -1));
        add(body, rightPane, 47.5f, 0);
        add(root, body, 85, 0);
        root.addView(new View(this), -1, dp(compact ? 5 : 10));

        dock = new ShortcutDock(this);
        if (compact) root.addView(dock.row, -1, dp(54));
        else add(root, dock.row, 15, 0);
        maps.loadMap();
        return root;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        universal = Universal.ID.equals(getPackageName());
        compact = universal && getResources().getConfiguration().screenHeightDp < 480;
        prefs = universal ? Universal.prefs(this) : getPreferences(0);
        if (universal) {
            ShortcutDock.migrateNavigationSlot(prefs);
            if (prefs.contains("tryingWindow")) Universal.useExternal(this);
        }
        if (prefs.contains("skyLabel") || prefs.contains("automaticWeather")) {
            prefs.edit().remove("automaticWeather").remove("skyLabel").remove("skyCity").remove("skyTime").apply();
        }

        style = Appearance.load(prefs.getString(Appearance.KEY, null));
        desktop = dashboardView();
        setContentView(desktop);
        prefs.registerOnSharedPreferenceChangeListener(styleChanges);
        car = new Car(this, fuel);
        local = new Local(this);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_MAIN.equals(intent.getAction())) {
            drawer.close();
            maps.dismissSelector();
            setIntent(intent);
            maps.home();
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) down = e.getY();
        if (!drawer.isOpen() && e.getAction() == MotionEvent.ACTION_UP &&
                down > getWindow().getDecorView().getHeight() * .8f && down - e.getY() > dp(95)) {
            drawer.showApps();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override public void onBackPressed() {
        if (drawer.isOpen()) {
            drawer.close();
            return;
        }
        if (maps.back()) return;
        if (universal) moveTaskToBack(true);
        else if (!maps.selected.isEmpty()) maps.navigator.home();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grant) {
        super.onRequestPermissionsResult(code, permissions, grant);
        if (code == 1) local.start();
        if (code == ObdDevices.REQUEST) vehicle.permissionResult();
    }

    @Override protected void onStart() {
        super.onStart();
        if (universal) {
            if (!prefs.getBoolean("ready", false)) {
                setup();
                return;
            }
            // A shortcut target may have been uninstalled while HOME was stopped.
            tiles.refresh();
            maps.reloadSelection();
        }
        if (!universal || (prefs.getBoolean("fuel", false) && Universal.fyt(this))) car.start();
        started = true;
        tick.run();
        local.start();
        vehicle.start();
        maps.start();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && maps != null) maps.navigator.focused();
    }

    @Override protected void onStop() {
        MapAssist.leave(this);
        drawer.close();
        maps.dismissSelector();
        ui.removeCallbacks(tick);
        started = false;
        maps.stop();
        music.stop();
        vehicle.stop();
        local.stop();
        car.stop();
        super.onStop();
    }

    @Override public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter out, String[] args) {
        if (universal) out.println(prefix + "universal ready=" + prefs.getBoolean("ready", false) +
            " freeform=" + Universal.freeform(this) + " mode=" + prefs.getInt("mode", 0) +
            " fuelVisible=" + fuel.visible() + " fyt=" + Universal.fyt(this));
        out.println(prefix + maps.follow.stats());
        out.println(prefix + music.status());
        out.println(prefix + "map=" + maps.selected + " split=" + isInMultiWindowMode() + " " + maps.navigator.status());
        out.println(prefix + "amapAssist=" + MapAssist.status());
        if (drawer.isOpen()) out.println(prefix + "drawer=" + drawer.bounds());
        out.println(prefix + vehicle.status());
        out.println(prefix + fuel.status());
        super.dump(prefix, fd, out, args);
    }

    @Override protected void onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(styleChanges);
        maps.close();
        super.onDestroy();
    }
}
