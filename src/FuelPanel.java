package tw.hrv.v9;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map;

import static tw.hrv.v9.Main.*;

/** Fuel and alerts share one column. The vehicle panel can use the full width. */
final class FuelPanel extends FrameLayout implements Car.Listener {
    private final Main app;
    private final VehiclePanel vehicle;
    private final View fuelStack, fuelRule, dashboard;
    private final TextView instant, average, trip, range, notice;
    private final Gauge gauge;
    private final Map<Integer, View[]> metricRows = new LinkedHashMap<>();
    private int[] data;
    private boolean electric;

    FuelPanel(Main app, VehiclePanel vehicle) {
        super(app);
        this.app = app;
        this.vehicle = vehicle;
        setBackground(app.glass(LARGE_CORNER_DP, false));
        LinearLayout split = app.line(false);
        if (app.compact) split.setPadding(app.dp(13), app.dp(5), app.dp(10), app.dp(6));
        else split.setPadding(app.dp(28), app.dp(9), app.dp(15), app.dp(15));
        LinearLayout fuel = app.line(true);
        dashboard = fuel;
        instant = app.label("", 22, TEXT);
        instant.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        showInstant(-1);
        app.add(fuel, instant, 1, 0);
        gauge = new Gauge(app);
        app.add(fuel, gauge, 1.68f, 2);
        average = metric(fuel, 99, "本次平均");
        trip = metric(fuel, 101, "里程 A 平均");
        range = metric(fuel, 103, "預估續航");
        app.divider(fuel, false);
        fuel.setOnClickListener(v -> history());

        notice = app.label("", 25, Color.WHITE);
        notice.setMaxLines(4);
        notice.setPadding(app.dp(14), app.dp(8), app.dp(14), app.dp(8));
        notice.setBackground(app.box(0xff9f381d, 22));
        notice.setVisibility(View.GONE);
        notice.setOnClickListener(v -> app.launch(RADAR));

        FrameLayout stack = new FrameLayout(app);
        stack.addView(fuel);
        stack.addView(notice);
        app.add(split, stack, 56, 0);
        fuelStack = stack;
        fuelRule = app.divider(split, true);
        app.add(split, vehicle, 41, 0);
        if (app.universal) updateVisibility(false);
        addView(split);
    }

    private TextView metric(LinearLayout parent, int field, String key) {
        View rule = app.divider(parent, false);
        LinearLayout row = app.line(false);
        TextView caption = app.label(key, 21, TEXT);
        caption.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        caption.setPadding(app.dp(4), 0, 0, 0);
        app.add(row, caption, 1.12f, 0);
        TextView value = app.label("—", 22, TEXT);
        value.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        value.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        app.add(row, value, 1, 0);
        app.add(parent, row, 1, 0);
        if (app.universal) metricRows.put(field, new View[]{ rule, row });
        return value;
    }

    private void history() {
        if (data == null) return;
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            int id = 110 + i*2;
            s.append("紀錄 ").append(i + 1).append("       ").append(Fuel.tenth(data[id]))
             .append(" km          ").append(Fuel.average(data, id + 1)).append(" km/L\n\n");
        }
        new AlertDialog.Builder(app).setTitle("里程 A 油耗紀錄")
                .setMessage("目前     " + Fuel.tenth(data[102]) + " km          " + Fuel.average(data, 101) + " km/L\n\n" + s)
                .setPositiveButton("關閉", null).setNeutralButton("原車資訊", (d, w) -> {
                    try { app.startActivity(new Intent(Intent.ACTION_MAIN).setClassName("com.syu.canbus",
                            "com.syu.carinfo.honda.HondaIndexActi")); }
                    catch (RuntimeException e) { app.launch("com.syu.canbus"); }
                }).show();
    }

    void checkAlerts(long now) {
        boolean alert = now < Alerts.until;
        notice.setText(alert ? Alerts.warning : "");
        notice.setVisibility(alert ? View.VISIBLE : View.GONE);
        dashboard.setVisibility(alert ? View.INVISIBLE : View.VISIBLE);
        if (app.universal) updateVisibility(alert);
    }

    private String unit(String value, String unit) { return value.equals("—") ? value : value + " " + unit; }
    void setElectric(boolean active) {
        if (electric == active) return;
        electric = active;
        refreshInstant();
    }

    private void refreshInstant() {
        float value = data == null ? -1 : Fuel.instant(data);
        gauge.show(electric ? -1 : value);
        showInstant(value < 0 ? -1 : data[98]);
    }

    private void showInstant(int raw) {
        String caption = "瞬間油耗 ";
        String reading = electric ? "EV 純電" : raw < 0 ? "—" : raw > 21 ? "21+" : Integer.toString(raw);
        String line = caption + reading + (electric ? "" : " km/L");
        if (line.contentEquals(instant.getText())) return;
        int start = caption.length(), end = start + reading.length();
        int color = electric ? MINT : raw < 0 ? MUTED : raw < 10 ? 0xff56efad : 0xff71daff;
        SpannableString heading = new SpannableString(line);
        heading.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        heading.setSpan(new RelativeSizeSpan(23f/22f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        instant.setText(heading);
    }

    @Override public void changed(int[] d, String status) {
        data = d;
        refreshInstant();
        average.setText(unit(Fuel.average(d, 99), "km/L"));
        trip.setText(unit(Fuel.average(d, 101), "km/L"));
        range.setText(unit(Fuel.range(d), "km"));
        if (app.universal) updateVisibility(notice.getVisibility() == View.VISIBLE);
    }

    private void updateVisibility(boolean alert) {
        boolean fuel = Compatibility.fuelAvailable(data);
        int visible = fuel || alert ? View.VISIBLE : View.GONE;
        fuelStack.setVisibility(visible);
        fuelRule.setVisibility(visible);
        vehicle.wide(visible == View.GONE);
        if (!fuel) return;
        int reading = Compatibility.usable(data, 98) ? View.VISIBLE : View.GONE;
        instant.setVisibility(reading);
        gauge.setVisibility(reading);
        for (Map.Entry<Integer, View[]> row : metricRows.entrySet()) {
            int show = Compatibility.usable(data, row.getKey()) ? View.VISIBLE : View.GONE;
            for (View view : row.getValue()) view.setVisibility(show);
        }
    }

    boolean visible() {
        return fuelStack.getVisibility() == View.VISIBLE;
    }

    String status() {
        return "B版 " + instant.getText() + " 本次=" + average.getText()
                + " 里程A=" + trip.getText() + " 續航=" + range.getText();
    }
}
