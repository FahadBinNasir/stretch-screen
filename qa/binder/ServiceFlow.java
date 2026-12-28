package io.fahad.stretch;
import android.os.*;
import static io.fahad.stretch.DisplayService.*;
import java.util.concurrent.*;
import java.lang.reflect.*;
public final class ServiceFlow {
    static DisplayService service = new DisplayService();
    static DisplayTest.Fake wm = new DisplayTest.Fake();
    record Response(String error,String snapshot,long deadline,int auto) {}
    static Response call(int action,String data) {
        Parcel in=new Parcel(), out=new Parcel();
        in.writeString(TOKEN); in.writeString(data);
        in.writeInt(110); in.writeInt(360); in.writeInt(100);
        assert service.onTransact(action,in,out,0);
        return new Response(out.readString(),out.readString(),out.readLong(),out.readInt());
    }
    static Field field(String n) throws Exception {
        Field f=DisplayService.class.getDeclaredField(n);f.setAccessible(true);return f;
    }
    static void expire() throws Exception {
        Method m=DisplayService.class.getDeclaredMethod("expire");m.setAccessible(true);m.invoke(service);
    }
    public static void main(String[] args) throws Exception {
        field("display").set(service,new Display(wm));
        try {
            assert !call(PREVIEW,"unplanned").error.isEmpty();
            String p=call(PLAN,"").snapshot;
            Response trial=call(PREVIEW,p);
            assert trial.deadline==15100 && wm.dpi.equals("360");
            SystemClock.now=trial.deadline;
            assert call(KEEP,p).snapshot.isEmpty();
            assert wm.size==null && wm.dpi==null;
            assert call(AUTO,call(PLAN,"").snapshot).auto==1;
            SystemClock.now+=6000;
            long until=call(PULSE,"").deadline;
            assert until==SystemClock.now+30000;
            assert call(KEEP,"").deadline==until;
            SystemClock.now=until; assert call(PULSE,"").auto==0;
            assert wm.size==null && wm.dpi==null;
            call(PREVIEW,call(PLAN,"").snapshot);
            assert call(KEEP,"").deadline==0;
            wm.reject=true;
            assert !call(RESTORE,p).error.isEmpty();
            call(KEEP,p);
            wm.reject=false; SystemClock.now+=6000; expire();
            assert wm.dpi==null;
            String plan=call(PLAN,"").snapshot;
            wm.size="1080x2182";
            assert !call(PREVIEW,plan).error.isEmpty();
            assert "1080x2182".equals(wm.size) : "external size was reset";
            wm.size=null;wm.dpi="360";wm.reject=true;
            field("completed").set(service,"");
            assert !call(RESTORE,p).error.isEmpty();
            wm.reject=false;SystemClock.now+=6000;expire();
            assert wm.dpi==null : "restarted restore did not retry";
            System.out.println("Binder flow passed");
        } finally { ((ScheduledExecutorService)field("timer").get(service)).shutdownNow(); }
    }
}
