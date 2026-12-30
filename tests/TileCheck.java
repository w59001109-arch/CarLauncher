package tw.hrv.v9;

public class TileCheck {
    public static void main(String[] args) {
        Tile[] defaults = {Tile.CLOCK, Tile.WEATHER, Tile.COURSE, Tile.DURATION};
        assert Tile.COUNT == defaults.length;
        for (int i = 0; i < Tile.COUNT; i++) {
            assert Tile.resolve(i, "", false) == defaults[i];
            assert Tile.resolve(i, "APP", false) == defaults[i];
            assert Tile.resolve(i, "obsolete", false) == defaults[i];
            assert Tile.resolve(i, "", true) == Tile.APP;
            for (Tile tile : Tile.values()) {
                if (tile == Tile.APP) continue;
                assert Tile.resolve(i, tile.name(), true) == Tile.APP;
                assert Tile.resolve(i, tile.name(), false) == tile;
            }
        }
        assert Tile.WEATHER.needsLocation() && Tile.ALTITUDE.needsLocation();
        assert Tile.DURATION.needsLocation() && Tile.AVERAGE.needsLocation() && Tile.COURSE.needsLocation();
        assert !Tile.WATER.needsLocation() && !Tile.VOLTAGE.needsLocation();
        assert !Tile.CLOCK.needsLocation() && !Tile.DATE.needsLocation() && !Tile.APP.needsLocation();
        System.out.println("TileCheck OK");
    }
}
