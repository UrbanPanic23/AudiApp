package com.example.main;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.graphics.ColorUtils;

public class AnimatedBlobBackground extends View {

    private int colorBlob1 = Color.WHITE;
    private int colorBlob2 = Color.LTGRAY;
    private int colorFondo = Color.WHITE;

    private float blob1X = 0.25f;
    private float blob1Y = 0.20f;

    private float blob2X = 0.75f;
    private float blob2Y = 0.70f;

    private final Paint blobPaint =
            new Paint(Paint.ANTI_ALIAS_FLAG);

    private ValueAnimator anim1X, anim1Y, anim2X, anim2Y;

    private boolean fondoClaro = true;

    public AnimatedBlobBackground(Context c) {
        super(c);
        init();
    }

    public AnimatedBlobBackground(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    public AnimatedBlobBackground(Context c, AttributeSet a, int s) {
        super(c, a, s);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        startAnimation();
    }

    public void setColors(int fondoCover, int blobSecundario) {
        colorFondo = fondoAjustado(fondoCover);

        // Blob1: variante del fondo dominante (desplazado en brillo)
        colorBlob1 = blobDesdeFondo(fondoCover);

        // Blob2: color secundario diferente, saturado y visible
        colorBlob2 = blobSecundarioAjustado(blobSecundario);

        fondoClaro = ColorUtils.calculateLuminance(fondoCover) > 0.5;

        invalidate();
    }

    public void startAnimation() {
        stopAnimation();

        anim1X = makeAnim(0.10f, 0.55f, 9000);
        anim1Y = makeAnim(0.05f, 0.45f, 11000);

        anim2X = makeAnim(0.50f, 0.90f, 13000);
        anim2Y = makeAnim(0.45f, 0.90f, 7000);

        anim1X.addUpdateListener(a -> {
            blob1X = (float) a.getAnimatedValue();
            invalidate();
        });

        anim1Y.addUpdateListener(a -> {
            blob1Y = (float) a.getAnimatedValue();
            invalidate();
        });

        anim2X.addUpdateListener(a -> {
            blob2X = (float) a.getAnimatedValue();
            invalidate();
        });

        anim2Y.addUpdateListener(a -> {
            blob2Y = (float) a.getAnimatedValue();
            invalidate();
        });

        anim1X.start();
        anim1Y.start();
        anim2X.start();
        anim2Y.start();
    }

    public void stopAnimation() {
        if (anim1X != null) anim1X.cancel();
        if (anim1Y != null) anim1Y.cancel();
        if (anim2X != null) anim2X.cancel();
        if (anim2Y != null) anim2Y.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();

        if (w == 0 || h == 0) return;

        // Fondo base oscuro o claro según el cover
        canvas.drawColor(colorFondo);

        float blur = w * 0.30f;
        float r1   = w * 0.55f;
        float r2   = w * 0.50f;

        blobPaint.setMaskFilter(
                new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        );

        // Blob 1 — color derivado del fondo, grande, arriba-izquierda
        blobPaint.setColor(colorBlob1);
        canvas.drawCircle(blob1X * w, blob1Y * h, r1, blobPaint);

        // Blob 2 — color secundario vibrante, abajo-derecha
        blobPaint.setColor(colorBlob2);
        canvas.drawCircle(blob2X * w, blob2Y * h, r2, blobPaint);

        blobPaint.setMaskFilter(null);

        // Overlay suave para unificar
        if (fondoClaro) {
            blobPaint.setColor(Color.argb(25, 255, 255, 255));
        } else {
            blobPaint.setColor(Color.argb(40, 0, 0, 0));
        }

        canvas.drawRect(0, 0, w, h, blobPaint);
    }

    private ValueAnimator makeAnim(float from, float to, int duration) {
        ValueAnimator a = ValueAnimator.ofFloat(from, to);
        a.setDuration(duration);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setInterpolator(new LinearInterpolator());
        return a;
    }

    /**
     * Fondo base: versión muy oscurecida o aclarada del color dominante
     * para que los blobs siempre destaquen sobre él.
     */
    private int fondoAjustado(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        boolean claro = ColorUtils.calculateLuminance(color) > 0.5;
        hsv[2] = claro ? Math.max(0.70f, hsv[2] - 0.20f) : Math.min(0.25f, hsv[2] + 0.05f);
        return Color.HSVToColor(hsv);
    }

    /**
     * Blob 1: derivado del fondo pero más saturado y brillante para que se vea.
     */
    private int blobDesdeFondo(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        boolean claro = ColorUtils.calculateLuminance(color) > 0.5;
        hsv[1] = Math.min(1f, hsv[1] + 0.20f);
        hsv[2] = claro ? Math.min(1f, hsv[2] + 0.10f) : Math.min(0.75f, hsv[2] + 0.30f);
        return Color.HSVToColor(hsv);
    }

    /**
     * Blob 2: color secundario con saturación y brillo garantizados para ser visible.
     */
    private int blobSecundarioAjustado(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, Math.max(0.60f, hsv[1]));
        hsv[2] = Math.min(0.90f, Math.max(0.45f, hsv[2]));
        return Color.HSVToColor(hsv);
    }
}
