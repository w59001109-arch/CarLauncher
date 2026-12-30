package tw.hrv.v9;

import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import static tw.hrv.v9.Main.*;

/** Builds the bottom row. DockSlots owns the preference keys and fixed positions. */
final class ShortcutDock {
    private static final String C4 = "hrv:c4";
    private static final String[] DEFAULTS = {"com.google.android.youtube", MUSIC,
            "com.syu.fourcamera2", C4, "com.syu.eq", "com.android.settings"};
    private static final String[] NAMES = {"YouTube", "YouTube Music", "360 環景", "C4", "DSP", "設定"};

    private final Main app;
    final LinearLayout row;

    ShortcutDock(Main app) {
        this.app = app;
        row = app.line(false);
        row.setBackground(app.glass(LARGE_CORNER_DP, true));
        row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        GradientDrawable rule = app.ruleColor(0xff77777a);
        rule.setSize(app.dp(1), app.dp(1));
        row.setDividerDrawable(rule);
        row.setDividerPadding(app.dp(16));
    }

    static void migrateNavigationSlot(SharedPreferences prefs) {
        if (!prefs.contains("slot0")) return;
        String oldApp = prefs.getString("slot0", "");
        String target = DockSlots.moveTarget(oldApp, prefs.getAll());
        SharedPreferences.Editor edit = prefs.edit();
        if (target != null) edit.putString(target, oldApp);
        // Keep the old preference as a backup when all nine slots are occupied.
        edit.putString("previousSlot0", oldApp).remove("slot0").apply();
    }

    void refresh() {
        row.removeAllViews();
        for (int i = 0; i < DockSlots.COUNT; i++) {
            app.add(row, new Slot(i).view(), 1, 3);
        }
    }

    private void edit(String key, String name) {
        String heading = name == null ? "新增捷徑" : "更換捷徑 · " + name;
        app.drawer.show(heading, pkg -> {
            app.prefs.edit().putString(key, pkg == null ? "" : pkg).apply();
            refresh();
        }, app.universal && name != null);
    }

    private final class Slot {
        private final boolean drawer, settings, navigation, vacant;
        private final String key, pkg, name;

        Slot(int index) {
            drawer = index == 0;
            settings = app.universal && index == DockSlots.COUNT - 1;
            key = DockSlots.key(index);
            String fallback = DockSlots.vehicleDefault(index, DEFAULTS);
            pkg = app.universal ? DockSlots.universalTarget(index, app.prefs.getString(key, ""))
                    : app.prefs.getString(key, fallback);
            navigation = DockSlots.NAV.equals(pkg);
            vacant = app.universal && DockSlots.editable(index) && !navigation && !Universal.installed(app, pkg);
            if (drawer) name = "應用程式";
            else if (settings) name = "V9 設定";
            else if (vacant) name = "新增捷徑";
            else if (navigation) name = "導航 ▴";
            else if (!app.universal && pkg.equals(fallback)) name = NAMES[DockSlots.legacyIndex(index)];
            else name = app.title(pkg);
        }

        private void tap(View view) {
            if (drawer) {
                if (app.drawer.isOpen()) app.drawer.close();
                else app.drawer.showApps();
                return;
            }
            app.drawer.close();
            if (navigation) app.maps.showSelector();
            else if (settings) app.setup();
            else if (vacant) edit(key, null);
            else if (C4.equals(pkg)) app.toast("C4 尚未連接，長按可指定 App");
            else app.launch(pkg);
        }

        private boolean hold(View view) {
            if (drawer) app.setup();
            else if (settings) app.launch("com.android.settings");
            else if (navigation) {
                if (!AMAP.equals(app.maps.selected)) return false;
                app.drawer.close();
                MapAssist.locate(app);
            } else edit(key, vacant ? null : name);
            return true;
        }

        private Drawable icon(TextView item) {
            if (vacant) {
                Drawable plus = app.getDrawable(android.R.drawable.ic_input_add);
                plus.setTint(MUTED);
                plus.setBounds(0, 0, app.dp(25), app.dp(25));
                return plus;
            }
            if (navigation) {
                String selected = app.maps.selected;
                app.setIcon(item, selected, app.compact ? 21 : 29);
                item.setContentDescription("切換導航，目前" +
                        (selected.isEmpty() ? "V9 桌面地圖" : app.maps.navName(selected)));
                return item.getCompoundDrawables()[1];
            }
            if (drawer || C4.equals(pkg)) return new DockIcon(app, drawer);
            PackageManager pm = app.getPackageManager();
            Drawable icon;
            try {
                icon = settings ? app.getApplicationInfo().loadIcon(pm) : pm.getApplicationIcon(pkg);
            } catch (PackageManager.NameNotFoundException missing) {
                icon = app.getDrawable(android.R.drawable.ic_menu_help);
            }
            if (icon != null) icon.setBounds(0, 0, app.dp(29), app.dp(29));
            return icon;
        }

        View view() {
            FrameLayout slot = new FrameLayout(app);
            slot.setOnClickListener(this::tap);
            if (drawer ? app.universal : !(app.universal && navigation)) {
                slot.setOnLongClickListener(this::hold);
            }
            slot.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44ffffff),
                    null, app.box(Color.WHITE, 20)));
            TextView item = app.label(MUSIC.equals(pkg) ? "YT Music" : name, app.compact ? 13 : 15, TEXT);
            item.setContentDescription(name);
            item.setPadding(app.dp(2), 0, app.dp(2), 0);
            if (drawer) item.setTextColor(MINT);
            Drawable icon = icon(item);
            if (app.compact && icon != null) icon.setBounds(0, 0, app.dp(21), app.dp(21));
            item.setCompoundDrawables(null, icon, null, null);
            item.setCompoundDrawablePadding(app.dp(app.compact ? 3 : 6));
            slot.addView(item, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
            return slot;
        }
    }
}
