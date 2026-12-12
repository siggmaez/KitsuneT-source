package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Dresses the native comment tree; adapters, accessibility, gestures and actions stay native. */
final class CommentStyle {
    static final String KEY="design_comments";
    private static final int WATCH=0x4d674c39;
    // Verified from the 47.2.41 comments window, not labels or coordinates on a screenshot.
    private static final int WINDOW=0x7f0a1965,HEADER_TITLE=0x7f0a7ab4,PANEL=0x7f0a2ee4;
    private static final int ROW=0x7f0a1be1,NAME=0x7f0a8a72,INPUT=0x7f0a464a;
    private static final WeakHashMap<View,Observer> WINDOWS=new WeakHashMap<>();
    private CommentStyle(){}
    static boolean enabled(){Context context=Kitsune.context();return context==null || context.getSharedPreferences(Kitsune.PREFS,0).getBoolean(KEY,true);}
    static void set(boolean value){Context context=Kitsune.context();if(context!=null)context.getSharedPreferences(Kitsune.PREFS,0).edit().putBoolean(KEY,value).apply();refresh();}
    static void refresh(){for(Observer observer:new ArrayList<>(WINDOWS.values()))observer.schedule();}
    private static long checkedAt;private static boolean anyShown;
    static boolean anyOpen(){
        long now=android.os.SystemClock.uptimeMillis();if(now-checkedAt<48L)return anyShown;checkedAt=now;
        boolean found=false;for(View root:new ArrayList<>(WINDOWS.keySet()))if(root!=null && open(root)){found=true;break;}
        if(found!=anyShown){anyShown=found;for(View root:new ArrayList<>(WINDOWS.keySet()))if(root!=null)root.post(()->repaint(root));}
        return found;
    }
    private static void repaint(View view){view.invalidate();if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)repaint(group.getChildAt(i));}}
    static boolean open(View root){
        Observer observer=WINDOWS.get(root);View sheet=observer==null?null:observer.sheet.get();
        if(sheet==null || !sheet.isAttachedToWindow() || !sheet.isShown())return false;
        float alpha=1f;for(View view=sheet;view!=null;view=view.getParent() instanceof View?(View)view.getParent():null)alpha*=view.getAlpha();
        if(alpha<.05f)return false;
        Rect visible=new Rect();if(!sheet.getGlobalVisibleRect(visible))return false;
        int[] position=new int[2];root.getLocationOnScreen(position);
        return visible.intersect(position[0],position[1],position[0]+root.getWidth(),position[1]+root.getHeight())
                && visible.height()>root.getHeight()*.08f;
    }
    static void attach(Activity activity){
        String name=activity.getClass().getName();if(!name.endsWith(".SplashActivity") && !name.endsWith(".MainActivity"))return;
        View root=activity.getWindow().getDecorView();
        Observer observer=WINDOWS.get(root);
        if(observer==null){observer=new Observer(root);WINDOWS.put(root,observer);root.setTag(WATCH,observer);}
        observer.schedule();
    }
    private static final class Original {
        final Drawable background;final ViewOutlineProvider outline;final boolean clipped;
        final int padL,padT,padR,padB;
        Original(View view){
            background=view.getBackground();outline=view.getOutlineProvider();clipped=view.getClipToOutline();
            padL=view.getPaddingLeft();padT=view.getPaddingTop();padR=view.getPaddingRight();padB=view.getPaddingBottom();
        }
        void restore(View view){
            view.setBackground(background);view.setOutlineProvider(outline);view.setClipToOutline(clipped);
            view.setPadding(padL,padT,padR,padB);
            GlassBackdrop.unscene(view);
        }
    }
    private static final class Observer implements ViewTreeObserver.OnGlobalLayoutListener,ViewTreeObserver.OnScrollChangedListener,View.OnAttachStateChangeListener {
        final WeakReference<View> root;
        final WeakHashMap<View,Original> originals=new WeakHashMap<>();
        WeakReference<View> nativeWindow=new WeakReference<>(null);
        WeakReference<View> sheet=new WeakReference<>(null);
        boolean queued,applying;String appearance="";
        /** TikTok writes the sheet's title in light letters on its dark theme and dark ones on its light theme. */
        boolean lightWords=true;
        private final Runnable applyLater=()->{queued=false;apply();};
        Observer(View view){
            root=new WeakReference<>(view);ViewTreeObserver tree=view.getViewTreeObserver();tree.addOnGlobalLayoutListener(this);tree.addOnScrollChangedListener(this);view.addOnAttachStateChangeListener(this);
        }
        @Override public void onGlobalLayout(){schedule();}
        @Override public void onScrollChanged(){schedule();}
        void schedule(){View view=root.get();if(!queued && !applying && view!=null){queued=true;view.postDelayed(applyLater,32);}}
        Original remember(View view){Original saved=originals.get(view);if(saved==null){saved=new Original(view);originals.put(view,saved);}return saved;}
        void background(View view,Drawable drawable){remember(view);if(view.getBackground()!=drawable)view.setBackground(drawable);}
        void clear(View view){if(view.getBackground()!=null && !(view.getBackground() instanceof Surface) && !(view.getBackground() instanceof ThreadLine))background(view,null);}
        void restore(){for(View view:new ArrayList<>(originals.keySet()))if(view!=null)originals.get(view).restore(view);originals.clear();}
        void apply(){
            View top=root.get();if(top==null || !top.isAttachedToWindow() || applying)return;
            applying=true;
            try{
                boolean enabled=enabled();
                View heading=null;View found=nativeWindow.get();if(found!=null)heading=found.findViewById(HEADER_TITLE);
                if(heading instanceof android.widget.TextView)lightWords=NavBar.bright(((android.widget.TextView)heading).getCurrentTextColor())>.5f;
                String style=Design.key()+":"+enabled+":"+Design.pageColour(top.getContext())+":"+Accent.colour()+":"+lightWords;
                if(!style.equals(appearance)){restore();appearance=style;}
                if(!enabled)return;
                View window=nativeWindow.get();
                if(window==null || !window.isAttachedToWindow()){window=top.findViewById(WINDOW);nativeWindow=new WeakReference<>(window);}
                if(window==null || !window.isShown())return;
                View title=window.findViewById(HEADER_TITLE);if(title==null)return;
                View panel=title;
                for(int i=0;i<8 && panel!=null && panel.getId()!=PANEL;i++)panel=panel.getParent() instanceof View?(View)panel.getParent():null;
                if(panel==null || panel.getHeight()<1)return;
                sheet=new WeakReference<>(panel);
                if(!(panel.getBackground() instanceof Surface)){
                    background(panel,new Surface(panel,Surface.SHEET,this));
                    remember(panel);
                    panel.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View view,Outline outline){float dp=view.getResources().getDisplayMetrics().density;outline.setRoundRect(0,0,view.getWidth(),view.getHeight()+Math.round(32*dp),Design.style().sheet*dp);}});
                    panel.setClipToOutline(true);GlassBackdrop.scene(panel);
                }
                dress(panel,panel,0,new int[]{1800});
            }catch(Throwable error){Diary.note("comment surface: "+error.getClass().getSimpleName());}
            finally{applying=false;}
        }
        void dress(View view,View panel,int depth,int[] budget){
            if(depth>35 || budget[0]--<=0 || view.getVisibility()!=View.VISIBLE)return;
            int id=view.getId();float dp=view.getResources().getDisplayMetrics().density;
            if(view!=panel && view instanceof ViewGroup && view.getWidth()>panel.getWidth()*.72f
                    && id!=ROW && !(view.getBackground() instanceof Surface))clear(view);
            if(id==ROW && view instanceof ViewGroup){
                View name=view.findViewById(NAME);
                boolean reply=name!=null && name.getLeft()>view.getWidth()*.20f;
                if(reply && !(view.getBackground() instanceof ThreadLine))background(view,new ThreadLine(view,this));
                else if(!reply && view.getBackground() instanceof ThreadLine)background(view,null);
            }
            if(id==INPUT && !(view.getBackground() instanceof Surface))background(view,new Surface(view,Surface.INPUT,this));
            if(id==0x7f0a96e1 || id==0x7f0a185c){
                View target=view.getParent() instanceof View?(View)view.getParent():null;
                if(target!=null){
                    if(!(target.getBackground() instanceof Surface))background(target,new Surface(target,Surface.ACTION,this));
                    int ph=Math.round(12*dp),pv=Math.round(5*dp);
                    if(target.getPaddingLeft()<ph || target.getPaddingRight()<ph || target.getPaddingTop()<pv || target.getPaddingBottom()<pv){
                        remember(target);
                        target.setPadding(Math.max(target.getPaddingLeft(),ph),Math.max(target.getPaddingTop(),pv),
                                Math.max(target.getPaddingRight(),ph),Math.max(target.getPaddingBottom(),pv));
                    }
                }
            }
            if(Design.fluent() && ((id==0x7f0a8b3e && view.getParent() instanceof View && ((View)view.getParent()).getId()==0x7f0a8d9e) || id==0x7f0a0a4e) && !(view.getBackground() instanceof Surface))background(view,new Surface(view,Surface.ACTION,this));
            if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)dress(group.getChildAt(i),panel,depth+1,budget);}
        }
        @Override public void onViewDetachedFromWindow(View view){view.removeCallbacks(applyLater);ViewTreeObserver tree=view.getViewTreeObserver();if(tree.isAlive()){tree.removeOnGlobalLayoutListener(this);tree.removeOnScrollChangedListener(this);}view.removeOnAttachStateChangeListener(this);WINDOWS.remove(view);originals.clear();}
        @Override public void onViewAttachedToWindow(View view){}
    }
    private static final class Surface extends Drawable {
        static final int SHEET=0,INPUT=1,ACTION=2;
        final WeakReference<View> owner;final int kind;final RectF rect=new RectF();
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();final float[] corners=new float[8];
        final WeakReference<Observer> watcher;
        private boolean pressed;
        Surface(View view,int kind,Observer watcher){owner=new WeakReference<>(view);this.kind=kind;this.watcher=new WeakReference<>(watcher);}
        private int page(View view){
            Observer seen=watcher.get();boolean dark=seen==null?Themes.isDark():seen.lightWords;
            int page=Design.pageColour(view.getContext());
            if((NavBar.bright(page)<.5f)!=dark)page=dark?0xFF121212:0xFFFFFFFF;
            return page|0xFF000000;
        }
        @Override public boolean isStateful(){return kind==ACTION;}
        @Override protected boolean onStateChange(int[] state){
            boolean now=false;
            for(int s:state)if(s==android.R.attr.state_pressed){now=true;break;}
            if(now==pressed)return false;
            pressed=now;invalidateSelf();return true;
        }
        @Override public void draw(Canvas canvas){
            View view=owner.get();if(view==null)return;rect.set(getBounds());float dp=view.getResources().getDisplayMetrics().density;
            int page=page(view);boolean dark=NavBar.bright(page)<.5f;
            boolean m3=!Design.frosted();
            boolean sheet=kind==SHEET;
            int colour;
            if(m3){
                colour=sheet?Design.m3SurfaceLow(dark):kind==INPUT?Design.m3SurfaceHighest(dark):Design.m3SurfaceHigh(dark);
            }else{
                int card=Expressive.mix(page,dark?0xffffffff:0xff000000,Design.style().cardLift);
                colour=sheet?card:blend(card,Accent.colour(),.12f);
            }
            float radius=sheet?Design.style().sheet*dp:Math.min((kind==ACTION?16f:Design.style().small)*dp,rect.height()/2f);
            int own=view.getId();
            boolean listed=own!=CommentStyle.INPUT && own!=0x7f0a8b3e && own!=0x7f0a0a4e;
            if(sheet || listed || !Design.draw(canvas,this,view,rect,radius,sheet?0:radius,colour,view.isPressed()?1:0)){
                paint.setColor(colour);
                corners[0]=corners[1]=corners[2]=corners[3]=radius;
                corners[4]=corners[5]=corners[6]=corners[7]=sheet?0:radius;
                path.reset();path.addRoundRect(rect,corners,Path.Direction.CW);canvas.drawPath(path,paint);
                if(m3 && kind==ACTION && (pressed || view.isPressed())){
                    paint.setColor((Design.m3OnSurface(dark)&0x00FFFFFF)|0x1A000000);
                    canvas.drawPath(path,paint);
                }
            }
            if(sheet){
                paint.setColor(m3?((Design.m3OnSurfaceVariant(dark)&0x00FFFFFF)|0x66000000):(dark?0x608f9a95:0x60717c76));
                float x=rect.centerX();
                canvas.drawRoundRect(x-16*dp,rect.top+8*dp,x+16*dp,rect.top+12*dp,2*dp,2*dp,paint);
            }
        }
        private static int blend(int base,int accent,float amount){return Color.rgb(Math.round(Color.red(base)*(1-amount)+Color.red(accent)*amount),Math.round(Color.green(base)*(1-amount)+Color.green(accent)*amount),Math.round(Color.blue(base)*(1-amount)+Color.blue(accent)*amount));}
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private static final class ThreadLine extends Drawable {
        final WeakReference<View> owner;final WeakReference<Observer> watcher;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ThreadLine(View view,Observer watcher){owner=new WeakReference<>(view);this.watcher=new WeakReference<>(watcher);paint.setStrokeCap(Paint.Cap.ROUND);}
        @Override public void draw(Canvas canvas){
            View view=owner.get();if(view==null)return;
            Observer seen=watcher.get();boolean dark=seen==null?Themes.isDark():seen.lightWords;
            float dp=view.getResources().getDisplayMetrics().density;
            paint.setColor(Design.m3OutlineVariant(dark));
            paint.setStrokeWidth(Math.max(1f,dp));
            float x=42*dp;
            canvas.drawLine(x,2*dp,x,Math.max(2*dp,getBounds().height()-2*dp),paint);
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
