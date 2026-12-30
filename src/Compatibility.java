package tw.hrv.v9;

/** Side-effect free policy used during setup and again at each navigation launch. */
final class Compatibility {
    static final int AUTO=0, FULL=1;
    static final int TRIAL_MS=5000;
    static boolean lostWindow(long opened,long now,boolean preview){
        return opened>0 && now>=opened && now-opened<(preview?TRIAL_MS:1600);
    }
    enum Target { BUILTIN, WINDOW, EXTERNAL }
    static Target target(String pkg,boolean installed,boolean windowSupport,boolean split,int mode){
        if(pkg==null || pkg.isEmpty() || !installed)return Target.BUILTIN;
        return windowSupport && !split && mode==AUTO ? Target.WINDOW : Target.EXTERNAL;
    }
    static boolean fuelAvailable(int[] d){
        return usable(d,98)||usable(d,99)||usable(d,101)||usable(d,103);
    }
    static boolean usable(int[] d,int field){
        if(d==null || d.length<109)return false;
        if(field==98)return Fuel.instant(d)>=0;
        if(field==103)return d[108]==0 && d[103]>=0 && d[103]<65535;
        return (field==99 || field==101) && d[field==99?105:106]==1 &&
            d[field]>=0 && d[field]<65535;
    }
}
