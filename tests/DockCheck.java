package tw.hrv.v9;

public class DockCheck {
    public static void main(String[] args){
        String[] keys={"slot-1","slot0","slot1","slot2","slot3","slotNav","slot4","slot5"};
        String[] old={"video","music","camera","c4","eq","settings"};
        assert DockSlots.COUNT==keys.length;
        for(int i=0;i<keys.length;i++){
            assert DockSlots.editable(i)==(i>=2 && i<=6);
            assert DockSlots.key(i).equals(keys[i]);
            assert DockSlots.universalTarget(i,"app").equals(i==1?DockSlots.NAV:DockSlots.editable(i)?"app":"");
            assert DockSlots.universalTarget(i,DockSlots.NAV).equals(i==1?DockSlots.NAV:"");
            assert DockSlots.vehicleDefault(i,old).equals(i==0?"":i==5?DockSlots.NAV:old[i<5?i-1:i-2]);
        }
        java.util.Map<String,String> saved=new java.util.HashMap<>();
        assert DockSlots.moveTarget(DockSlots.NAV,saved)==null;
        assert "slotNav".equals(DockSlots.moveTarget("music",saved));
        saved.put("slotNav","camera");
        saved.put("slot1",DockSlots.NAV);
        assert "slot1".equals(DockSlots.moveTarget("music",saved));
        assert DockSlots.moveTarget("camera",saved)==null;
        for(String key:DockSlots.TARGETS)saved.put(key,key);
        assert DockSlots.moveTarget("music",saved)==null;
        saved.put("quickApp2","");
        assert "quickApp2".equals(DockSlots.moveTarget("music",saved));
        System.out.println("DockCheck OK");
    }
}
