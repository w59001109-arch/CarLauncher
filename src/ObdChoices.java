package tw.hrv.v9;

import java.util.*;

/** A snapshot of the picker. The name is only for display, never for reconnecting. */
final class ObdChoices {
    private final List<String> addresses;
    final String[] labels;
    final int checked;

    ObdChoices(Map<String,String> names,String selected){
        addresses=new ArrayList<>(names.keySet());
        addresses.sort(Comparator.comparing((String key)->label(names.get(key)),String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Comparator.naturalOrder()));
        labels=new String[addresses.size()];
        for(int i=0;i<labels.length;i++){
            String address=addresses.get(i);
            labels[i]=label(names.get(address))+"\n"+address;
        }
        checked=addresses.indexOf(selected);
    }

    String address(int position){return addresses.get(position);}

    static String label(String name){
        String text=name==null?"":name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        return text.isEmpty()?"未命名裝置":text;
    }
}
