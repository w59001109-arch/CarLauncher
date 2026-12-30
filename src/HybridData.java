package tw.hrv.v9;

import java.util.*;
import java.util.regex.*;
import static tw.hrv.v9.ObdValues.UNKNOWN;

/** SAE service 01: 5B = propulsion pack SOC, 9A = HV voltage and signed current. */
final class HybridData {
    private static final Pattern LEVEL=Pattern.compile("^(?:(?:[0-9A-F]?18DAF1[0-9A-F]{2}|7E[89A-F])(?:0?3)?)?415B([0-9A-F]{2})(?:[0-9A-F]{2})*$");
    private static final Pattern FIRST=Pattern.compile("^([0-9A-F]{3,8})1008419A([0-9A-F]{8}(?:[0-9A-F]{2})?)$");
    private static final Pattern NEXT=Pattern.compile("^([0-9A-F]{3,8})21((?:[0-9A-F]{2}){1,7})$");
    static final HybridData NONE=new HybridData(UNKNOWN,UNKNOWN);
    final int ticksV,tenthsA;
    private HybridData(int voltage,int current){ticksV=voltage;tenthsA=current;}

    static int percent10(String raw){
        int answer=UNKNOWN;
        for(String row:raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            Matcher match=LEVEL.matcher(row.replace(" ","").replace("SEARCHING...",""));
            if(!match.matches())continue;
            int value=Integer.parseInt(match.group(1),16);
            if(answer!=UNKNOWN && value!=answer)return UNKNOWN;
            answer=value;
        }
        return answer==UNKNOWN?UNKNOWN:Math.round(answer*1000f/255);
    }
    static HybridData decode(String raw){
        String header=null,first=null;
        String numbered=null;
        for(String row:raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String hex=row.replace(" ","").replace("SEARCHING...","");
            if(hex.isEmpty())continue;
            // ELM automatic formatting replaces the CAN headers with numbered lines.
            if(numbered!=null && hex.matches("1:[0-9A-F]{4}(?:[0-9A-F]{2}){0,5}"))
                return payload(numbered+hex.substring(2,6));
            numbered=null;
            if(hex.matches("(?:008)?0:419A[0-9A-F]{8}")){
                numbered=hex.substring(hex.length()-8);
                first=null;
                continue;
            }
            if(hex.matches("419A[0-9A-F]{12}"))return payload(hex.substring(4));
            Matcher start=FIRST.matcher(hex);
            if(start.matches()){
                header=start.group(1);
                first=start.group(2);
                continue;
            }
            Matcher end=NEXT.matcher(hex);
            if(first!=null && end.matches()){
                String source=end.group(1);
                // Some ELM327 replies prefix a continuation with its CAN frame size (8).
                String bytes=first+end.group(2);
                if(bytes.length()>=12 && (source.equals(header) || source.equals("8"+header)))return payload(bytes);
            }
        }
        return NONE;
    }
    private static HybridData payload(String data){
        int flags=Integer.parseInt(data.substring(0,2),16);
        int v=Integer.parseInt(data.substring(4,8),16);
        int a=(short)Integer.parseInt(data.substring(8,12),16);
        if((flags&2)==0 || v==0 || v==65535)v=UNKNOWN;
        if((flags&4)==0 || a==Short.MIN_VALUE || a==Short.MAX_VALUE)a=UNKNOWN;
        return new HybridData(v,a);
    }
    boolean hasPower(){return ticksV!=UNKNOWN && tenthsA!=UNKNOWN;}
    double kw(){return hasPower()?(double)ticksV*tenthsA/640000:Double.NaN;}
    String flow(){
        if(!hasPower())return "等待電流";
        if(Math.abs(kw())<.05)return "近零功率";
        return kw()>0?"放電":"充電";
    }
    static String decimal(double n){
        return Double.isNaN(n)?"—":String.format(Locale.US,"%.1f",n);
    }
    String voltage(){return decimal(ticksV==UNKNOWN?Double.NaN:ticksV/64.0);}
    String amps(){return decimal(tenthsA==UNKNOWN?Double.NaN:tenthsA/10.0);}
    String power(){return decimal(Math.abs(kw()));}
    static String percent(int soc){return soc==UNKNOWN?"—":decimal(soc/10.0)+"%";}
}
