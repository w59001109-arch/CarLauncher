package tw.hrv.v9;

import java.util.Locale;
import java.util.regex.*;

final class ObdValues {
    static final int UNKNOWN=Integer.MIN_VALUE;
    // This HR-V's ELM returns a bare response, then numbered ECU rows with
    // truncated 29-bit headers ("1: F1 02 04 ..." or "2: DA F1 0E 03 ...").
    // Match only the header, preserving each ECU's actual reading for comparison.
    private static final String FULL_HEADER="(?:0?8)?(?:18DAF1[0-9A-F]{2}|7E[89A-F])(?:0?8)?";
    private static final String NUMBERED_HEADER="[0-9A-F]{1,2}:(?:(?:DA)?F1[0-9A-F]{2}|"+FULL_HEADER+")?";
    private static final String HEADER="^(?:"+FULL_HEADER+"|"+NUMBERED_HEADER+")?";
    private static final Pattern RPM=Pattern.compile(HEADER+"(?:0?4)?410C([0-9A-F]{4})(?:[0-9A-F]{2}){0,3}$");
    private static final Pattern SPEED=Pattern.compile(HEADER+"(?:0?3)?410D([0-9A-F]{2})(?:[0-9A-F]{2}){0,4}$");
    // Different ECUs can report slightly different speeds. Require agreement on
    // stopped vs. spinning (0C) and moving vs. stationary (0D), not exact RPM.
    enum Motion { UNKNOWN, ZERO, POSITIVE, CONFLICT }
    static Motion engine(String raw){return motion(raw,true);}
    static Motion road(String raw){return motion(raw,false);}
    static boolean engineStopped(String raw){return engine(raw)==Motion.ZERO;}
    static boolean moving(String raw){return road(raw)==Motion.POSITIVE;}
    private static Motion motion(String reply,boolean engine){
        Motion result=Motion.UNKNOWN;
        for(String row:reply.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String hex=row.replace(" ","").replace("\t","").replace("SEARCHING...","");
            String echo=engine?"010C":"010D";
            if(hex.startsWith(echo))hex=hex.substring(4);
            if(hex.isEmpty())continue;
            Matcher match=(engine?RPM:SPEED).matcher(hex);
            if(!match.matches()){
                // Ignore unrelated responses, including another ECU's unsupported-PID
                // reply. Never overlook a damaged frame for the PID we are using.
                if(hex.contains(engine?"410C":"410D"))return Motion.CONFLICT;
                continue;
            }
            int n=Integer.parseInt(match.group(1),16);
            if(n==(engine?65535:255))continue;
            Motion reading=n==0?Motion.ZERO:Motion.POSITIVE;
            if(result!=Motion.UNKNOWN && result!=reading)return Motion.CONFLICT;
            result=reading;
        }
        return result;
    }
    private static final Pattern SUPPLY=Pattern.compile("(?i)^(?:ATRV)?([0-9]{1,2}\\.[0-9]{1,2})V?$");
    // ELM devices can preserve request echo, 11/29-bit CAN header and byte count.
    private static final Pattern RESPONSE=Pattern.compile("^(?:(?:18DAF1..|7E[89A-F])|(?:[0-9A-F]18DAF1..))?(?:0?[34])?41(05|42)([0-9A-F]+)$");

    static int raw(String response,int pid){
        for(String row:response.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String hex=row.replace(" ","").replace("SEARCHING...","");
            Matcher match=RESPONSE.matcher(hex);
            if(!match.matches() || Integer.parseInt(match.group(1),16)!=pid)continue;
            String bytes=match.group(2);
            int length=pid==5?2:4;
            if(bytes.length()<length || bytes.length()%2!=0)continue;
            int n=Integer.parseInt(bytes.substring(0,length),16);
            if(n==(pid==5?255:65535))continue;
            return n;
        }
        return UNKNOWN;
    }
    static int temperature(String reply){
        int raw=raw(reply,5);
        return raw==UNKNOWN?UNKNOWN:raw-40;
    }
    static int voltage(String reply){
        for(String row:reply.split("[\\r\\n]+")){
            Matcher m=SUPPLY.matcher(row.replace(" ",""));
            if(!m.matches())continue;
            int millivolts=Math.round(Float.parseFloat(m.group(1))*1000);
            if(millivolts>=5000 && millivolts<=20000)return millivolts;
        }
        return UNKNOWN;
    }
    static String value(int n){return n==UNKNOWN?"—":Integer.toString(n);}
    static String volts(int mv){
        return mv==UNKNOWN?"—":String.format(Locale.US,"%.1f",mv/1000.0);
    }
}
