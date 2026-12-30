package tw.hrv.v9;
import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

public class StyleActivity extends Activity {
    Appearance draft=Appearance.preset(Appearance.CLASSIC);
    TextView status,reflection,divider;
    SeekBar light,rule;
    LinearLayout preview,controls;
    Button[] choices=new Button[Appearance.NAMES.length];
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout group(boolean column){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(column?1:0);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    void add(LinearLayout l,View v,int h,float weight){
        int width=l.getOrientation()==1?-1:weight>0?0:-2;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,h>0?dp(h):h,weight);
        p.setMargins(dp(3),dp(2),dp(3),dp(2));
        l.addView(v,p);
    }
    TextView label(String s,int size,int color){
        TextView t=new TextView(this);
        t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    void color(Button b,boolean on){
        GradientDrawable g=new GradientDrawable();
        g.setCornerRadius(dp(13));g.setColor(on?0xff78ecc0:0xff202732);
        b.setBackground(g);b.setTextColor(on?0xff071b17:Color.WHITE);b.setSelected(on);
    }
    Button button(String s,Runnable action){
        Button b=new Button(this);
        b.setText(s);b.setTextSize(15);b.setPadding(0,0,0,0);
        b.setMinWidth(0);b.setOnClickListener(v->action.run());color(b,false);
        return b;
    }
    SeekBar slider(String title){
        SeekBar s=new SeekBar(this);
        s.setContentDescription(title);s.setMax(100);
        s.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff78ecc0));
        s.setThumbTintList(s.getProgressTintList());
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                if(user)show(new Appearance(draft.id,light.getProgress(),rule.getProgress()));
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        return s;
    }
    void show(Appearance a){
        if(draft.id!=a.id || !choices[a.id].isSelected())
            for(int i=0;i<choices.length;i++)color(choices[i],a.id==i);
        draft=a;
        status.setText(Appearance.NAMES[a.id]);
        light.setProgress(a.light);rule.setProgress(a.rule);
        reflection.setText("光澤強度    "+a.light+"%");
        divider.setText("分隔線亮度    "+a.rule+"%");
        preview.setBackgroundColor(a.background());
        for(int i=0;i<preview.getChildCount();i++){
            LinearLayout row=(LinearLayout)preview.getChildAt(i);
            ((Glass)row.getBackground()).apply(a);
            row.getChildAt(1).setBackgroundColor(a.divider(0xff77777a));
        }
    }
    void sample(String left,String right,int tint,int size,float weight){
        LinearLayout row=group(false);
        row.setBackground(new Glass(dp(22),false,draft));
        row.setPadding(dp(12),0,dp(12),0);
        add(row,label(left,size,Color.WHITE),-2,1);
        row.addView(new View(this),new LinearLayout.LayoutParams(dp(1),dp(32)));
        TextView value=label(right,size,tint);value.setGravity(Gravity.CENTER);
        add(row,value,-2,1);
        add(preview,row,0,weight);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=group(true),header=group(false),body=group(false),footer=group(false);
        root.setBackgroundColor(0xff0c1016);
        root.setPadding(dp(12),dp(5),dp(12),dp(5));
        add(header,label("V9 風格",22,Color.WHITE),-2,1);
        status=label("",14,0xffb0bcc8);add(header,status,-2,0);
        add(root,header,40,0);
        controls=group(true);
        ScrollView scroll=new ScrollView(this);scroll.addView(controls);
        add(body,scroll,-1,1);
        LinearLayout right=group(true);
        add(right,label("面板預覽   ·   範例資料",14,0xffb0bcc8),30,0);
        preview=group(true);preview.setPadding(dp(5),dp(5),dp(5),dp(5));
        sample("瞬間油耗","18 km/L",0xff78ecc0,19,1.3f);
        sample("水溫   86°C","電量   62%",Color.WHITE,16,1);
        sample("♫   音樂","◀     Ⅱ     ▶",0xff93cdfa,16,.85f);
        add(right,preview,0,1);add(body,right,-1,1.15f);
        add(root,body,0,1);
        LinearLayout row=null;
        for(int i=0;i<choices.length;i++){
            if(i%2==0){row=group(false);add(controls,row,-2,0);}
            final int id=i;
            choices[i]=button(Appearance.NAMES[i],()->show(Appearance.preset(id)));
            add(row,choices[i],46,1);
        }
        light=slider("光澤強度");rule=slider("分隔線亮度");
        add(controls,reflection=label("",15,0xffb0bcc8),26,0);add(controls,light,42,0);
        add(controls,divider=label("",15,0xffb0bcc8),26,0);add(controls,rule,42,0);
        add(footer,button("還原預設",()->show(Appearance.preset(Appearance.CLASSIC))),48,1);
        add(footer,button("取消",this::finish),48,1);
        Button save=button("套用並返回",this::applyStyle);
        color(save,true);add(footer,save,48,1.4f);add(root,footer,-2,0);
        setContentView(root);
        String saved=Universal.prefs(this).getString(Appearance.KEY,null);
        show(Appearance.load(state==null?saved:state.getString(Appearance.KEY,saved)));
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        state.putString(Appearance.KEY,draft.encode());
    }
    private void applyStyle(){
        Universal.prefs(this).edit().putString(Appearance.KEY,draft.encode()).apply();
        finish();
    }
}
