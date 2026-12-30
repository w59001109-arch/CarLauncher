package tw.hrv.v9;

import android.Manifest;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import static tw.hrv.v9.Main.*;

/** Right-hand widgets and their app shortcuts. Weather data stays opt-in. */
final class TilePanel {
    private final Main app;
    private final LinearLayout tiles;
    private final Weather weather = new Weather();
    private final Tile[] selection = new Tile[Tile.COUNT];
    private final TextView[] values = new TextView[Tile.COUNT];

    TilePanel(Main app) {
        this.app = app;
        tiles = app.line(false);
    }

    View view() {
        if (!app.universal) return placeholder();
        refresh();
        return tiles;
    }

    private View placeholder() {
        FrameLayout panel = new FrameLayout(app);
        panel.setBackground(app.glass(26, false));
        panel.setContentDescription("C4 駕駛畫面預留區，尚未連線");
        TextView placeholder = app.label("駕駛畫面預留區", 17, MUTED);
        DockIcon icon = new DockIcon(app, false);
        int size = app.dp(app.compact ? 24 : 36);
        icon.setBounds(0, 0, size, size);
        if (app.compact) placeholder.setCompoundDrawables(icon, null, null, null);
        else placeholder.setCompoundDrawables(null, icon, null, null);
        placeholder.setCompoundDrawablePadding(app.dp(9));
        panel.addView(placeholder, new FrameLayout.LayoutParams(app.compact ? -2 : -1, -2, Gravity.CENTER));
        return panel;
    }

    void refresh() {
        tiles.removeAllViews();
        for (int i = 0; i < selection.length; i++) {
            if (i > 0) tiles.addView(new View(app), app.dp(app.compact ? 5 : PANEL_GAP_DP), -1);
            app.add(tiles, buildTile(i), 1, 0);
        }
        if (app.started) update();
    }

    private View buildTile(int index) {
        String pkg = app.prefs.getString("quickApp" + index, "");
        String widget = app.prefs.getString("widget" + index, "");
        Tile kind = Tile.resolve(index, widget, Universal.installed(app, pkg));
        selection[index] = kind;
        View tile;
        if (kind == Tile.APP) {
            values[index] = null;
            tile = shortcut(pkg);
        } else {
            tile = reading(index, kind);
        }
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44ffffff),
                app.glass(app.compact ? 14 : 22, false), null));
        tile.setOnLongClickListener(v -> {
            chooseTile(index);
            return true;
        });
        return tile;
    }

    private View shortcut(String pkg) {
        String name = app.title(pkg);
        TextView icon = app.label(app.compact ? "" : name, 15, TEXT);
        icon.setContentDescription(name);
        app.setIcon(icon, pkg, app.compact ? 24 : 32);
        icon.setCompoundDrawablePadding(app.dp(app.compact ? 0 : 6));
        icon.setOnClickListener(v -> app.launch(pkg));
        return icon;
    }

    private View reading(int index, Tile kind) {
        LinearLayout info = app.line(true);
        String title = kind == Tile.WEATHER ? "天氣 · Open-Meteo" : kind.title;
        TextView caption = app.label(title, app.compact ? 12 : 16, MUTED);
        info.addView(caption, -1, app.dp(app.compact ? 16 : 24));
        values[index] = app.label("", app.compact ? 18 : 26, TEXT);
        info.addView(values[index], -1, app.dp(app.compact ? 22 : 38));
        info.setOnClickListener(v -> {
            if (kind == Tile.WEATHER && !app.prefs.getBoolean("weatherAllowed", false)) {
                weatherConsent();
            } else if (kind.needsLocation() && app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != 0) {
                app.askGPS();
            } else {
                chooseTile(index);
            }
        });
        return info;
    }

    void update() {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == null) continue;
            String value = value(selection[i]);
            if (!value.contentEquals(values[i].getText())) values[i].setText(value);
        }
    }

    private void weatherConsent() {
        new AlertDialog.Builder(app).setTitle("啟用當地天氣？")
            .setMessage("顯示天氣時，V9 會將 GPS 經緯度四捨五入到小數一位，透過網路送到 Open-Meteo 查詢天氣與氣溫。約每 15 分鐘更新，可長按天氣格停用。")
            .setPositiveButton("啟用", (d, w) -> {
                app.prefs.edit().putBoolean("weatherAllowed", true).apply();
                if (app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != 0) app.askGPS();
                update();
            }).setNegativeButton("取消", null).show();
    }

    private void chooseTile(int index) {
        String key = "quickApp" + index, widget = "widget" + index;
        LinearLayout grid = app.line(true);
        AlertDialog.Builder builder = new AlertDialog.Builder(app).setTitle("右側第 " + (index + 1) + " 格")
                .setView(grid).setNegativeButton("取消", null);
        if (selection[index] == Tile.WEATHER && app.prefs.getBoolean("weatherAllowed", false))
            builder.setNeutralButton("停用天氣", (d, w) -> {
                app.prefs.edit().putBoolean("weatherAllowed", false).apply();
                weather.reset();
                update();
            });
        AlertDialog dialog = builder.create();
        LinearLayout row = null;
        for (Tile option : Tile.values()) {
            if (option.ordinal()%3 == 0) {
                row = app.line(false);
                grid.addView(row, -1, app.dp(app.compact ? 48 : 62));
            }
            Button item = new Button(app);
            item.setAllCaps(false);
            item.setText((option == selection[index] ? "✓ " : "") + option.title);
            item.setOnClickListener(v -> {
                dialog.dismiss();
                if (option == Tile.APP) {
                    app.drawer.show("選擇 App", pkg -> {
                        app.prefs.edit().putString(key, pkg).remove(widget).apply();
                        refresh();
                    });
                } else {
                    app.prefs.edit().remove(key).putString(widget, option.name()).apply();
                    refresh();
                }
            });
            app.add(row, item, 1, 1);
        }
        dialog.show();
    }

    private String value(Tile kind) {
        Location fix = app.local.recent();
        switch (kind) {
            case CLOCK: return DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
            case DATE: return DateFormat.format("MM/dd EEE", System.currentTimeMillis()).toString();
            case WEATHER: return app.prefs.getBoolean("weatherAllowed", false) ?
                    weather.current(app, fix) : "點選啟用";
            case ALTITUDE: return fix != null && fix.hasAltitude() ? Math.round(fix.getAltitude()) + " m" : "等待定位";
            case COURSE:
                if (fix == null) return "等待定位";
                boolean moving = fix.hasBearing() && fix.hasSpeed() && fix.getSpeed() >= .8f;
                return moving ? TripStats.heading(fix.getBearing()) : "等待行駛";
            case DURATION: return app.local.trip.duration();
            case AVERAGE: return app.local.trip.average();
            case VOLTAGE: return app.vehicle.voltage();
            case WATER: return app.vehicle.coolant();
            default: return "";
        }
    }
}
