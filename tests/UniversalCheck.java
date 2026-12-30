package tw.hrv.v9;

import static tw.hrv.v9.Compatibility.*;
import java.util.Arrays;

public class UniversalCheck {
    public static void main(String[] args){
        for(int i=0;i<16;i++){
            boolean installed=(i&1)!=0, free=(i&2)!=0, split=(i&4)!=0;
            int mode=(i&8)!=0?FULL:AUTO;
            assert target("",installed,free,split,mode)==Target.BUILTIN;
            Target expected=!installed?Target.BUILTIN:
                free && !split && mode==AUTO?Target.WINDOW:Target.EXTERNAL;
            for(String p:new String[]{"com.google.android.apps.maps","com.autonavi.minimap","nav.test"})
                assert target(p,installed,free,split,mode)==expected;
        }
        assert !lostWindow(0,1200,true);
        assert lostWindow(100,100,true);
        assert lostWindow(100,5099,true);
        assert !lostWindow(100,5100,true);
        assert !lostWindow(100,1700,false);
        assert !fuelAvailable(null) && !fuelAvailable(new int[70]);
        int[] car=new int[116];
        Arrays.fill(car,-1);
        assert !fuelAvailable(car);
        car[104]=1;car[98]=255;
        assert !fuelAvailable(car);
        car[98]=0;
        assert fuelAvailable(car)&&usable(car,98)&&!usable(car,99);
        car[98]=-1;car[99]=182;car[105]=1;
        assert fuelAvailable(car)&&usable(car,99)&&!usable(car,101);
        car[99]=65535;car[101]=202;car[106]=1;
        assert !usable(car,99)&&usable(car,101);
        car[101]=16777215;car[108]=0;car[103]=65535;
        assert !fuelAvailable(car);
        car[103]=648;
        assert usable(car,103)&&fuelAvailable(car);
        car[108]=1;
        assert !fuelAvailable(car);
        System.out.println("Universal navigation matrix and vehicle panel checks passed");
    }
}
