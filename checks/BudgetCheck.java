package in.stillhome.launcher;
import java.time.ZonedDateTime;
class BudgetCheck {
    static int count;
    static void eq(long a,long b,String note){
        if(a!=b)throw new AssertionError(note+" expected "+b+" but got "+a);
        count++;
    }
    public static void main(String[] args){
        long m=Budget.MINUTE;
        Budget b=new Budget(10,0,0,false);
        b.tick(10,8*m,true);
        b.tick(10,60*m,false);
        eq(b.remaining(30),22*m,"screen off");
        b.tick(10,22*m-1,true);
        eq(b.remaining(30),1,"just before limit");
        b.tick(10,1,true);
        eq(b.remaining(30),0,"expiry");
        b.ignore(30,5);
        eq(b.remaining(30),5*m,"five extra minutes");
        b.tick(10,5*m+75,true);
        eq(b.remaining(30),0,"relock");
        b.ignore(30,10);
        eq(b.remaining(30),10*m,"repeat ignore");
        b.tick(10,10*m,true);
        eq(b.remaining(30),0,"second relock");
        b.ignore(30,0);
        eq(b.remaining(30),Long.MAX_VALUE,"ignore today");
        b.tick(11,0,false);
        eq(b.remaining(30),30*m,"reset");
        b.tick(11,4*m,true);
        eq(b.remaining(3),0,"reduce limit");
        eq(b.remaining(5),m,"increase limit");
        eq(b.remaining(0),Long.MAX_VALUE,"no limit");
        ZonedDateTime z=ZonedDateTime.parse("2026-12-31T23:59:00+05:30[Asia/Kolkata]");
        eq(Budget.day(z.plusMinutes(1),0),Budget.day(z,0)+1,"midnight");
        eq(Budget.day(z.plusHours(4),4),Budget.day(z,4),"custom before");
        eq(Budget.day(z.plusHours(4).plusMinutes(1),4),Budget.day(z,4)+1,"custom after");
        System.out.println(count+" timer checks passed");
    }
}