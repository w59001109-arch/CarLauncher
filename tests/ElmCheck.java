package tw.hrv.v9;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static tw.hrv.v9.Elm327.Reading.*;

public final class ElmCheck implements Elm327.Timeout {
    private static final String ID="ATI\r\rELM327 v1.5\r\r>";
    private static final String SETUP="ATD\r\nOK\r\n>ATE0\rOK\r>OK>OK>OK>OK>OK>";
    private static final String REQUESTS="ATI\rATD\rATE0\rATL0\rATH0\rATS0\rATCAF1\rATSP0\r";
    private final ByteArrayOutputStream out=new ByteArrayOutputStream();
    private final Elm327 elm;
    private boolean armed;
    private int limit;
    public void arm(int ms){assert !armed;armed=true;limit=ms;}
    public void cancel(){assert armed;armed=false;}

    ElmCheck(String responses){
        elm=new Elm327(new ByteArrayInputStream(responses.getBytes(StandardCharsets.US_ASCII)),out,this);
    }
    String sent(){return new String(out.toByteArray(),StandardCharsets.US_ASCII);}
    private void blocked(){
        try{elm.read(COOLANT);throw new AssertionError("read without init");}
        catch(IOException expected){assert !sent().contains("0105");}
    }
    private static void failure(String data,String expected) throws IOException {
        ElmCheck run=new ElmCheck(data);
        try{run.elm.initialize();throw new AssertionError("bad setup accepted");}
        catch(IOException failed){
            assert run.sent().equals(expected):run.sent();
            assert !run.armed;
            run.blocked();
        }
    }
    public static void main(String[] args)throws IOException{
        ElmCheck run=new ElmCheck(ID+SETUP+"14.1V\r>SEARCHING...\r41057F\r>415B66>008\r0:419A070035B3\r1:FF255555555555>");
        run.blocked();
        run.elm.initialize();
        assert run.sent().equals(REQUESTS);
        assert ObdValues.voltage(run.elm.read(VOLTS))==14100 && run.limit==3500;
        assert ObdValues.temperature(run.elm.read(COOLANT))==87 && run.limit==20000;
        assert HybridData.percent10(run.elm.read(CHARGE))==400 && run.limit==3500;
        assert HybridData.decode(run.elm.read(BATTERY)).flow().equals("充電");
        assert run.sent().equals(REQUESTS+"ATRV\r0105\r015B\r019A\r");
        assert !run.armed;
        for(String id:new String[]{"ELM327 v2.1","STN1170 v4.0","vLinker MC","OBDLink EX"}){
            ElmCheck old=new ElmCheck(id+">OK>OK>OK>OK>?>?>OK>");
            old.elm.initialize();
            assert old.sent().equals(REQUESTS);
        }
        failure("Speaker>","ATI\r");
        failure("NOT ELM327>","ATI\r");
        failure(ID+"OK>?>","ATI\rATD\rATE0\r");
        failure(ID+"OK>OK>OK>","ATI\rATD\rATE0\rATL0\rATH0\r");
        failure(ID+"OK>OK>OK>OK>OK>OK>ERROR>",REQUESTS);
        failure(ID+"OK>OK>OK>OK>OK>OK>>",REQUESTS);
        failure(String.join("",Collections.nCopies(1025,"X"))+">","ATI\r");
        ElmCheck reconnect=new ElmCheck(ID+SETUP+ID+SETUP);
        reconnect.elm.initialize();
        reconnect.elm.initialize();
        assert reconnect.sent().equals(REQUESTS+REQUESTS);
        System.out.println("ELM initialization, timeouts and serial responses passed");
    }
}
