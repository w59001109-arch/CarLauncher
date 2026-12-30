package tw.hrv.v9;

import java.util.*;

public final class ObdChoicesCheck {
    public static void main(String[] args){
        String a="00:11:22:33:44:55", b="00:11:22:33:44:66";
        Map<String,String> paired=new HashMap<>();
        assert new ObdChoices(paired,a).labels.length==0;
        paired.put(b,"V-LINK");
        paired.put(a,"V-LINK");
        paired.put("00:11:22:33:44:77","OBD2");
        paired.put("00:11:22:33:44:88",null);
        ObdChoices choices=new ObdChoices(paired,b);
        assert choices.checked==2;
        assert choices.labels[1].equals("V-LINK\n"+a);
        assert choices.address(2).equals(b);
        assert choices.labels[3].startsWith("未命名裝置");
        paired.remove(b);
        assert choices.address(2).equals(b);
        assert new ObdChoices(paired,b).checked==-1;
        paired.put(b,"Adapter");
        assert new ObdChoices(paired,b).checked==0;
        assert new ObdChoices(paired,"").checked==-1;
        assert !ObdChoices.label("OBD\n Test").contains("\n");
        System.out.println("OBD paired device choices passed");
    }
}
