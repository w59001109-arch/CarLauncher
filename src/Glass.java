package tw.hrv.v9;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Smoked glass surround used by the two instruments and the bottom strip. */
final class Glass extends Drawable {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final RectF outline=new RectF();
    private final float radius;
    private final boolean strip;
    private Shader fill,edge,reflection;
    private boolean playing;
    private Shader glow;

    private Appearance style;
    Glass(float radius,boolean strip,Appearance style){
        this.radius=radius;
        this.strip=strip;
        this.style=style;
    }
    void apply(Appearance next){
        style=next;
        onBoundsChange(getBounds());
        invalidateSelf();
    }
    void warm(boolean enabled){
        if(enabled!=playing){playing=enabled;invalidateSelf();}
    }
    @Override protected void onBoundsChange(Rect b){
        if(b.isEmpty())return;
        float w=b.width(),h=b.height();
        if(!style.classic()){
            rect.set(b);
            outline.set(rect);
            outline.inset(1f,1f);
            int tint=style.tint()&0xffffff;
            int alpha=style.light*110/100;
            fill=new LinearGradient(0,b.top,0,b.top+Math.min(h*.42f,radius*1.45f),
                new int[]{(alpha<<24)|tint,((alpha/3)<<24)|tint,tint},
                new float[]{0,.16f,1},Shader.TileMode.CLAMP);
            edge=reflection=glow=null;
            return;
        }
        rect.set(b.left+1,b.top+1,b.right-1,b.bottom-1);
        fill=new LinearGradient(0,0,0,h,
            new int[]{0xff252527,0xff131316,0xff0c0d10,0xff101114,0xff232326},
            new float[]{0,.13f,.49f,.84f,1},Shader.TileMode.CLAMP);
        reflection=new LinearGradient(0,0,w,0,
            new int[]{0x19ffffff,0x00ffffff,0x00ffffff,0x11ffffff},
            new float[]{0,strip?.05f:.12f,strip?.95f:.88f,1},Shader.TileMode.CLAMP);
        edge=new LinearGradient(0,0,0,h,
            new int[]{0xff979798,0xff59595c,0xff3c3c40,0xff858587},
            new float[]{0,.18f,.68f,1},Shader.TileMode.CLAMP);
        glow=new RadialGradient(w*.31f,h*.48f,w*.36f,
            new int[]{0x624b2c14,0x36372012,0x00131314},null,Shader.TileMode.CLAMP);
    }
    public void draw(Canvas canvas){
        if(rect.isEmpty())return;
        ink.setStyle(Paint.Style.FILL);
        ink.setShader(null);
        ink.setColor(style.base());
        canvas.drawRoundRect(rect,radius,radius,ink);
        if(style.id==Appearance.CONTRAST){
            if(style.light>0){
                ink.setShader(fill);
                canvas.drawRoundRect(rect,radius,radius,ink);
                ink.setShader(null);
            }
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(2f);
            ink.setColor(0xff49535e);
            canvas.drawRoundRect(outline,radius-1,radius-1,ink);
            return;
        }
        if(style.light==0)return;
        ink.setAlpha(style.classic()?style.light*255/100:255);
        ink.setShader(fill);
        canvas.drawRoundRect(rect,radius,radius,ink);
        if(!style.classic()){ink.setShader(null);return;}
        ink.setShader(reflection);
        canvas.drawRoundRect(rect,radius,radius,ink);
        if(playing){
            ink.setShader(glow);
            canvas.drawRoundRect(rect,radius,radius,ink);
        }
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(Math.max(1,radius*.034f));
        ink.setShader(edge);
        canvas.drawRoundRect(rect,radius,radius,ink);
        ink.setShader(null);
    }
    public void setAlpha(int a){ink.setAlpha(a);}
    public void setColorFilter(ColorFilter f){ink.setColorFilter(f);}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
