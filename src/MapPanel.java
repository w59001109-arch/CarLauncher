package tw.hrv.v9;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.util.Arrays;
import java.util.LinkedHashSet;

import static tw.hrv.v9.Main.*;

/** Map surface, destination search and the navigation chooser shown over the dock. */
final class MapPanel extends FrameLayout {
    private final Main app;
    private final TextView reopen;
    private final DestinationSearch search;
    private PopupWindow mapMenu;
    private final FrameLayout map;
    final FollowMap follow;
    final NavigationWindow navigator;
    String selected;

    MapPanel(Main app) {
        super(app);
        this.app = app;
        selected = app.universal ? Universal.initialMap(app) : app.prefs.getString("map", GOOGLE);
        if (!Universal.installed(app, selected)) selected = "";
        navigator = new NavigationWindow(app, this);

        // The map app owns a rectangular window. Keep its whole touch surface
        // inside the rounded glass so that no controls need to be masked.
        setBackground(app.glass(LARGE_CORNER_DP, false));
        int inset = app.dp(app.compact ? 6 : PANEL_GAP_DP);
        setPadding(inset, inset, inset, inset);
        map = new FrameLayout(app);
        addView(map, new FrameLayout.LayoutParams(-1, -1));
        map.setBackgroundColor(DEEP);
        follow = new FollowMap(app);
        search = new DestinationSearch(app);
        follow.setOnClickListener(v -> {
            if (search.editing()) search.collapse();
            else if (app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != 0) app.askGPS();
            else search.openSearch();
        });
        map.addView(follow, new FrameLayout.LayoutParams(-1, -1));
        addMapControls();
        addAttribution();
        if (!app.compact) addSwitcher();
        map.addView(search, new FrameLayout.LayoutParams(-1, -1));
        reopen = app.button("", 21, () -> chooseMap(selected));
        reopen.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4467ceff),
                new ColorDrawable(PANEL), null));
        reopen.setGravity(Gravity.CENTER);
        reopen.setCompoundDrawablePadding(app.dp(12));
        reopen.setOnLongClickListener(v -> { showSelector(); return true; });
        FrameLayout.LayoutParams fill = new FrameLayout.LayoutParams(-1, -1);
        map.addView(reopen, fill);
    }

    private void addMapControls() {
        TextView mapAction = app.button("☰", 25, this::showSelector);
        mapAction.setContentDescription("切換導航");
        mapAction.setBackground(app.box(0xe4111214, 22));
        mapAction.setTextColor(TEXT);
        int edge = app.dp(app.compact ? 44 : 54);
        FrameLayout.LayoutParams expand = new FrameLayout.LayoutParams(edge, edge, Gravity.TOP | Gravity.RIGHT);
        expand.rightMargin = app.dp(12);
        expand.topMargin = app.dp(12);
        map.addView(mapAction, expand);
        mapButton("＋", app.compact ? 61 : 76, 1);
        mapButton("−", app.compact ? 110 : 136, -1);
    }

    private void addAttribution() {
        TextView credit = app.label(" © OpenStreetMap contributors ", 13, TEXT);
        credit.setBackgroundColor(0xee142135);
        credit.setOnClickListener(v -> {
            try {
                android.net.Uri uri = android.net.Uri.parse("https://www.openstreetmap.org/copyright");
                app.startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (RuntimeException unavailable) {
                app.toast("© OpenStreetMap contributors · ODbL");
            }
        });
        map.addView(credit, new FrameLayout.LayoutParams(-2, app.dp(28), Gravity.BOTTOM | Gravity.LEFT));
    }

    private void addSwitcher() {
        TextView switcher = app.button("切換導航  ▾", 16, this::showSelector);
        switcher.setContentDescription("切換導航");
        GradientDrawable semi = app.box(0xeb101114, 0);
        float radius = app.dp(52);
        semi.setCornerRadii(new float[]{ 0, 0, 0, 0, radius, radius, radius, radius });
        switcher.setBackground(semi);
        switcher.setOnLongClickListener(v -> { addMap(); return true; });
        FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(app.dp(100), app.dp(46), Gravity.BOTTOM | Gravity.RIGHT);
        pos.rightMargin = app.dp(85);
        pos.bottomMargin = 0;
        map.addView(switcher, pos);
    }

    // NavigationWindow and MapAssist must use the same inset screen coordinates.
    Rect screenBounds() {
        int[] pos = new int[2];
        map.getLocationOnScreen(pos);
        return new Rect(pos[0], pos[1], pos[0] + map.getWidth(), pos[1] + map.getHeight());
    }

    boolean onDefaultDisplay() {
        return map.isShown() && map.getDisplay() != null
                && map.getDisplay().getDisplayId() == android.view.Display.DEFAULT_DISPLAY;
    }

    void reloadSelection() {
        String next = Universal.initialMap(app);
        if (!selected.equals(next)) {
            selected = next;
            if (search.previewing()) search.clear();
            else loadMap();
        } else {
            app.dock.refresh();
        }
    }

    void start() {
        if (selected.isEmpty()) follow.resumeMap();
        navigator.home();
    }

    void check() {
        if (selected.isEmpty()) follow.check();
    }

    void stop() {
        navigator.stop();
        search.stop();
        follow.pauseMap();
    }

    void close() {
        search.close();
        follow.close();
    }

    void home() {
        if (search.editing()) search.collapse();
        if (search.previewing()) search.clear();
        navigator.home();
    }

    boolean back() {
        if (search.editing()) search.collapse();
        else if (search.previewing()) search.clear();
        else return false;
        return true;
    }

    boolean selectorOpen() {
        return mapMenu != null;
    }

    void dismissSelector() {
        if (mapMenu != null) mapMenu.dismiss();
    }

    LinkedHashSet<String> navigationApps() {
        LinkedHashSet<String> choices = new LinkedHashSet<>(Arrays.asList(GOOGLE, AMAP));
        PackageManager pm = app.getPackageManager();
        Intent geo = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0"));
        for (ResolveInfo r : pm.queryIntentActivities(geo, 0)) {
            String pkg = r.activityInfo.packageName;
            if (!pkg.equals(app.getPackageName()) && pm.getLaunchIntentForPackage(pkg) != null) choices.add(pkg);
        }
        String other = app.prefs.getString("other", null);
        if (other != null) choices.add(other);
        return choices;
    }

    void chooseMap(String pkg) {
        navigator.choose(pkg, null);
    }

    void rememberMap(String pkg) {
        MapAssist.leave(app);
        selected = pkg;
        app.prefs.edit().putString("map", pkg).apply();
        if (search.editing() || search.previewing()) search.clear();
        else loadMap();
    }

    void showSelector() {
        app.drawer.close();
        LinearLayout dockBar = app.dock.row;
        if (dockBar.getWidth() == 0 || mapMenu != null) return;
        // Keep the entire chooser within the dock, even when the C4 feed is available.
        LinearLayout list = app.line(false);
        list.setBackground(app.glass(31, true));
        int pad = app.dp(app.compact ? 2 : 6);
        list.setPadding(app.dp(7), pad, app.dp(7), pad);
        HorizontalScrollView scroll = new HorizontalScrollView(app);
        scroll.setFillViewport(true);
        scroll.addView(list, -2, -1);
        PopupWindow menu = new PopupWindow(scroll, dockBar.getWidth(), dockBar.getHeight(), true);
        mapMenu = menu;
        menu.setOnDismissListener(() -> mapMenu = null);
        menu.setOutsideTouchable(true);
        menu.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        LinkedHashSet<String> choices = navigationApps();
        choices.removeIf(pkg -> app.getPackageManager().getLaunchIntentForPackage(pkg) == null);
        boolean amap = AMAP.equals(selected);
        int width = Math.max(app.dp(app.compact ? 96 : 132), (dockBar.getWidth()-app.dp(14))/(choices.size() + (amap ? 4 : 3)));
        TextView close = app.button("‹  返回", 17, menu::dismiss);
        close.setTextColor(MINT);
        list.addView(close, width, -1);
        if (amap) {
            TextView locate = app.button("我的位置", 17, () -> { menu.dismiss(); MapAssist.locate(app); });
            locate.setTextColor(MINT);
            list.addView(locate, width, -1);
        }
        choices.add("");
        for (String pkg : choices) {
            FrameLayout cell = new FrameLayout(app);
            TextView item = app.label(pkg.isEmpty() ? "V9 桌面地圖" : navName(pkg), 16, pkg.equals(selected) ? MINT : TEXT);
            item.setCompoundDrawablePadding(app.dp(app.compact ? 2 : 6));
            app.setIcon(item, pkg, app.compact ? 20 : 29);
            cell.addView(item, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
            cell.setOnClickListener(v -> { menu.dismiss(); chooseMap(pkg); });
            list.addView(cell, width, -1);
        }
        list.addView(app.button("＋  其他導航", 16, () -> { menu.dismiss(); addMap(); }), width, -1);
        int[] pos = new int[2];
        dockBar.getLocationInWindow(pos);
        menu.showAtLocation(dockBar, Gravity.TOP | Gravity.LEFT, pos[0], pos[1]);
    }

    private void addMap() {
        app.drawer.show("選擇其他導航", p -> { app.prefs.edit().putString("other", p).apply(); chooseMap(p); });
    }

    String navName(String pkg) {
        return pkg.equals(GOOGLE) ? "Google 地圖" : pkg.equals(AMAP) ? "高德地圖" : app.title(pkg);
    }

    void loadMap() {
        boolean external = !selected.isEmpty();
        app.dock.refresh();
        reopen.setVisibility(external ? View.VISIBLE : View.GONE);
        if (external) {
            follow.pauseMap();
            reopen.setText("開啟 " + navName(selected));
            app.setIcon(reopen, selected, 48);
        } else if (app.started) follow.resumeMap();
    }

    private void mapButton(String text, int top, int change) {
        TextView control = app.button(text, 26, () -> follow.changeZoom(change));
        control.setBackground(app.box(0xe4111214, 22));
        int edge = app.dp(app.compact ? 44 : 54);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(edge, edge, Gravity.TOP | Gravity.RIGHT);
        p.rightMargin = app.dp(12);
        p.topMargin = app.dp(top);
        map.addView(control, p);
    }
}
