package tw.hrv.v9;

import android.graphics.*;
import android.view.View;
import static tw.hrv.v9.ObdValues.UNKNOWN;

/** Power at the traction pack terminals. It does not identify the charging source. */
final class EnergyMeter extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Main app;
    private int coolant=UNKNOWN,soc=UNKNOWN;
    private String status="",water="—",percent="—",power="—";
    private HybridData battery=HybridData.NONE;
    private final Path chevron=new Path();

    EnergyMeter(Main app){
        super(app);
        this.app=app;
        chevron.moveTo(-3,-5);
        chevron.lineTo(2,0);
        chevron.lineTo(-3,5);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }
    void set(int c,int level,HybridData pack,String state){
        coolant=c;
        soc=level;
        battery=pack;
        water=ObdValues.value(c);
        percent=HybridData.percent(level);
        power=pack.hasPower()?pack.flow()+"  "+pack.power()+" kW":state;
        status=state;
        setContentDescription("水溫 "+water+" °C，大電池 "+percent+"，"+power+"，點選查看車況");
        invalidate();
    }
    private void text(Canvas canvas,String label,float left,float baseline,float size,int color,float limit){
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(app.style.text(color));
        pen.setTextSize(size);
        float width=pen.measureText(label);
        if(width>limit)pen.setTextSize(size*limit/width);
        canvas.drawText(label,left,baseline,pen);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float w=getWidth(),h=getHeight();
        if(w<=0 || h<=0)return;
        if(app.universal && (coolant==UNKNOWN || soc==UNKNOWN || !battery.hasPower())){
            int count=(coolant==UNKNOWN?0:1)+(soc==UNKNOWN?0:1)+(battery.hasPower()?1:0);
            if(count==0)return;
            float row=h/count,margin=w*.06f,baseline=row*.62f;
            float size=Math.min(Math.min(row*.34f,w*.12f),app.dp(38));
            pen.setTextAlign(Paint.Align.CENTER);
            if(coolant!=UNKNOWN){
                text(canvas,"水溫   "+water+"°C",w/2,baseline,size,
                    coolant<60?Main.BLUE:coolant>=110?0xffff5353:Main.TEXT,w-2*margin);
                baseline+=row;
            }
            if(soc!=UNKNOWN){
                text(canvas,"大電池   "+percent,w/2,baseline,size,Main.MINT,w-2*margin);
                baseline+=row;
            }
            if(battery.hasPower())text(canvas,power,w/2,baseline,size,Main.TEXT,w-2*margin);
            return;
        }
        canvas.save();
        // Uniform scale keeps the numbers legible on both wide and tall head units.
        float scale=Math.min(w/240f,h/248f);
        canvas.translate((w-240*scale)/2,(h-248*scale)/2);
        canvas.scale(scale,scale);
        pen.setTextAlign(Paint.Align.LEFT);
        // Display bands only. Vehicle warnings are independent of this gauge.
        int tintWater=coolant==UNKNOWN?Main.MUTED:coolant<60?0xff53bbff:
                coolant>=110?0xffff5353:Main.TEXT;
        String band=coolant==UNKNOWN?"":coolant<60?"偏低":coolant>=110?"過熱":"正常";
        text(canvas,"水溫",8,27,18,tintWater,69);
        text(canvas,band,8,53,17,tintWater,69);
        pen.setTextAlign(Paint.Align.RIGHT);
        text(canvas,water+"°C",232,46,36,tintWater,153);
        pen.setStrokeWidth(.8f);
        pen.setColor(app.style.divider(0xff69696c));
        canvas.drawLine(8,71,232,71,pen);
        pen.setTextAlign(Paint.Align.LEFT);
        text(canvas,"大電池",8,118,20,Main.MUTED,78);
        pen.setTextAlign(Paint.Align.RIGHT);
        text(canvas,percent,232,120,35,Main.TEXT,143);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        pen.setColor(0xffc4c6cd);
        canvas.drawRoundRect(9,139,223,176,7,7,pen);
        pen.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(226,150,232,165,2,2,pen);
        for(int n=0;n<10 && soc!=UNKNOWN;n++){
            float x=14+n*20.6f;
            pen.setColor(0xff42464d);
            canvas.drawRoundRect(x,144,x+18,171,2,2,pen);
            float fill=Math.max(0,Math.min(1,(soc-100f*n)/100f));
            if(fill>0){
                pen.setColor(0xff60edb5);
                canvas.drawRoundRect(x,144,x+18*fill,171,2,2,pen);
            }
        }
        boolean flow=battery.hasPower() && Math.abs(battery.kw())>=.05;
        int tint=!flow?Main.MUTED:battery.kw()>0?0xffffb75d:Main.MINT;
        if(flow){
            pen.setColor(tint);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(2.5f);
            for(int i=0;i<3;i++){
                canvas.save();
                canvas.translate(18+i*14,213);
                canvas.scale(battery.kw()<0?-1.5f:1.5f,1.5f);
                canvas.drawPath(chevron,pen);
                canvas.restore();
            }
        }
        text(canvas,power,232,222,27,tint,flow?172:223);
        canvas.restore();
    }
}
