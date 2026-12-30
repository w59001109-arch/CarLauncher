package tw.hrv.v9;
public class AppearanceCheck {
 public static void main(String[] args){
  for(int i=0;i<Appearance.NAMES.length;i++){
   Appearance a=Appearance.preset(i);
   assert Appearance.parse(a.encode()).encode().equals(a.encode());
   assert (new Appearance(i,100,0).divider(0xffffffff)>>>24)==0;
  }
  for(String s:new String[]{null,"","9,1,2","2,101,3","3,1,-1","1,2,3,4"}){
   assert Appearance.parse(s)==null;
   assert Appearance.load(s).id==Appearance.CLASSIC;
  }
  assert Appearance.preset(4).divider(0xff77777a)==0xff77777a;
  Appearance black=Appearance.preset(Appearance.CONTRAST);
  assert black.base()==0xff000000 && black.light==0;
  assert black.text(0xfffbfbfb)==0xffffffff && black.text(0xffff0000)==0xffff0000;
  assert Appearance.load("0,14,27").id==0;
  System.out.println("Appearance OK");
 }
}
