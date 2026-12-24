package com.imparatorluk.oyun;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Giris ekrani icin ozel cizilmis atmosferik Imparatorluk Kita & Kale afisi!
 */
public class HeroBannerView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private float phase = 0f;
    private boolean running = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            phase += 0.05f;
            if (phase > 628f) phase = 0f;
            invalidate();
            postDelayed(this, 45);
        }
    };

    public HeroBannerView(Context context) { super(context); }
    public HeroBannerView(Context context, AttributeSet attrs) { super(context, attrs); }
    public HeroBannerView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        removeCallbacks(tick);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Gece gokyuzu gradyani
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.rgb(16, 24, 48), Color.rgb(42, 26, 46), Shader.TileMode.CLAMP));
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, 16f, 16f, paint);
        paint.setShader(null);

        // Yildizlar ve suzulen altin kivilcimlar
        for (int i = 0; i < 18; i++) {
            float sx = ((i * 73 + 29) % 100) * w / 100f;
            float sy = ((i * 41 + 13) % 62) * h / 100f;
            int a = (int) (110 + 110 * Math.sin(phase * 1.4f + i));
            paint.setColor(Color.argb(a, 255, 225, 130));
            canvas.drawCircle(sx, sy, 2.2f + (i % 3), paint);
        }

        // Altin dolunay / imparatorluk gunesi
        float mx = w * 0.50f;
        float my = h * 0.44f;
        paint.setColor(Color.argb(40, 226, 190, 107));
        canvas.drawCircle(mx, my, h * 0.42f, paint);
        paint.setColor(Color.argb(85, 226, 190, 107));
        canvas.drawCircle(mx, my, h * 0.28f, paint);

        // Uzak dag siluetleri
        paint.setColor(Color.rgb(22, 30, 52));
        path.reset();
        path.moveTo(0, h);
        path.lineTo(w * 0.14f, h * 0.46f);
        path.lineTo(w * 0.30f, h * 0.72f);
        path.lineTo(w * 0.50f, h * 0.42f);
        path.lineTo(w * 0.72f, h * 0.70f);
        path.lineTo(w * 0.86f, h * 0.44f);
        path.lineTo(w, h * 0.78f);
        path.lineTo(w, h);
        path.close();
        canvas.drawPath(path, paint);

        // Merkez Kale Silueti
        paint.setColor(Color.rgb(12, 16, 30));
        float cx = w * 0.50f;
        float cw = h * 0.95f;
        canvas.drawRect(cx - cw * 0.45f, h * 0.48f, cx + cw * 0.45f, h, paint);
        canvas.drawRect(cx - cw * 0.56f, h * 0.32f, cx - cw * 0.32f, h, paint);
        canvas.drawRect(cx + cw * 0.32f, h * 0.32f, cx + cw * 0.56f, h, paint);
        canvas.drawRect(cx - cw * 0.14f, h * 0.24f, cx + cw * 0.14f, h, paint);

        // Parlayan kale pencereleri
        paint.setColor(Color.rgb(255, 205, 85));
        canvas.drawRect(cx - cw * 0.47f, h * 0.44f, cx - cw * 0.41f, h * 0.56f, paint);
        canvas.drawRect(cx + cw * 0.41f, h * 0.44f, cx + cw * 0.47f, h * 0.56f, paint);
        canvas.drawRect(cx - cw * 0.04f, h * 0.36f, cx + cw * 0.04f, h * 0.50f, paint);

        // Altin cerceve
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.rgb(201, 162, 77));
        rect.set(2, 2, w - 2, h - 2);
        canvas.drawRoundRect(rect, 16f, 16f, paint);
    }
}
