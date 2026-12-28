package io.fahad.stretch;
public class GamesTest {
 public static void main(String[] args) {
  for(String s:new String[]{"100,0,80","115,640,100","109,120,90"})assert Games.parse(s).length==3;
  for(String s:new String[]{"100,0,79","115,641,100","100,119,100","116,0,90","-1,0,90","109,0,90,","",null}){
   try {Games.parse(s);throw new AssertionError();}catch(IllegalArgumentException ok){}
  }
 }
}
