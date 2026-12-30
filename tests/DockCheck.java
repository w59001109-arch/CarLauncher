package tw.hrv.v9;

public class DockCheck {
    public static void main(String[] args){
        String[] keys={"slot-1","slot0","slot1","slot2","slot3","slotNav","slot4","slot5"};
        String[] old={"video","music","camera","c4","eq","settings"};
        assert DockSlots.COUNT==keys.length;
        for(int i=0;i<keys.length;i++){
            assert DockSlots.editable(i)==(i>=1 && i<=6);
            assert DockSlots.key(i).equals(keys[i]);
            assert DockSlots.initial(i).equals(i==5?DockSlots.NAV:"");
            assert DockSlots.vehicleDefault(i,old).equals(i==0?"":i==5?DockSlots.NAV:old[i<5?i-1:i-2]);
        }
        System.out.println("DockCheck OK");
    }
}
