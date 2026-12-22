package com.iopo.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public final class AudioWaveView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] levels = new float[42];
    private boolean recording = false;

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
        paint.setColor(0xFF3390EC);
        paint.setStrokeWidth(dp(2.6f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setRecording(boolean active) {
        recording = active;
        invalidate();
    }

    public void setLevel(float level) {
        float bounded = Math.max(0.035f, Math.min(1f, (float) Math.sqrt(Math.max(0f, level))));
        System.arraycopy(levels, 1, levels, 0, levels.length - 1);
        levels[levels.length - 1] = bounded;
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        recording = false;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float centerY = getHeight() / 2f;
        float step = getWidth() / (float) levels.length;
        for (int i = 0; i < levels.length; i++) {
            float normalized = levels[i];
            float half = Math.max(dp(1.5f), normalized * getHeight() * 0.46f);
            float x = i * step + step / 2f;
            int color = recording && i >= levels.length - 5 ? 0xFF2478C8 : 0xFF3390EC;
            paint.setColor(color);
            canvas.drawLine(x, centerY - half, x, centerY + half, paint);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
