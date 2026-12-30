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
        return position>0 && position<COUNT-1;
    }
    static String initial(int position){
        return position==5?NAV:"";
    }
    static String vehicleDefault(int position,String[] defaults){
        if(position==0)return "";
        return position==5?NAV:defaults[legacyIndex(position)];
    }
}
