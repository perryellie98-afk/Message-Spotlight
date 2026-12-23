package com.messagespotlight.app;

public class RulesTest {
    static int count = 0;
    static void expect(Rules.Kind wanted, String pkg, String defaultSms, String id, String name, String cat, boolean summary,
                       boolean ongoing, boolean secret, String dmCustom, String smsCustom) {
        Rules.Kind actual = Rules.classify(pkg, defaultSms, id,name,cat,summary,ongoing,secret,dmCustom,smsCustom);
        if (wanted != actual) throw new AssertionError("Expected " + wanted + " but got " + actual + " for " + pkg + ":" + id);
        count++;
    }
    static void other(boolean wanted,String pkg,boolean summary,boolean ongoing,boolean secret,boolean clearable,boolean silent,boolean includeSilent,boolean includeDiscord) {
        boolean actual=Rules.eligibleOther(pkg,"com.messagespotlight.app",summary,ongoing,secret,clearable,silent,includeSilent,includeDiscord);
        if(actual!=wanted) throw new AssertionError("other-app eligibility for "+pkg);
        count++;
    }
    static void dismiss(boolean wanted,boolean captured,long expected,long saved,long actual,boolean clearable,boolean secret,boolean protectedType) {
        if(Rules.canDismiss(captured,expected,saved,actual,clearable,secret,protectedType)!=wanted)
            throw new AssertionError("dismiss guard");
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
        other(true,"com.google.android.gm",false,false,false,true,false,false,false);
        other(false,"com.messagespotlight.app",false,false,false,true,false,true,true);
        other(false,"android",false,false,false,true,false,true,true);
        other(false,"com.example",true,false,false,true,false,true,true);
        other(false,"com.example",false,true,false,true,false,true,true);
        other(false,"com.example",false,false,true,true,false,true,true);
        other(false,"com.example",false,false,false,false,false,true,true);
        other(false,"com.example",false,false,false,true,true,false,true);
        other(true,"com.example",false,false,false,true,true,true,true);
        other(false,d,false,false,false,true,false,true,false);
        other(true,d,false,false,false,true,false,true,true);
        dismiss(true,true,10,10,10,true,false,false);
        dismiss(false,false,10,10,10,true,false,false);
        dismiss(false,true,10,11,10,true,false,false);
        dismiss(false,true,10,10,11,true,false,false);
        dismiss(false,true,10,10,10,false,false,false);
        dismiss(false,true,10,10,10,true,true,false);
        dismiss(false,true,10,10,10,true,false,true);
        System.out.println("PASS: " + count + " classifier/dismissal guard cases.");
    }
}
