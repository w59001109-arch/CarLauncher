package tw.hrv.v9;

import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;


/** The cover and transport share one surface. The controls remain Android buttons. */
final class MediaStrip extends FrameLayout {
    private final Main app;
    private final MusicSessions sessions;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final TextView song,source;
    private final View play;
    private final Glass surround;
    private Bitmap cover;
    private Shader sleeve;
    private long duration,position;
    private boolean playing,needsAccess;
    private float x0,x1,y0,y1,art;
    private final RectF square=new RectF();
    private final Path clip=new Path();
    private final Rect crop=new Rect();

    MediaStrip(Main a, MusicSessions sessions){
        super(a);
        app=a;
        this.sessions=sessions;
        setWillNotDraw(false);
        surround=a.glass(22,false);
        setBackground(surround);
        song=a.label("尚未播放",21,Main.TEXT);
        source=a.label("YouTube Music",16,0xffe3e0df);
        song.setGravity(19);
        source.setGravity(19);
        song.setTypeface(Typeface.create("sans-serif-medium",0));
        addView(song);
        addView(source);
        View album=new View(app);
        album.setContentDescription("開啟音樂");
        album.setOnClickListener(v->openPlayer());
        album.setOnLongClickListener(v->{sessions.mediaSettings();return true;});
        addView(album);
        control("上一首",KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        play=control("播放或暫停",KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        control("下一首",KeyEvent.KEYCODE_MEDIA_NEXT);
        setOnClickListener(v->openPlayer());
        setOnLongClickListener(v->{sessions.mediaSettings();return true;});
    }
    private String activePackage() {
        String pkg = sessions.activePackage();
        return pkg == null ? Main.MUSIC : pkg;
    }
    private View control(String description,int key){
        TextView control=app.button("",18,()->sessions.key(key));
        control.setContentDescription(description);
        control.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x44ffffff),null,app.box(Color.WHITE,40)));
        addView(control);
        return control;
    }
    private void openPlayer(){
        if(needsAccess)sessions.mediaSettings();
        else app.launch(activePackage());
    }
    void accessNeeded(){
        if(needsAccess)return;
        metadata(null);
        needsAccess=true;
        song.setText("開啟通知存取");
        source.setText("點此設定音樂同步");
    }
    String status(){
        String pkg = sessions.activePackage();
        return "media="+(pkg==null?"none":pkg)+" playing="+playing+
                " position="+position+" duration="+duration+" titleSet="+
                (pkg!=null && !TextUtils.isEmpty(song.getText()) && !"尚未播放".contentEquals(song.getText()));
    }
    void metadata(MediaMetadata meta){
        needsAccess=false;
        CharSequence title=meta==null?null:meta.getDescription().getTitle();
        song.setText(TextUtils.isEmpty(title)?"尚未播放":title);
        String pkg=activePackage();
        CharSequence artist=meta==null?null:meta.getText(MediaMetadata.METADATA_KEY_ARTIST);
        String player=Main.MUSIC.equals(pkg)?"YouTube Music":app.title(pkg);
        source.setText(TextUtils.isEmpty(artist)?player:artist+" · "+player);
        cover=meta==null?null:meta.getDescription().getIconBitmap();
        duration=meta==null?0:meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
        position=-1;
        surround.warm(cover!=null || title!=null);
        refresh();
        invalidate();
    }
    void refresh(){
        PlaybackState state = sessions.playbackState();
        long next=-1;
        boolean running=false;
        if(state!=null){
            running=state.getState()==PlaybackState.STATE_PLAYING;
            next=state.getPosition();
            long updated=state.getLastPositionUpdateTime();
            if(next>=0 && running && updated>0){
                next+=Math.round((SystemClock.elapsedRealtime()-updated)*state.getPlaybackSpeed());
            }
            if(duration>0)next=Math.min(next,duration);
        }
        if(next!=position || running!=playing){
            playing=running;
            position=next;
            play.setContentDescription(playing?"暫停":"播放");
            invalidate();
        }
    }
    private void place(View child,int x,int y,int w,int h){
        child.measure(MeasureSpec.makeMeasureSpec(Math.max(0,w),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0,h),MeasureSpec.EXACTLY));
        child.layout(x,y,x+w,y+h);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int w=r-l,h=b-t;
        int margin=Math.min(app.dp(14),Math.max(1,Math.round(h*.14f)));
        int size=Math.min(h-2*margin,Math.round(w*.19f));
        art=size;
        square.set(margin,(h-size)/2f,margin+size,(h+size)/2f);
        clip.reset();
        clip.addRoundRect(square,art*.105f,art*.105f,Path.Direction.CW);
        sleeve=new LinearGradient(0,square.top,0,square.bottom,new int[]{
                0xff743f38,0xfff59047,0xffffd084,0xff492e28,0xff151824},
                new float[]{0,.37f,.55f,.56f,1},Shader.TileMode.CLAMP);
        x0=square.right+margin;
        x1=w-margin*1.25f;
        y0=h*.46f;
        y1=h*.87f;
        int gap=Math.round(w*.13f);
        int titleWidth=Math.max(1,Math.round(x1-x0-3*gap)-app.dp(6));
        place(song,(int)x0,Math.round(h*.10f),titleWidth,Math.round(h*.37f));
        place(source,(int)x0,Math.round(h*.47f),titleWidth,Math.round(h*.29f));
        place(getChildAt(2),margin,(int)square.top,size,size);
        for(int i=0;i<3;i++)
            place(getChildAt(i+3),Math.round(x1-(3-i)*gap),0,gap,h);
    }
    private void cover(Canvas canvas){
        canvas.save();
        canvas.clipPath(clip);
        if(cover!=null && !cover.isRecycled()){
            int w=cover.getWidth(),h=cover.getHeight(),n=Math.min(w,h);
            crop.set((w-n)/2,(h-n)/2,(w+n)/2,(h+n)/2);
            canvas.drawBitmap(cover,crop,square,paint);
        }else{
            paint.setShader(sleeve);
            canvas.drawRect(square,paint);
            paint.setShader(null);
            float cx=square.centerX();
            paint.setColor(0xfffff5d4);
            canvas.drawCircle(cx,square.top+art*.49f,art*.052f,paint);
            for(int i=0;i<36;i++){
                float y=square.top+art*(.565f+i*.012f);
                float dx=art*(float)Math.sin(11*i)*.05f;
                float s=art*(.018f+.0016f*i);
                paint.setColor(0x88ffb667);
                canvas.drawRect(cx+dx-s,y,cx+dx+s,y+1.6f,paint);
                paint.setColor(0x406a7384);
                canvas.drawRect(square.left,y,square.right,y+1,paint);
            }
            paint.setColor(0xbf101014);
            canvas.drawCircle(cx,square.centerY(),art*.20f,paint);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(art*.25f);
            canvas.drawText("♫",cx,square.centerY()+art*.08f,paint);
        }
        canvas.restore();
    }
    private void transport(Canvas c,float x,float y,float r,int side){
        c.save();
        c.translate(x,y);
        c.scale(r/34,r/34);
        if(side==0&&!app.style.classic()){
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x18ffffff);
            c.drawCircle(0,0,33,paint);
        }else if(side==0){
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(0,0,34,new int[]{0xff19191b,0xff272729,0xff535355},
                    new float[]{0,.67f,1},Shader.TileMode.CLAMP));
            c.drawCircle(0,0,33,paint);
            paint.setShader(null);
            paint.setColor(0xbbffffff);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.1f);
            c.drawCircle(0,0,33,paint);
        }
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
        if(side==0 && playing){
            for(int i:new int[]{-7,7})c.drawRoundRect(i-3,-12,i+3,12,3,3,paint);
        }else{
            if(side<0)c.scale(-1,1);
            if(side!=0)c.drawRoundRect(8,-11,12,11,1.6f,1.6f,paint);
            Path p=new Path();
            p.moveTo(-12,-12);p.lineTo(side==0?11:6,0);p.lineTo(-12,12);p.close();
            c.drawPath(p,paint);
        }
        c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        cover(c);
        float gap=Math.round(getWidth()*.13f);
        for(int i=-1;i<=1;i++)transport(c,x1-(1.5f-i)*gap,y0,Math.min(gap*.45f,getHeight()*.314f),i);
        float radius=Math.max(2,getHeight()*.017f);
        paint.setColor(0xff676665);
        c.drawRoundRect(x0,y1-radius,x1,y1+radius,radius,radius,paint);
        if(duration>0 && position>=0){
            float end=x0+(x1-x0)*Math.min(1,position/(float)duration);
            paint.setColor(Color.WHITE);
            c.drawRoundRect(x0,y1-radius,end,y1+radius,radius,radius,paint);
            c.drawCircle(end,y1,radius*2.5f,paint);
        }
    }
}
