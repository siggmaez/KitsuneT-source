package cat.narezany.kitsunet;

import android.app.Dialog;
import android.content.Context;
import android.view.View;
import android.view.WindowManager;

/** One motion lifecycle for buttons, back, and outside taps. */
final class SheetDialog extends Dialog {
    private final Context owner;
    private final boolean centered;
    private View surface;
    private View sheetCard;
    private View sheetRoot;
    private android.animation.ValueAnimator backdrop;
    private float dim;
    private boolean closing;
    private Runnable entrance;
    private boolean dragAllowed=true;
    private final SheetDrag drag=new SheetDrag();
    private float dragOrigin;

    SheetDialog(Context context) { this(context, false); }
    SheetDialog(Context context, boolean centered) {
        super(context); owner = context; this.centered = centered;
    }

    @Override public void setContentView(View view) {
        if (centered || Design.frosted() || view == null) {
            sheetCard = null;
            sheetRoot = null;
            super.setContentView(view);
            return;
        }
        sheetCard = view;
        android.widget.FrameLayout root = new android.widget.FrameLayout(owner);
        root.setClickable(true);
        root.setFocusable(false);
        root.setOnClickListener(v -> { if (dragAllowed) cancel(); });
        view.setClickable(true);
        int screenW = owner.getResources().getDisplayMetrics().widthPixels;
        int maxW = Math.min(dp(640), screenW);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                maxW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL);
        root.addView(view, lp);
        final int baseBottom = view.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int nav = 0;
            int ime = 0;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                nav = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
                ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
            } else {
                nav = insets.getSystemWindowInsetBottom();
            }
            android.widget.FrameLayout.LayoutParams cur = (android.widget.FrameLayout.LayoutParams) view.getLayoutParams();
            if (ime > nav) {
                if (view.getPaddingBottom() != baseBottom) {
                    view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), baseBottom);
                }
                if (cur.bottomMargin != ime) {
                    cur.bottomMargin = ime;
                    view.setLayoutParams(cur);
                }
            } else {
                int wantPad = baseBottom + nav;
                if (view.getPaddingBottom() != wantPad) {
                    view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), wantPad);
                }
                if (cur.bottomMargin != 0) {
                    cur.bottomMargin = 0;
                    view.setLayoutParams(cur);
                }
            }
            return insets;
        });
        sheetRoot = root;
        super.setContentView(root, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override protected void onStart() {
        super.onStart();
        closing = false;
        if (getWindow() == null) return;
        Design.dialog(this, Skin.remembered(owner).card);
        getWindow().setWindowAnimations(0);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        boolean m3 = !Design.frosted();
        if (m3) {
            getWindow().getDecorView().setPadding(0, 0, 0, 0);
            if (!centered && sheetCard != null) {
                getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT);
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                        | WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
                getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    getWindow().setNavigationBarContrastEnforced(false);
                }
                boolean dark = Skin.remembered(owner).dark();
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    getWindow().setDecorFitsSystemWindows(false);
                    android.view.WindowInsetsController ctrl = getWindow().getInsetsController();
                    if (ctrl != null) {
                        int lightNav = android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        ctrl.setSystemBarsAppearance(dark ? 0 : lightNav, lightNav);
                    }
                } else {
                    int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                    if (!dark && android.os.Build.VERSION.SDK_INT >= 26) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                    getWindow().getDecorView().setSystemUiVisibility(flags);
                }
                if (sheetRoot != null) sheetRoot.requestApplyInsets();
            }
        }
        dim = getWindow().getAttributes().dimAmount;
        if (Motion.enabled(getContext())) shade(0f, dim, m3 && centered ? 220L : 280L);
        surface = sheetCard != null ? sheetCard : getWindow().getDecorView().findViewById(android.R.id.content);
        if (surface != null) {
            Fonts.applyTree(surface);
            if (Design.fluent()) installCaption();
            if (centered) {
                surface.setTranslationY(0f);
                if (m3 && Motion.enabled(getContext())) {
                    surface.setAlpha(0f);
                    surface.setScaleX(0.90f);
                    surface.setScaleY(0.90f);
                    surface.animate().alpha(1f).scaleX(1f).scaleY(1f)
                            .setDuration(240L).setInterpolator(Motion.EMPHASIZED).start();
                } else {
                    surface.setAlpha(Motion.enabled(getContext()) ? 0f : 1f);
                    if (Motion.enabled(getContext())) surface.animate().alpha(1f).setDuration(180L).start();
                }
            } else {
                entrance = Motion.rise(surface);
                installGrip();
            }
        }
    }

    @Override public void dismiss() { leave(false); }
    @Override public void cancel() { leave(true); }
    @Override public void setCanceledOnTouchOutside(boolean allow){super.setCanceledOnTouchOutside(allow);dragAllowed=allow;}

    private void installGrip(){
        android.widget.LinearLayout card = null;
        if (surface instanceof android.widget.LinearLayout) {
            card = (android.widget.LinearLayout) surface;
        } else if (surface instanceof android.view.ViewGroup) {
            android.view.ViewGroup content = (android.view.ViewGroup) surface;
            if (content.getChildCount() > 0 && content.getChildAt(0) instanceof android.widget.LinearLayout) {
                card = (android.widget.LinearLayout) content.getChildAt(0);
            }
        }
        if (card == null) return;
        final int tag=0x4D477269;
        if(card.findViewWithTag(Integer.valueOf(tag))!=null)return;
        android.widget.FrameLayout grip=new android.widget.FrameLayout(owner);grip.setTag(Integer.valueOf(tag));
        if(Design.fluent())return;
        boolean m3=!Design.frosted();
        if(m3){
            View handle=new View(owner);
            android.graphics.drawable.GradientDrawable pill=new android.graphics.drawable.GradientDrawable();
            pill.setCornerRadius(dp(2));
            pill.setColor((Design.m3OnSurfaceVariant(Skin.remembered(owner)) & 0xFFFFFF) | 0x66000000);
            handle.setBackground(pill);
            grip.addView(handle,new android.widget.FrameLayout.LayoutParams(dp(32),dp(4),android.view.Gravity.CENTER));
        }
        card.addView(grip,0,new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT,dp(m3?36:16)));
        grip.setContentDescription(Local.of("Потяните вниз, чтобы закрыть"));grip.setClickable(true);grip.setFocusable(true);grip.setOnClickListener(v->{if(dragAllowed)cancel();});
        grip.setOnTouchListener((v,event)->{
            if(!dragAllowed || closing || surface==null)return false;
            switch(event.getActionMasked()){
                case android.view.MotionEvent.ACTION_DOWN:
                    if(entrance!=null)surface.removeCallbacks(entrance);entrance=null;
                    if(backdrop!=null)backdrop.cancel();dragOrigin=Math.max(0,surface.getTranslationY());surface.animate().withEndAction(null).cancel();surface.setAlpha(1f);
                    drag.start(event.getRawY(),event.getEventTime());return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    float distance=dragOrigin+drag.move(event.getRawY(),event.getEventTime());surface.setTranslationY(Math.min(distance,surface.getHeight()));
                    if(getWindow()!=null)getWindow().setDimAmount(dim*(1f-0.6f*Math.min(1f,distance/Math.max(1,surface.getHeight()))));return true;
                case android.view.MotionEvent.ACTION_UP:
                    if(drag.release(surface.getHeight(),owner.getResources().getDisplayMetrics().density,event.getEventTime())){cancel();return true;}
                    settle();return true;
                case android.view.MotionEvent.ACTION_CANCEL:settle();return true;
                default:return true;
            }
        });
    }
    private boolean maximized;
    private int restoreWidth,restoreHeight;

    private void installCaption(){
        if(!(surface instanceof android.view.ViewGroup))return;
        android.view.ViewGroup content=(android.view.ViewGroup)surface;
        if(content.getChildCount()==0 || !(content.getChildAt(0) instanceof android.widget.LinearLayout))return;
        android.widget.LinearLayout card=(android.widget.LinearLayout)content.getChildAt(0);
        final int tag=0x4D474361;
        if(card.findViewWithTag(Integer.valueOf(tag))!=null)return;
        int ink=Skin.remembered(owner).text;
        android.widget.LinearLayout bar=new android.widget.LinearLayout(owner);
        bar.setTag(Integer.valueOf(tag));
        bar.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12),0,0,0);
        android.widget.ImageView mark=new android.widget.ImageView(owner);
        try{mark.setImageDrawable(owner.getPackageManager().getApplicationIcon(owner.getPackageName()));}catch(Throwable ignored){}
        bar.addView(mark,new android.widget.LinearLayout.LayoutParams(dp(16),dp(16)));
        android.widget.TextView title=new android.widget.TextView(owner);
        title.setText(caption(card));
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,12);
        title.setTextColor((ink&0xFFFFFF)|0xCC000000);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.widget.LinearLayout.LayoutParams grow=new android.widget.LinearLayout.LayoutParams(0,android.view.ViewGroup.LayoutParams.WRAP_CONTENT,1f);
        grow.leftMargin=dp(10);
        bar.addView(title,grow);
        bar.addView(new CaptionButton(owner,CaptionButton.MINIMIZE,ink,this::minimize),new android.widget.LinearLayout.LayoutParams(dp(46),dp(32)));
        bar.addView(new CaptionButton(owner,CaptionButton.MAXIMIZE,ink,this::toggleMaximize),new android.widget.LinearLayout.LayoutParams(dp(46),dp(32)));
        bar.addView(new CaptionButton(owner,CaptionButton.CLOSE,ink,this::cancel),new android.widget.LinearLayout.LayoutParams(dp(46),dp(32)));
        android.widget.LinearLayout.LayoutParams edge=new android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT,dp(32));
        edge.leftMargin=-card.getPaddingLeft();edge.rightMargin=-card.getPaddingRight();edge.topMargin=-card.getPaddingTop();edge.bottomMargin=dp(8);
        card.setClipToPadding(false);
        card.addView(bar,0,edge);
        final float[] grab=new float[4];
        bar.setOnTouchListener((v,event)->{
            if(getWindow()==null || maximized)return false;
            WindowManager.LayoutParams params=getWindow().getAttributes();
            switch(event.getActionMasked()){
                case android.view.MotionEvent.ACTION_DOWN:
                    grab[0]=event.getRawX();grab[1]=event.getRawY();grab[2]=params.x;grab[3]=params.y;return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    boolean fromBottom=(params.gravity&android.view.Gravity.VERTICAL_GRAVITY_MASK)==android.view.Gravity.BOTTOM;
                    boolean fromRight=(params.gravity&android.view.Gravity.HORIZONTAL_GRAVITY_MASK)==android.view.Gravity.RIGHT;
                    float dx=event.getRawX()-grab[0],dy=event.getRawY()-grab[1];
                    params.x=Math.round(grab[2]+(fromRight?-dx:dx));
                    params.y=Math.round(grab[3]+(fromBottom?-dy:dy));
                    getWindow().setAttributes(params);return true;
                default:return true;
            }
        });
    }

    private String caption(android.view.View view){
        String found=firstText(view,0);
        return found==null||found.trim().isEmpty()?"KitsuneT":found.trim();
    }

    private String firstText(android.view.View view,int depth){
        if(depth>8)return null;
        if(view instanceof android.widget.TextView && !(view instanceof android.widget.EditText) && !(view instanceof android.widget.Button)){
            CharSequence text=((android.widget.TextView)view).getText();
            if(text!=null && text.length()>0 && text.length()<60 && ((android.widget.TextView)view).getTextSize()>=dp(15))return text.toString().split("\n")[0];
        }
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){String inner=firstText(group.getChildAt(i),depth+1);if(inner!=null)return inner;}
        }
        return null;
    }

    private void minimize(){
        if(surface==null || closing || !Motion.enabled(owner)){cancel();return;}
        closing=true;
        if(getWindow()!=null)getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        shade(getWindow()==null?dim:getWindow().getAttributes().dimAmount,0f,200L);
        surface.setPivotX(surface.getWidth()/2f);surface.setPivotY(surface.getHeight());
        surface.animate().withEndAction(null).cancel();
        surface.animate().scaleX(.82f).scaleY(.82f).translationY(dp(48)).alpha(0f).setDuration(200L)
                .setInterpolator(new android.view.animation.PathInterpolator(0.4f,0f,1f,1f))
                .withEndAction(()->finishLeave(true)).start();
    }

    private void toggleMaximize(){
        if(getWindow()==null)return;
        WindowManager.LayoutParams params=getWindow().getAttributes();
        if(!maximized){
            restoreWidth=params.width;restoreHeight=params.height;
            params.width=WindowManager.LayoutParams.MATCH_PARENT;params.height=WindowManager.LayoutParams.MATCH_PARENT;
        }else{
            params.width=restoreWidth;params.height=restoreHeight;
        }
        maximized=!maximized;
        getWindow().setAttributes(params);
    }

    private static final class CaptionButton extends android.view.View{
        static final int MINIMIZE=0,MAXIMIZE=1,CLOSE=2;
        private final int kind,ink;
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        CaptionButton(Context context,int kind,int ink,Runnable action){
            super(context);this.kind=kind;this.ink=ink;
            setClickable(true);setFocusable(true);
            setContentDescription(kind==CLOSE?Local.of("Закрыть"):kind==MAXIMIZE?Local.of("Развернуть"):Local.of("Свернуть"));
            setOnClickListener(v->action.run());
        }
        @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),cx=w/2f,cy=h/2f,r=5f*d;
            boolean held=isPressed();
            if(held){
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(kind==CLOSE?0xFFC42B1C:(ink&0xFFFFFF)|0x18000000);
                canvas.drawRect(0,0,w,h,paint);
            }
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f,d*.9f));
            paint.setColor(held&&kind==CLOSE?0xFFFFFFFF:ink);
            if(kind==MINIMIZE)canvas.drawLine(cx-r,cy,cx+r,cy,paint);
            else if(kind==MAXIMIZE)canvas.drawRoundRect(cx-r,cy-r,cx+r,cy+r,1.5f*d,1.5f*d,paint);
            else{canvas.drawLine(cx-r,cy-r,cx+r,cy+r,paint);canvas.drawLine(cx-r,cy+r,cx+r,cy-r,paint);}
        }
    }

    private int dp(int n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
    private void settle(){
        if(surface==null)return;
        if(!Motion.enabled(owner)){surface.setTranslationY(0);if(getWindow()!=null)getWindow().setDimAmount(dim);return;}
        surface.animate().translationY(0).setDuration(220L).setInterpolator(new android.view.animation.PathInterpolator(0.2f,0f,0f,1f)).start();
        shade(getWindow()==null?dim:getWindow().getAttributes().dimAmount,dim,220L);
    }

    private void leave(final boolean cancelled) {
        boolean finishing = owner instanceof android.app.Activity
                && (((android.app.Activity)owner).isFinishing()
                || ((android.app.Activity)owner).isDestroyed());
        if (closing && !finishing) return;
        if (surface != null && entrance != null) surface.removeCallbacks(entrance);
        entrance = null;
        if (!isShowing() || surface == null || finishing || !Motion.enabled(getContext())) {
            finishLeave(cancelled);
            return;
        }
        closing = true;
        if (getWindow() != null) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        boolean m3Dialog = centered && !Design.frosted();
        shade(getWindow() == null ? dim : getWindow().getAttributes().dimAmount, 0f, m3Dialog ? 150L : 180L);
        surface.animate().withEndAction(null).cancel();
        if (m3Dialog) {
            surface.animate().scaleX(0.94f).scaleY(0.94f).alpha(0f)
                    .setDuration(150L)
                    .setInterpolator(Motion.IN)
                    .withEndAction(() -> finishLeave(cancelled)).start();
        } else {
            surface.animate().translationY(centered ? 0f : Design.fluent() ? dp(8) : Math.max(surface.getHeight(), 1)).alpha(0f)
                    .setDuration(180L)
                    .setInterpolator(new android.view.animation.PathInterpolator(0.4f, 0f, 1f, 1f))
                    .withEndAction(() -> finishLeave(cancelled)).start();
        }
    }

    private void finishLeave(boolean cancelled) {
        // Dialog.cancel() calls dismiss() virtually. Bypass our delayed path then.
        closing = false;
        if (surface != null) surface.animate().withEndAction(null).cancel();
        surface = null;
        try {
            if (cancelled) super.cancel(); else super.dismiss();
        } catch (IllegalArgumentException gone) {
            Diary.note("sheet: window already gone");
        }
    }

    private void shade(float from, float to, long duration) {
        if (backdrop != null) backdrop.cancel();
        if (getWindow() == null) return;
        getWindow().setDimAmount(from);
        backdrop = android.animation.ValueAnimator.ofFloat(from,to);
        backdrop.setDuration(duration);
        backdrop.addUpdateListener(a -> {
            // the sheet may have been taken off the screen between two frames of this
            try {
                if (getWindow() != null && isShowing()) getWindow().setDimAmount((Float)a.getAnimatedValue());
            } catch (IllegalArgumentException gone) {
                a.cancel();
            }
        });
        backdrop.start();
    }

    @Override protected void onStop() {
        if (backdrop != null) { backdrop.cancel(); backdrop = null; }
        if (getWindow() != null) getWindow().setDimAmount(dim);
        if (surface != null) {
            if (entrance != null) surface.removeCallbacks(entrance);
            surface.animate().withEndAction(null).cancel();
        }
        entrance = null;
        surface = null;
        super.onStop();
    }
}
