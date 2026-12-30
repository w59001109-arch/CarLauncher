package tw.hrv.v9;

public final class ObdCheck {
    public static void main(String[] args){
        assert ObdValues.temperature("18DAF1203410565\n818DAF10103410565\n818DAF10603410565")==61;
        assert ObdValues.temperature("0105\r41 05 64")==60;
        assert ObdValues.temperature("0105\r7E8 03 41 05 28 00 00 00 00")==0;
        assert ObdValues.voltage("ATRV\r12.5V")==12500;
        assert ObdValues.volts(ObdValues.voltage("12.5")).equals("12.5");
        assert ObdValues.voltage("NO DATA")==ObdValues.UNKNOWN;
        assert ObdValues.temperature("41 05 FF")==ObdValues.UNKNOWN;
        assert ObdValues.temperature("41 0C 00 00")==ObdValues.UNKNOWN;
        assert ObdValues.value(0).equals("0");
        assert ObdValues.value(ObdValues.UNKNOWN).equals("—");
        System.out.println("OBD checks passed");
    }
}
