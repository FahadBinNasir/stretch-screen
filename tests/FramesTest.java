package io.fahad.stretch;
public class FramesTest {
    public static void main(String[] args) {
        String a = "SurfaceView[org.demo/Game]";
        assert Frames.layer(a,"org.demo").equals(a);
        assert Frames.layer(a,"org.dem")==null;
        assert Frames.layer(a+"\n"+a,"org.demo")==null;
        assert Frames.layer(a,"*")==null;
        StringBuilder s = new StringBuilder("16666666\n");
        for(int i=0;i<=50;i++) s.append("1 ").append(1000000000L+i*20000000L).append(" 1\n");
        assert Frames.fps(s.toString(),2000000000L)==50;
        assert Frames.fps(s.toString(),2500000000L)==0;
        assert Frames.fps("1 9223372036854775807 1",2000000000L)==0;
        System.out.println("Frame sample tests passed");
    }
}
