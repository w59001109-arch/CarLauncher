package tw.hrv.v9;

/** Shared by the launcher and the editor. */
final class Appearance {
    static final String KEY="surface_v1";
    static final int CLASSIC=4;
    static final int CONTRAST=5;
    static final String[] NAMES={"黑曜石","消光黑","午夜藍","琥珀棕","經典玻璃","純黑高對比"};
    private static final int[] BASE={0xff090a0c,0xff070707,0xff0b1829,0xff1b110e,0xff0c0d10,0xff000000};
    private static final int[] TINT={0xff8993a0,0xffaaaaaa,0xff649deb,0xffeea065,0xffffffff,0xffffffff};
    private static final int[] LIGHT={14,0,27,21,100,0}, RULE={27,15,38,33,100,54};
    int text(int color){
        if(id!=CONTRAST)return color;
        if(color==0xfffbfbfb)return 0xffffffff;
        if(color==0xffc9cacf || color==0xffe3e0df)return 0xfff4f6fa;
        return color;
    }
    final int id,light,rule;
    Appearance(int id,int light,int rule){
        if(id<0||id>=NAMES.length||light<0||light>100||rule<0||rule>100)
            throw new IllegalArgumentException("Invalid surface");
        this.id=id; this.light=light; this.rule=rule;
    }
    static Appearance preset(int id){return new Appearance(id,LIGHT[id],RULE[id]);}
    String encode(){return id+","+light+","+rule;}
    static Appearance parse(String s){
        if(s==null || !s.matches("[0-9],[0-9]{1,3},[0-9]{1,3}"))return null;
        String[] f=s.split(",");
        try{return new Appearance(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]));}
        catch(IllegalArgumentException invalid){return null;}
    }
    static Appearance load(String s){Appearance a=parse(s);return a==null?preset(CLASSIC):a;}
    boolean classic(){return id==CLASSIC;}
    int background(){return classic()?0xff020203:0xff000000;}
    int base(){return BASE[id];}
    int tint(){return TINT[id];}
    int divider(int old){
        // Canvas blends these lines directly into each panel.
        int alpha=classic()?255*rule/100:Math.min(255,rule*2);
        return (alpha<<24)|((classic()?old:tint())&0xffffff);
    }
}
