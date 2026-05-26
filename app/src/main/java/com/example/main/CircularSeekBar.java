package com.example.main;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.res.ResourcesCompat;

public class CircularSeekBar extends View {

    public interface OnProgressChangeListener {
        void onProgressChanged(CircularSeekBar bar, int progress, boolean fromUser);
    }

    private static final float START_ANGLE = -90f;
    private static final float SWEEP_MAX   = 360f;

    private final Paint paintTrack    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintProgress = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF oval = new RectF();

    private int max      = 100;
    private int progress = 0;

    private float strokeWidth = 10f;

    private int colorAccent = Color.BLACK;
    private int colorTrack  = Color.argb(60, 0, 0, 0);

    private Drawable thumbDrawable;
    private int thumbHalfSize;

    private boolean isPressed = false;

    private OnProgressChangeListener listener;

    public CircularSeekBar(Context c) { super(c); init(); }
    public CircularSeekBar(Context c, AttributeSet a) { super(c, a); init(); }
    public CircularSeekBar(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        paintTrack.setStyle(Paint.Style.STROKE);
        paintTrack.setStrokeCap(Paint.Cap.BUTT);

        paintProgress.setStyle(Paint.Style.STROKE);
        paintProgress.setStrokeCap(Paint.Cap.ROUND);

        thumbDrawable = ResourcesCompat.getDrawable(
                getResources(), R.drawable.seekbar_thumb_selector, null);

        float density = getContext().getResources().getDisplayMetrics().density;
        thumbHalfSize = (int) (17f * density); 
    }

    public void setMax(int max) { 
        this.max = Math.max(1, max); // Evitar división por cero
        invalidate(); 
    }
    public int getMax() { return max; }

    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(progress, max));
        invalidate();
    }
    public int getProgress() { return progress; }

    public void setColorFilter(int color, PorterDuff.Mode mode) {
        colorAccent = color;
        colorTrack  = Color.argb(60,
                Color.red(color), Color.green(color), Color.blue(color));
        if (thumbDrawable != null) {
            thumbDrawable.setColorFilter(color, mode);
        }
        invalidate();
    }

    public void setColor(int color) {
        setColorFilter(color, PorterDuff.Mode.SRC_IN);
    }

    public void setOnProgressChangeListener(OnProgressChangeListener l) {
        this.listener = l;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float density = getContext().getResources().getDisplayMetrics().density;
        strokeWidth   = 5f * density;
        thumbHalfSize = (int) (17f * density);

        float pad = strokeWidth / 2f + thumbHalfSize + 2f;
        oval.set(pad, pad, w - pad, h - pad);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        paintTrack.setStrokeWidth(strokeWidth);
        paintTrack.setColor(colorTrack);
        canvas.drawArc(oval, START_ANGLE, SWEEP_MAX, false, paintTrack);

        float sweep = (max > 0) ? (progress / (float) max) * SWEEP_MAX : 0;
        paintProgress.setStrokeWidth(strokeWidth);
        paintProgress.setColor(colorAccent);
        canvas.drawArc(oval, START_ANGLE, sweep, false, paintProgress);

        if (thumbDrawable != null) {
            float thumbAngleRad = (float) Math.toRadians(START_ANGLE + sweep);
            float cx = oval.centerX() + (oval.width()  / 2f) * (float) Math.cos(thumbAngleRad);
            float cy = oval.centerY() + (oval.height() / 2f) * (float) Math.sin(thumbAngleRad);

            thumbDrawable.setState(isPressed
                    ? new int[]{android.R.attr.state_pressed}
                    : new int[]{});

            int left   = (int) (cx - thumbHalfSize);
            int top    = (int) (cy - thumbHalfSize);
            int right  = (int) (cx + thumbHalfSize);
            int bottom = (int) (cy + thumbHalfSize);
            thumbDrawable.setBounds(left, top, right, bottom);
            thumbDrawable.draw(canvas);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        float x = event.getX() - oval.centerX();
        float y = event.getY() - oval.centerY();

        double angle = Math.toDegrees(Math.atan2(y, x)) - START_ANGLE;
        if (angle < 0) angle += 360;
        if (angle > 360) angle -= 360;

        int newProgress = (int) Math.round((angle / SWEEP_MAX) * max);
        newProgress = Math.max(0, Math.min(newProgress, max));

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                isPressed = true;
                setProgress(newProgress);
                if (listener != null) listener.onProgressChanged(this, newProgress, true);
                break;
            case MotionEvent.ACTION_MOVE:
                setProgress(newProgress);
                if (listener != null) listener.onProgressChanged(this, newProgress, true);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isPressed = false;
                invalidate();
                break;
        }
        return true;
    }
}
