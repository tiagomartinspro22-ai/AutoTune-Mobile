package com.autotunemobile.app;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static com.autotunemobile.app.StudioUi.*;

/** Native focusable sliders retain keyboard and accessibility actions. */
final class StudioControls {
    static final class Dial extends SeekBar {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arc = new RectF();
        private final int tint;
        private float startY;
        private int origin;
        Dial(Context context, int color) {
            super(context);
            tint = color;
            setBackground(null);
            setThumb(null);
            setPadding(0,0,0,0);
            setFocusable(true);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (!isEnabled()) return false;
            switch(event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startY = event.getY();
                    origin = getProgress();
                    setPressed(true);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    break;
                case MotionEvent.ACTION_MOVE:
                    setProgress(StudioScale.drag(origin, getMax(), (startY - event.getY()) /
                            getResources().getDisplayMetrics().density));
                    break;
                case MotionEvent.ACTION_UP:
                    if (Math.abs(event.getY() - startY) < dp(getContext(),4) && origin == getProgress()) {
                        setProgress(origin + (event.getX() >= getWidth()/2f ? 1 : -1));
                    }
                    setPressed(false);
                    getParent().requestDisallowInterceptTouchEvent(false);
                    performClick();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    setPressed(false);
                    getParent().requestDisallowInterceptTouchEvent(false);
                    break;
                default: break;
            }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override protected synchronized void onDraw(Canvas c) {
            float x=getWidth()/2f, y=getHeight()/2f, r=Math.min(x,y)-dp(getContext(),7);
            if (r <= 0) return;
            float fraction = getProgress() / (float)Math.max(1,getMax());
            brush.setStyle(Paint.Style.FILL);
            brush.setColor(isPressed() || isFocused() ? 0xff403953 : 0xff262631);
            c.drawCircle(x,y,.78f*r,brush);
            arc.set(x-r,y-r,x+r,y+r);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeCap(Paint.Cap.ROUND);
            brush.setStrokeWidth(dp(getContext(),4));
            brush.setColor(0xff393847);
            c.drawArc(arc,135,270,false,brush);
            brush.setColor(tint);
            c.drawArc(arc,135,270*fraction,false,brush);
            c.save();
            c.rotate(225+270*fraction,x,y);
            brush.setColor(FG);
            brush.setStrokeWidth(dp(getContext(),2));
            c.drawLine(x,y-r*.35f,x,y-r*.65f,brush);
            c.restore();
        }
    }

    static final class PeakBar extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int segments;
        PeakBar(Context c) {
            super(c);
            setContentDescription("Niveau vocal instantané");
        }
        void sample(float peak) {
            int value = Math.round(StudioScale.meter(peak)*32);
            if (value != segments) {segments = value; invalidate();}
        }
        @Override protected void onDraw(Canvas c) {
            float step = getWidth()/32f;
            for (int i=0;i<32;i++) {
                ink.setColor(i>=segments ? 0xff343442 : i>=30 ? REC : i>=26 ? GOLD : MINT);
                c.drawRoundRect(step*i,0,step*(i+.73f),getHeight(),step*.18f,step*.18f,ink);
            }
        }
    }

    /** Let the parent swipe between channels. Lock vertical adjustment to the fader. */
    static final class Fader extends SeekBar {
        private float startX, startY;
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int accent;
        Fader(Context c,int color) {
            super(c); accent=color;
            setRotation(-90);
            setThumb(null); setBackground(null); setSplitTrack(false);
            setPadding(dp(c,13),0,dp(c,13),0);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            switch(event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX=event.getX(); startY=event.getY();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if(Math.abs(event.getY()-startY)>dp(getContext(),12)
                         && Math.abs(event.getX()-startX)<dp(getContext(),6))
                        getParent().requestDisallowInterceptTouchEvent(false);
                    break;
                default: break;
            }
            return super.onTouchEvent(event);
        }
        @Override protected synchronized void onDraw(Canvas c) {
            float s=getPaddingLeft(), e=getWidth()-getPaddingRight(), y=getHeight()*.5f;
            float v=s+(e-s)*getProgress()/Math.max(1f,getMax());
            ink.setStrokeWidth(Math.max(1,dp(getContext(),1)));
            for(int i=0;i<=20;i++){
                float x=s+(e-s)*i/20f, length=y*(i%5==0?.93f:.7f);
                ink.setColor(i%5==0?0xff737285:0xff41414e);
                c.drawLine(x,y-length,x,y+length,ink);
            }
            ink.setColor(BG);
            c.drawRoundRect(s-5,y*.7f,e+5,y*1.3f,6,6,ink);
            ink.setColor(accent);
            c.drawRoundRect(s,y*.92f,v,y*1.08f,3,3,ink);
            float w=dp(getContext(),9);
            ink.setColor(isPressed() || isFocused() ? accent : 0xffedecf8);
            c.drawRoundRect(v-w,y*.22f,v+w,y*1.78f,w*.38f,w*.38f,ink);
            ink.setColor(BG);
            ink.setStrokeWidth(dp(getContext(),2));
            c.drawLine(v,y*.27f,v,y*1.73f,ink);
        }
    }
}
