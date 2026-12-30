package tw.hrv.v9;

import java.util.Locale;

final class Fuel {
    static float instant(int[] d) {
        return d[104] == 1 && d[98] >= 0 && d[98] < 255 ? Math.min(d[98],21) : -1;
    }
    static String tenth(int raw) {
        return raw < 0 || raw == 65535 || raw == 16777215 ? "—" :
                String.format(Locale.US, "%.1f", raw / 10.0);
    }
    static String average(int[] d, int field) {
        int unit = field == 99 ? 105 : 106;
        return d[unit] == 1 ? tenth(d[field]) : "—";
    }
    static String range(int[] d) {
        return d[108] == 0 && d[103] >= 0 && d[103] < 65535 ? Integer.toString(d[103]) : "—";
    }
    static int color(float value) {
        if (value < 10) return 0xffffa24d;
        if (value < 20) return 0xff53baff;
        return 0xff50e6a6;
    }
}
