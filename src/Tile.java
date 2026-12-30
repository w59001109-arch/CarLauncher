package tw.hrv.v9;

enum Tile {
    CLOCK("時間"), DATE("日期"), WEATHER("天氣"),
    ALTITUDE("海拔"), COURSE("行車方向"), DURATION("行駛時間"),
    AVERAGE("平均速度"), VOLTAGE("電瓶電壓"), WATER("水溫"),
    APP("App 捷徑");
    private static final Tile[] DEFAULTS = { CLOCK, WEATHER, COURSE, DURATION };
    final String title;
    Tile(String title) { this.title = title; }

    static final int COUNT = DEFAULTS.length;

    static Tile resolve(int index, String widget, boolean installed) {
        if (installed) return APP;
        for (Tile option : values()) {
            if (option != APP && option.name().equals(widget)) return option;
        }
        return DEFAULTS[index];
    }

    boolean needsLocation() {
        return this == WEATHER || this == ALTITUDE || this == COURSE
                || this == DURATION || this == AVERAGE;
    }
}
