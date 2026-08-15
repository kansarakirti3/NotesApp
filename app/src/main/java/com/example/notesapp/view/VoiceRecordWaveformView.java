package com.example.notesapp.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;

public class VoiceRecordWaveformView extends View {

    private Paint barPaint;
    private Paint cursorPaint;
    private Paint dotPaint;

    private final float[] amplitudes = new float[120];
    private boolean isRecording = false;
    private boolean isPaused = false;
    private float latestTargetAmp = 0.5f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable updateRunnable;

    public VoiceRecordWaveformView(Context context) {
        super(context);
        init();
    }

    public VoiceRecordWaveformView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public VoiceRecordWaveformView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        barPaint.setColor(Color.WHITE);
        barPaint.setStrokeWidth(dpToPx(2.5f));
        barPaint.setStrokeCap(Paint.Cap.ROUND);

        cursorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cursorPaint.setColor(Color.parseColor("#FFC107")); // Vibrant yellow
        cursorPaint.setStrokeWidth(dpToPx(2.5f));
        cursorPaint.setStrokeCap(Paint.Cap.ROUND);

        dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(Color.parseColor("#555562")); // Muted dots for future timeline

        for (int i = 0; i < amplitudes.length; i++) {
            amplitudes[i] = 0.05f;
        }

        updateRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording && !isPaused) {
                    // Shift left
                    for (int i = amplitudes.length - 1; i > 0; i--) {
                        amplitudes[i] = amplitudes[i - 1];
                    }
                    // Generate organic waveform height based on voice input / natural speaking cadence
                    float randomVariance = 0.4f + (float) Math.random() * 0.7f;
                    float newAmp = latestTargetAmp * randomVariance;
                    if (Math.random() < 0.25) newAmp *= 0.3f; // periodic cadence pause
                    amplitudes[0] = Math.max(0.06f, Math.min(0.95f, newAmp));

                    invalidate();
                    handler.postDelayed(this, 75);
                }
            }
        };
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float width = getWidth();
        float height = getHeight();
        float centerY = height / 2f;
        float centerX = width / 2f;

        // 1. Draw future unrecorded timeline (dots to the right of center)
        float dotSpacing = dpToPx(6f);
        for (float x = centerX + dpToPx(8f); x < width; x += dotSpacing) {
            canvas.drawCircle(x, centerY, dpToPx(1f), dotPaint);
        }

        // 2. Draw recorded waveform bars (to the left of center)
        float barSpacing = dpToPx(5.5f);
        float maxHalfH = (height - dpToPx(12f)) / 2f;

        for (int i = 0; i < amplitudes.length; i++) {
            float x = centerX - dpToPx(6f) - (i * barSpacing);
            if (x < 0) break;

            float amp = amplitudes[i];
            float halfH = Math.max(dpToPx(2.5f), maxHalfH * amp);
            canvas.drawLine(x, centerY - halfH, x, centerY + halfH, barPaint);
        }

        // 3. Draw center yellow indicator cursor
        float cursorHalfH = Math.min(height / 2f - dpToPx(4f), dpToPx(26f));
        canvas.drawLine(centerX, centerY - cursorHalfH, centerX, centerY + cursorHalfH, cursorPaint);
    }

    public void startRecording() {
        isRecording = true;
        isPaused = false;
        handler.removeCallbacks(updateRunnable);
        handler.post(updateRunnable);
    }

    public void pauseRecording() {
        isPaused = true;
        handler.removeCallbacks(updateRunnable);
        invalidate();
    }

    public void resumeRecording() {
        isPaused = false;
        handler.removeCallbacks(updateRunnable);
        handler.post(updateRunnable);
    }

    public void stopRecording() {
        isRecording = false;
        isPaused = false;
        handler.removeCallbacksAndMessages(null);
        invalidate();
    }

    public boolean isPaused() {
        return isPaused;
    }

    public void setAudioLevel(float rmsdB) {
        // Translate rmsdB (usually -2 to 10+) into 0.1 to 0.95 target amplitude
        float normalized = (rmsdB + 2f) / 10f;
        latestTargetAmp = Math.max(0.15f, Math.min(0.9f, normalized));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacksAndMessages(null);
    }
}
