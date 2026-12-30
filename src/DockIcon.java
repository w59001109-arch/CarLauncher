package tw.hrv.v9;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The drawer and unassigned C4 shortcut have no Android application icon. */
final class DockIcon extends Drawable {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean drawer;

    DockIcon(Main app,boolean drawer){
        this.drawer=drawer;
        setBounds(0,0,app.dp(29),app.dp(29));
        ink.setColor(drawer?Main.MINT:0xff65bcff);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(17);
        ink.setStrokeWidth(2.5f);
    }
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();
        canvas.save();
        canvas.translate(b.left,b.top);
        canvas.scale(b.width()/40f,b.height()/40f);
        ink.setStyle(Paint.Style.FILL);
        if(drawer){
            for(int x=6;x<=34;x+=14)
                for(int y=6;y<=34;y+=14)canvas.drawRoundRect(x-4,y-4,x+4,y+4,2,2,ink);
        }else{
            ink.setStyle(Paint.Style.STROKE);
            canvas.drawRoundRect(2,4,38,36,9,9,ink);
            ink.setStyle(Paint.Style.FILL);
            canvas.drawText("C4",20,26,ink);
        }
        canvas.restore();
    }
    public void setAlpha(int alpha){ink.setAlpha(alpha);}
    public void setColorFilter(ColorFilter filter){ink.setColorFilter(filter);}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
