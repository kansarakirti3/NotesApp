package com.example.notesapp.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import androidx.annotation.Nullable;

public class DrawingColorWheelView extends View {

    private Paint ringPaint;
    private Paint centerPaint;
    private Paint valPaint;
    private Paint indicatorPaint;
    private RectF ringRect = new RectF();
    private RectF centerSquareRect = new RectF();

    private float[] currentHsv = new float[]{120f, 1f, 1f}; // Default green
    private OnColorChangedListener listener;

    private boolean isDraggingRing = false;
    private boolean isDraggingSquare = false;

    public interface OnColorChangedListener {
        void onColorChanged(int color);
    }

    public DrawingColorWheelView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);

        centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        indicatorPaint.setStyle(Paint.Style.STROKE);
        indicatorPaint.setStrokeWidth(4f);
        indicatorPaint.setColor(Color.WHITE);
    }

    public void setOnColorChangedListener(OnColorChangedListener listener) {
        this.listener = listener;
    }

    public void setColor(int color) {
        Color.colorToHSV(color, currentHsv);
        invalidate();
    }

    public int getColor() {
        return Color.HSVToColor(currentHsv);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h);
        float strokeWidth = size * 0.12f;
        ringPaint.setStrokeWidth(strokeWidth);

        float padding = strokeWidth / 2f + 16f;
        ringRect.set(padding, padding, size - padding, size - padding);

        int[] colors = new int[]{
            Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
        };
        SweepGradient sweepGradient = new SweepGradient(w / 2f, h / 2f, colors, null);
        ringPaint.setShader(sweepGradient);

        float squareHalf = size * 0.22f;
        centerSquareRect.set(w / 2f - squareHalf, h / 2f - squareHalf, w / 2f + squareHalf, h / 2f + squareHalf);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;

        // Draw Outer Rainbow Ring
        canvas.drawOval(ringRect, ringPaint);

        // Draw Ring Indicator
        double angleRad = Math.toRadians(currentHsv[0]);
        float ringRadius = ringRect.width() / 2f;
        float rx = cx + (float) (ringRadius * Math.cos(angleRad));
        float ry = cy + (float) (ringRadius * Math.sin(angleRad));

        canvas.drawCircle(rx, ry, ringPaint.getStrokeWidth() * 0.45f, indicatorPaint);

        // Draw Center Saturation & Value Square
        int pureHueColor = Color.HSVToColor(new float[]{currentHsv[0], 1f, 1f});
        LinearGradient satShader = new LinearGradient(
                centerSquareRect.left, centerSquareRect.top,
                centerSquareRect.right, centerSquareRect.top,
                Color.WHITE, pureHueColor, Shader.TileMode.CLAMP);
        centerPaint.setShader(satShader);
        canvas.drawRoundRect(centerSquareRect, 8f, 8f, centerPaint);

        LinearGradient valShader = new LinearGradient(
                centerSquareRect.left, centerSquareRect.top,
                centerSquareRect.left, centerSquareRect.bottom,
                Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP);
        valPaint.setShader(valShader);
        canvas.drawRoundRect(centerSquareRect, 8f, 8f, valPaint);

        // Draw Center Square Indicator
        float sx = centerSquareRect.left + currentHsv[1] * centerSquareRect.width();
        float sy = centerSquareRect.top + (1f - currentHsv[2]) * centerSquareRect.height();
        canvas.drawCircle(sx, sy, 12f, indicatorPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        float x = event.getX();
        float y = event.getY();
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                float dx = x - cx;
                float dy = y - cy;
                double dist = Math.sqrt(dx * dx + dy * dy);
                float ringRadius = ringRect.width() / 2f;
                float strokeW = ringPaint.getStrokeWidth();

                if (Math.abs(dist - ringRadius) <= strokeW * 0.8f) {
                    isDraggingRing = true;
                    isDraggingSquare = false;
                    updateHueFromTouch(dx, dy);
                } else if (centerSquareRect.contains(x, y)) {
                    isDraggingSquare = true;
                    isDraggingRing = false;
                    updateSatValFromTouch(x, y);
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (isDraggingRing) {
                    updateHueFromTouch(x - cx, y - cy);
                } else if (isDraggingSquare) {
                    updateSatValFromTouch(x, y);
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDraggingRing = false;
                isDraggingSquare = false;
                break;
        }
        return true;
    }

    private void updateHueFromTouch(float dx, float dy) {
        double angleDeg = Math.toDegrees(Math.atan2(dy, dx));
        if (angleDeg < 0) angleDeg += 360;
        currentHsv[0] = (float) angleDeg;
        invalidate();
        if (listener != null) listener.onColorChanged(getColor());
    }

    private void updateSatValFromTouch(float x, float y) {
        float clampedX = Math.max(centerSquareRect.left, Math.min(x, centerSquareRect.right));
        float clampedY = Math.max(centerSquareRect.top, Math.min(y, centerSquareRect.bottom));

        currentHsv[1] = (clampedX - centerSquareRect.left) / centerSquareRect.width();
        currentHsv[2] = 1f - (clampedY - centerSquareRect.top) / centerSquareRect.height();
        invalidate();
        if (listener != null) listener.onColorChanged(getColor());
    }
}
