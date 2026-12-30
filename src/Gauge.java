package tw.hrv.v9;

import android.view.*;
import android.content.Context;
import android.graphics.*;
import android.animation.*;

class Gauge extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float level = 0, target = -1;
    private ValueAnimator anim;
    Gauge(Context c) { super(c); }
    void show(float value) {
        if (target == value) return;
        if (anim != null) anim.cancel();
        target = value;
        if (value < 0) { level=0; invalidate(); return; }
        anim = ValueAnimator.ofFloat(level, value);
        anim.setDuration(240);
        anim.addUpdateListener(a -> {level=(float)a.getAnimatedValue(); invalidate();});
        anim.start();
    }
    @Override protected void onDraw(Canvas c) {
        float height=getHeight();
        float gap=Math.max(3,getWidth()*.013f);
        float pitch=(getWidth()+gap)/21;
        paint.setTextSize(Math.min(height*.38f,pitch*1.45f));
        for(int i=0;i<21;i++){
            float x=i*pitch;
            float amount=Math.max(0,Math.min(1,level-i));
            paint.setColor(0xff45464a);
            c.drawRoundRect(x,height*.54f,x+pitch-gap,height*.97f,4,4,paint);
            if(amount>0){
                float fade=Math.min(1,Math.max(0,(i-3)/8f));
                int tint=Color.rgb((int)(88-15*fade),(int)(245-32*fade),(int)(166+89*fade));
                paint.setColor(tint);
                c.drawRoundRect(x,height*.54f,x+(pitch-gap)*amount,height*.97f,4,4,paint);
            }
            if(i%10==0){
                paint.setColor(Main.TEXT);
                paint.setTextAlign(i==0?Paint.Align.LEFT:i==20?Paint.Align.RIGHT:Paint.Align.CENTER);
                c.drawText(Integer.toString(i),i==0?0:i==20?getWidth():getWidth()*.5f,height*.37f,paint);
            }
        }
    }
}
