package tw.hrv.v9;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

final class DestinationSearch extends FrameLayout {
    private final Main app;
    private final TextView pill;
    private final LinearLayout editor,rows,card;
    private final EditText query;
    private final ScrollView results;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private PlaceLookup request;
    private Place chosen;

    DestinationSearch(Main app){
        super(app);
        this.app=app;
        pill=app.button("搜尋目的地",18,this::edit);
        pill.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        pill.setTextColor(0xffffffff);
        pill.setBackground(app.box(0xf503513e,15));
        pill.setPadding(app.dp(17),0,app.dp(15),0);
        pill.setCompoundDrawables(new Lens(),null,null,null);
        pill.setCompoundDrawablePadding(app.dp(13));
        pill.setElevation(app.dp(4));
        int width=app.compact?Math.max(128,Math.min(191,app.getResources().getConfiguration().screenWidthDp/2-78)):191;
        addView(pill,at(app.dp(width),app.dp(app.compact?44:55),Gravity.TOP|Gravity.LEFT,13));

        editor=app.line(false);
        editor.setBackground(app.box(0xfff9fbff,27));
        query=new EditText(app);
        query.setTextSize(18);
        query.setTextColor(0xff10233b);
        query.setHintTextColor(0xff50687e);
        query.setHint("搜尋地名或地址");
        query.setBackground(null);
        query.setPadding(app.dp(18),0,0,0);
        query.setSingleLine(true);
        query.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_FULLSCREEN);
        query.setOnEditorActionListener((v,action,e)->{
            if(action==EditorInfo.IME_ACTION_SEARCH || action==EditorInfo.IME_ACTION_DONE ||
                    (e!=null && e.getKeyCode()==KeyEvent.KEYCODE_ENTER && e.getAction()==KeyEvent.ACTION_DOWN)){
                submit();return true;
            }
            return false;
        });
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){
                cancel();
                if(editor.getVisibility()==VISIBLE)options();
            }
            public void afterTextChanged(Editable e){}
        });
        app.add(editor,query,4,0);
        TextView go=app.button("搜尋",17,this::submit);
        go.setBackground(app.box(0xff145acc,24));
        app.add(editor,go,1,4);
        TextView close=app.button("×",26,this::collapse);
        close.setContentDescription("關閉搜尋");
        close.setTextColor(Main.DEEP);
        close.setBackgroundColor(Color.TRANSPARENT);
        app.add(editor,close,.8f,0);
        addView(editor,at(-1,app.dp(56),Gravity.TOP,12));

        results=new ScrollView(app);
        results.setBackground(app.box(0xfa131416,16));
        rows=app.line(true);
        results.addView(rows,-1,-2);
        LayoutParams list=at(-1,-2,Gravity.TOP,12);
        list.topMargin=app.dp(74);
        list.bottomMargin=app.dp(56);
        addView(results,list);
        card=app.line(false);
        card.setBackground(app.box(0xfc101114,16));
        LayoutParams bottom=at(-1,app.dp(72),Gravity.BOTTOM,10);
        bottom.bottomMargin=app.dp(52);
        addView(card,bottom);
        collapse();
    }
    private LayoutParams at(int w,int h,int gravity,int inset){
        LayoutParams p=new LayoutParams(w,h,gravity);
        int gap=app.dp(inset);
        p.setMargins(gap,gap,gap,gap);
        return p;
    }
    private final class Lens extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Lens(){
            int n=app.dp(24);
            setBounds(0,0,n,n);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(app.dp(3));
            paint.setColor(0xffffffff);
        }
        public void draw(Canvas canvas){
            float k=getBounds().width()/24f;
            canvas.drawCircle(10*k,10*k,7*k,paint);
            canvas.drawLine(15*k,15*k,22*k,22*k,paint);
        }
        public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        public void setAlpha(int a){paint.setAlpha(a);}
        public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
    }
    void openSearch(){edit();}
    private void edit(){
        pill.setVisibility(GONE);
        card.setVisibility(GONE);
        editor.setVisibility(VISIBLE);
        options();
        query.requestFocus();
        query.selectAll();
        query.post(()->{
            if(editing())app.getSystemService(InputMethodManager.class).showSoftInput(query,0);
        });
    }
    private void hideIme(){
        app.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        query.clearFocus();
    }
    boolean editing(){return editor.getVisibility()==VISIBLE;}
    boolean previewing(){return chosen!=null;}
    void collapse(){
        cancel();
        if(query.hasFocus())hideIme();
        results.setVisibility(GONE);
        editor.setVisibility(GONE);
        pill.setVisibility(VISIBLE);
        card.setVisibility(chosen==null?GONE:VISIBLE);
    }
    private void options(){
        rows.removeAllViews();
        if(!query.getText().toString().trim().isEmpty())googleRow();
        rows.addView(app.label("台灣地點搜尋  ·  Photon / OpenStreetMap",13,Main.MUTED),-1,app.dp(38));
        results.setVisibility(VISIBLE);
    }
    private void googleRow(){
        rows.addView(app.button("用 Google 地圖搜尋",17,()->{
            String text=query.getText().toString().trim();
            if(text.isEmpty())return;
            String url=Place.searchUrl(text);
            collapse();
            google(url);
        }),-1,app.dp(53));
    }
    private void cancel(){
        if(request!=null)request.cancel();
        request=null;
    }
    private void submit(){
        String term=query.getText().toString().trim();
        if(term.isEmpty()){app.toast("請輸入地名或地址");return;}
        hideIme();
        cancel();
        PlaceLookup job=new PlaceLookup();
        request=job;
        rows.removeAllViews();
        rows.addView(app.label("搜尋中…",17,Main.TEXT),-1,app.dp(56));
        results.setVisibility(VISIBLE);
        worker.execute(()->{
            try{
                List<Place> places=job.find(term);
                app.runOnUiThread(()->display(job,places));
            }catch(Exception ex){app.runOnUiThread(()->display(job,null));}
        });
    }
    private void display(PlaceLookup job,List<Place> places){
        if(job!=request || !editing())return;
        request=null;
        rows.removeAllViews();
        if(places==null || places.isEmpty()){
            rows.addView(app.label(places==null?"無法連線，請重試":"查無地點，試試加上縣市",17,Main.MUTED),-1,app.dp(60));
        }else for(Place place:places){
            LinearLayout result=app.line(true);
            result.setPadding(app.dp(18),app.dp(6),app.dp(14),app.dp(6));
            TextView name=app.label(place.name,19,Main.TEXT);
            name.setGravity(19);
            app.add(result,name,1.2f,0);
            if(!place.address.isEmpty()){
                TextView line=app.label(place.address,15,Main.MUTED);
                line.setGravity(19);
                app.add(result,line,1,0);
            }
            result.setOnClickListener(v->preview(place));
            rows.addView(result,-1,app.dp(67));
        }
        googleRow();
        rows.addView(app.label("Photon  ·  © OpenStreetMap contributors",12,Main.MUTED),-1,app.dp(30));
        results.scrollTo(0,0);
    }
    private void preview(Place place){
        chosen=place;
        app.maps.follow.preview(place);
        card.removeAllViews();
        TextView name=app.label(place.name,18,Main.TEXT);
        name.setPadding(app.dp(15),0,0,0);
        name.setGravity(19);
        name.setOnClickListener(v->edit());
        app.add(card,name,2,3);
        TextView route=app.button("Google 路線  ↗",16,()->google(place.directions()));
        route.setBackground(app.box(0xff155cc9,23));
        app.add(card,route,1.4f,6);
        TextView back=app.button("回到定位",16,this::clear);
        app.add(card,back,1,5);
        collapse();
    }
    void clear(){
        chosen=null;
        app.maps.follow.preview(null);
        collapse();
        app.maps.loadMap();
    }
    private void google(String url){
        Intent view=new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(Main.GOOGLE);
        app.maps.navigator.choose(Main.GOOGLE,view);
    }
    void stop(){cancel();if(editing())collapse();}
    void close(){cancel();worker.shutdownNow();}
}
