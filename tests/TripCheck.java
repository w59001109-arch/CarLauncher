package tw.hrv.v9;

public class TripCheck {
    public static void main(String[] args){
        TripStats t=new TripStats();
        t.previousMetres=t.metres=400;
        t.add(0,0,1000);
        t.add(10,10,6000);
        assert t.average().equals("—");
        t.add(10,10,2000);
        assert t.duration().equals("00:00:02");
        assert t.average().equals("36.0 km/h");
        assert TripStats.heading(359.9f).equals("北 0°");
        assert TripStats.heading(135).equals("東南 135°");
        System.out.println("TripCheck passed");
    }
}
