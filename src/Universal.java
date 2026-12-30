package tw.hrv.v9;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.provider.Settings;

final class Universal {
    static final String ID="tw.hrv.v9.universal";
    static SharedPreferences prefs(Context context){
        return context.getSharedPreferences("universal",Context.MODE_PRIVATE);
    }
    static boolean installed(Context c,String pkg){
        return !pkg.isEmpty() && c.getPackageManager().getLaunchIntentForPackage(pkg)!=null;
    }
    static boolean freeform(Context c){
        try{
            return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
                || Settings.Global.getInt(c.getContentResolver(),"enable_freeform_support",0)==1;
        }catch(RuntimeException ignored){return false;}
    }
    static boolean fyt(Context c){
        try{
            return c.getPackageManager().resolveService(new Intent("com.syu.ms.toolkit")
                .setPackage("com.syu.ms"),0)!=null;
        }catch(RuntimeException ignored){return false;}
    }
    static Compatibility.Target target(Activity a,String pkg){
        return Compatibility.target(pkg,installed(a,pkg),freeform(a),a.isInMultiWindowMode(),
                prefs(a).getInt("mode",Compatibility.AUTO));
    }
    static String initialMap(Activity a){
        String pkg=prefs(a).getString("map","");
        return target(a,pkg)==Compatibility.Target.WINDOW?pkg:"";
    }
    static void useExternal(Context c){
        prefs(c).edit().remove("tryingWindow").putInt("mode",Compatibility.FULL).putString("map","").apply();
    }
}
