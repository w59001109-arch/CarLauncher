package tw.hrv.v9;

public final class HybridCheck {
    public static void main(String[] args){
        String reply="18DAF111008419A0700351E\r818DAF112100095555555555";
        HybridData a=HybridData.decode(reply);
        assert a.voltage().equals("212.5") && a.amps().equals("0.9") && a.power().equals("0.2");
        assert a.flow().equals("放電");
        String actual="18DAF111008419A070034EB\r18DAF112100095555555555";
        HybridData b=HybridData.decode(actual);
        assert b.tenthsA==9 && b.voltage().equals("211.7");
        assert HybridData.percent10("18DAF1E03415B6A\r818DAF10103415B6A")==416;
        assert HybridData.percent10("18DAF1E03415B66\r818DAF10103415B66")==400;
        assert HybridData.percent10("015B\n41 5B 64")==392;
        assert HybridData.percent10("NO DATA")==ObdValues.UNKNOWN;
        assert HybridData.percent10("41 5B 60\n41 5B 20")==ObdValues.UNKNOWN;
        assert !HybridData.decode(reply.split("\\r")[0]).hasPower();
        assert !HybridData.decode(actual.replace("18DAF1121","18DAF1221")).hasPower();
        assert !HybridData.decode("419A0000351E0009").hasPower();
        String numbered="019A\r008\r0: 41 9A 07 00 35 B3 \r1: FF 25 55 55 55 55 55";
        HybridData noon=HybridData.decode(numbered);
        assert noon.flow().equals("充電") && noon.tenthsA==-219 && noon.power().equals("4.7");
        assert !HybridData.decode("0:419A070035B3").hasPower();
        assert !HybridData.decode(numbered.replace("1:","2:")).hasPower();
        assert !HybridData.decode("0:419A070035B3\rNO DATA\r1:FF25").hasPower();
        assert HybridData.decode("419A0700351E0000").flow().equals("近零功率");
        HybridData charging=HybridData.decode("419A0700351EFF9C");
        assert charging.tenthsA==-100 && charging.flow().equals("充電") && charging.power().equals("2.1");
        System.out.println("Hybrid checks passed");
    }
}
