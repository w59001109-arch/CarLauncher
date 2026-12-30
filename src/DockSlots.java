package tw.hrv.v9;

final class DockSlots {
    static final int COUNT=8;
    static final String NAV="v9:navigation";
    // Beta 3 placed the navigation selector between slot3 and slot4.
    static int legacyIndex(int position){
        return position<5?position-1:position-2;
    }
    static String key(int position){
        return position==5?"slotNav":"slot"+legacyIndex(position);
    }
    static boolean editable(int position){
        return position>1 && position<COUNT-1;
    }
    // Preserve the existing five positions, moving the old second shortcut first
    // to the former navigation slot, then to any other available shortcut.
    static final String[] TARGETS={"slotNav","slot1","slot2","slot3","slot4",
            "quickApp0","quickApp1","quickApp2","quickApp3"};

    static String moveTarget(String oldApp,java.util.Map<String,?> saved){
        if(oldApp.isEmpty() || NAV.equals(oldApp))return null;
        String free=null;
        for(String key:TARGETS){
            Object value=saved.get(key);
            if(oldApp.equals(value))return null;
            if(free==null && (value==null || "".equals(value) || NAV.equals(value)))free=key;
        }
        return free;
    }

    static String universalTarget(int position,String saved){
        if(position==1)return NAV;
        if(!editable(position) || NAV.equals(saved))return "";
        return saved;
    }
    static String vehicleDefault(int position,String[] defaults){
        if(position==0)return "";
        return position==5?NAV:defaults[legacyIndex(position)];
    }
}
