package com.messagespotlight.app;

public class RulesTest {
    static int count = 0;
    static void expect(Rules.Kind wanted, String pkg, String defaultSms, String id, String name, String cat, boolean summary,
                       boolean ongoing, boolean secret, String dmCustom, String smsCustom) {
        Rules.Kind actual = Rules.classify(pkg, defaultSms, id,name,cat,summary,ongoing,secret,dmCustom,smsCustom);
        if (wanted != actual) throw new AssertionError("Expected " + wanted + " but got " + actual + " for " + pkg + ":" + id);
        count++;
    }
    public static void main(String[] args) {
        var dm=Rules.Kind.DISCORD; var sms=Rules.Kind.TEXT; var no=Rules.Kind.NONE;
        String d=Rules.DISCORD,g=Rules.GOOGLE_SMS,s=Rules.SAMSUNG_SMS;
        expect(dm,d,g,"directMessages","Direct messages","msg",false,false,false,"","");
        expect(no,d,g,"messages","Server messages","msg",false,false,false,"","");
        expect(no,d,g,"directMessages","Direct messages","msg",true,false,false,"","");
        expect(no,d,g,"directMessages","Direct messages","msg",false,true,false,"","");
        expect(no,d,g,"directMessages","Direct messages","msg",false,false,true,"","");
        expect(dm,d,g,"changed-id","Direct messages","msg",false,false,false,"","");
        expect(dm,d,g,"changed-id","New label","msg",false,false,false,"other, changed-id","");
        expect(no,d,g,"calls","Calls","call",false,false,false,"","");
        expect(sms,g,g,"incoming","Incoming messages","msg",false,false,false,"","");
        expect(sms,s,s,"incoming","Incoming messages","msg",false,false,false,"","");
        expect(sms,"third.sms","third.sms","incoming","Messages","msg",false,false,false,"","");
        expect(no,"third.sms",g,"incoming","Messages","msg",false,false,false,"","");
        expect(no,g,g,"sync","Background","service",false,false,false,"","");
        expect(sms,g,g,"incoming","Messages",null,false,false,false,"","incoming");
        expect(no,"other",g,"directMessages","Direct messages","msg",false,false,false,"","");
        expect(no,s,s,"incoming","Messages","msg",true,false,false,"","");
        expect(no,g,g,"incoming","Messages","msg",false,false,true,"","");
        System.out.println("PASS: " + count + " classifier cases.");
    }
}
