package tw.hrv.v9;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.List;

import static tw.hrv.v9.Main.*;

/** The launcher and all shortcut pickers share one overlay in the right column. */
final class AppDrawer {
    interface Pick { void choose(String pkg); }

    private final Main app;
    private final FrameLayout rightPane;
    private final LinearLayout instruments;
    private LinearLayout overlay;

    AppDrawer(Main app, FrameLayout rightPane, LinearLayout instruments) {
        this.app = app;
        this.rightPane = rightPane;
        this.instruments = instruments;
    }

    boolean isOpen() {
        return overlay != null;
    }

    String bounds() {
        Rect bounds = new Rect();
        overlay.getGlobalVisibleRect(bounds);
        return bounds.toShortString();
    }

    void showApps() {
        show("應用程式", app::launch);
    }

    void close() {
        if (!isOpen()) return;
        rightPane.removeView(overlay);
        overlay = null;
        instruments.setVisibility(View.VISIBLE);
    }

    private LinkedHashMap<String, String> packages() {
        PackageManager pm = app.getPackageManager();
        List<ResolveInfo> items = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER), 0);
        items.sort(new ResolveInfo.DisplayNameComparator(pm));
        LinkedHashMap<String, String> packages = new LinkedHashMap<>();
        for (ResolveInfo r : items) {
            String id = r.activityInfo.packageName;
            if (!id.equals(app.getPackageName())) packages.put(id, r.loadLabel(pm).toString());
        }
        return packages;
    }

    void show(String heading, Pick pick) {
        show(heading, pick, false);
    }

    void show(String heading, Pick pick, boolean removable) {
        close();
        LinkedHashMap<String, String> packages = packages();
        String[] ids = packages.keySet().toArray(new String[0]);
        // Navigation owns a separate window above HOME. Keep the picker entirely
        // in the right column so the map can stay open without covering any apps.
        LinearLayout drawer = app.line(true);
        drawer.setBackground(app.glass(LARGE_CORNER_DP, false));
        drawer.setPadding(app.dp(14), app.dp(10), app.dp(14), app.dp(14));
        drawer.addView(header(heading, pick, removable), -1, app.dp(54));
        app.divider(drawer, false);
        GridView grid = new GridView(app);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(app.dp(128));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalScrollBarEnabled(true);
        app.add(drawer, grid, 1, 0);
        grid.setAdapter(new AppAdapter(ids, packages));
        grid.setOnItemClickListener((parent, item, i, id) -> {
            if (overlay != drawer) return;
            close();
            pick.choose(ids[i]);
        });
        overlay = drawer;
        instruments.setVisibility(View.INVISIBLE);
        rightPane.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
    }

    private View header(String heading, Pick pick, boolean removable) {
        LinearLayout header = app.line(false);
        TextView caption = app.label(heading, 19, TEXT);
        caption.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        caption.setPadding(app.dp(12), 0, 0, 0);
        app.add(header, caption, 1, 0);
        if (removable) {
            TextView remove = app.button("移除捷徑", 15, () -> {
                close();
                pick.choose(null);
            });
            header.addView(remove, app.dp(90), app.dp(48));
        }
        TextView close = app.button("關閉", 17, this::close);
        close.setTextColor(MINT);
        header.addView(close, app.dp(88), app.dp(48));
        return header;
    }

    private final class AppAdapter extends BaseAdapter {
        private final String[] ids;
        private final LinkedHashMap<String, String> packages;

        AppAdapter(String[] ids, LinkedHashMap<String, String> packages) {
            this.ids = ids;
            this.packages = packages;
        }

        @Override public int getCount() { return ids.length; }
        @Override public String getItem(int i) { return ids[i]; }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View recycled, ViewGroup parent) {
            TextView item;
            if (recycled instanceof TextView) {
                item = (TextView) recycled;
            } else {
                item = app.label("", 16, TEXT);
                item.setHeight(app.dp(104));
                item.setPadding(app.dp(4), app.dp(12), app.dp(4), app.dp(4));
                item.setCompoundDrawablePadding(app.dp(6));
            }
            item.setText(packages.get(ids[i]));
            app.setIcon(item, ids[i], 42);
            return item;
        }
    }
}
