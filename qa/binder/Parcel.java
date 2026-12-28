package android.os;
import java.util.ArrayDeque;
public class Parcel {
    private final ArrayDeque<Object> items = new ArrayDeque<>();
    public void enforceInterface(String token) { if (!token.equals(readString())) throw new SecurityException(); }
    public String readString(){ return (String) items.remove(); }
    public int readInt(){ return (Integer) items.remove(); }
    public long readLong(){ return (Long) items.remove(); }
    public void writeString(String s){ items.add(s); }
    public void writeInt(int n){ items.add(n); }
    public void writeLong(long n){ items.add(n); }
    public void writeNoException(){}
}
