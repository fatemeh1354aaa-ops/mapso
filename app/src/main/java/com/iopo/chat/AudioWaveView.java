package com.iopo.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import java.util.Random;

public final class AudioWaveView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private float[] levels = new float[36];

    public AudioWaveView(Context context) {
        super(context);
        init();
    }

    public AudioWaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AudioWaveView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint.setColor(0xFF9C27B0);
        paint.setStrokeWidth(dp(3));
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < levels.length; i++) levels[i] = 0.2f + random.nextFloat() * 0.8f;
    }

    public void setLevel(float level) {
        float bounded = Math.max(0f, Math.min(1f, level));
        System.arraycopy(levels, 1, levels, 0, levels.length - 1);
        levels[levels.length - 1] = Math.max(0.12f, bounded);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float centerY = getHeight() / 2f;
        float step = getWidth() / (float) levels.length;
        for (int i = 0; i < levels.length; i++) {
            float half = Math.max(dp(2), levels[i] * getHeight() * 0.44f);
            float x = i * step + step / 2f;
            canvas.drawLine(x, centerY - half, x, centerY + half, paint);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}