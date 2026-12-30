package tw.hrv.v9;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** One ELM session. Only adapter setup, adapter voltage and fixed service 01 reads. */
final class Elm327 {
    enum Reading {
        VOLTS("ATRV"), COOLANT("0105"), CHARGE("015B"), BATTERY("019A"),
        ENGINE_SPEED("010C"), ROAD_SPEED("010D");
        private final String query;
        Reading(String query){this.query=query;}
    }

    interface Timeout {
        void arm(int millis) throws IOException;
        void cancel();
    }

    static final class Incompatible extends IOException {
        Incompatible(String reason){super(reason);}
    }

    private final InputStream in;
    private final OutputStream out;
    private final Timeout timeout;
    private boolean ready, firstVehicleQuery;

    Elm327(InputStream in,OutputStream out,Timeout timeout){
        this.in=in;
        this.out=out;
        this.timeout=timeout;
    }

    void initialize() throws IOException {
        ready=false;
        // Identify the selected serial device before changing its settings.
        String id=exchange("ATI",3500).toUpperCase(Locale.ROOT).replace(" ","");
        if(!id.matches("(?s)(?:ATI[\\r\\n]+)?(?:ELM327|STN[0-9]{4}|OBDLINK|VLINKER)[^\\r\\n]*"))
            throw new Incompatible("無法辨識 ELM327，請確認所選裝置");
        configure("ATD",false);    // Restore session defaults, including filters.
        configure("ATE0",false);   // No command echo.
        configure("ATL0",false);   // CR separators.
        configure("ATH0",false);   // No headers.
        configure("ATS0",true);    // Older adapters can retain spaces.
        configure("ATCAF1",true);  // CAN auto-format; not present on older readers.
        configure("ATSP0",false);  // Automatic protocol search, not SP 00.
        firstVehicleQuery=true;
        ready=true;
    }

    private void configure(String command,boolean optional) throws IOException {
        String response=exchange(command,3500).toUpperCase(Locale.ROOT);
        String result="";
        for(String line:response.split("[\\r\\n]+")){
            String token=line.trim().replace(" ","");
            if(token.isEmpty() || token.equals(command))continue;
            result+=token;
        }
        if(result.equals("OK") || (optional && result.equals("?")))return;
        throw new Incompatible((result.isEmpty()?"OBD 初始化無回應 · ":"OBD 初始化失敗 · ")+command);
    }

    String read(Reading reading) throws IOException {
        if(!ready)throw new IOException("OBD 尚未初始化");
        // The first ECU request after ATSP0 may need to probe several protocols.
        boolean search=firstVehicleQuery && reading!=Reading.VOLTS;
        String result=exchange(reading.query,search?20000:3500);
        if(search)firstVehicleQuery=false;
        return result;
    }

    private String exchange(String command,int millis) throws IOException {
        timeout.arm(millis);
        try{
            out.write((command+"\r").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            StringBuilder reply=new StringBuilder();
            for(int count=0;count<1024;count++){
                int b=in.read();
                if(b<0)break;
                if(b=='>')return reply.toString().trim();
                if(b>=32 && b<=126)reply.append((char)b);
                else if(b==13 || b==10)reply.append('\n');
            }
            throw new IOException("OBD 回覆中斷或過長");
        }finally{
            timeout.cancel();
        }
    }
}
