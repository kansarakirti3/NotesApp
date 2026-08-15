package com.example.notesapp.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;

public class DiagonalSplitPreviewView extends View {

    private Paint basePaint;
    private Paint alphaPaint;
    private Path topLeftPath;
    private Path bottomRightPath;
    private RectF rectF = new RectF();

    private int baseColor = Color.parseColor("#30D158");
    private int opacityColor = Color.parseColor("#30D158");

    public DiagonalSplitPreviewView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        basePaint.setStyle(Paint.Style.FILL);

        alphaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        alphaPaint.setStyle(Paint.Style.FILL);

        topLeftPath = new Path();
        bottomRightPath = new Path();
    }

    public void setColors(int baseColor, int opacityColor) {
        this.baseColor = baseColor;
        this.opacityColor = opacityColor;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rectF.set(0, 0, w, h);

        topLeftPath.reset();
        topLeftPath.moveTo(0, 0);
        topLeftPath.lineTo(w, 0);
        topLeftPath.lineTo(0, h);
        topLeftPath.close();

        bottomRightPath.reset();
        bottomRightPath.moveTo(w, 0);
        bottomRightPath.lineTo(w, h);
        bottomRightPath.lineTo(0, h);
        bottomRightPath.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        basePaint.setColor(baseColor);
        alphaPaint.setColor(opacityColor);

        canvas.save();
        Path clipPath = new Path();
        clipPath.addRoundRect(rectF, 24f, 24f, Path.Direction.CW);
        canvas.clipPath(clipPath);

        // Draw top-left triangle (Solid base color)
        canvas.drawPath(topLeftPath, basePaint);

        // Draw bottom-right triangle (Opacity color)
        canvas.drawPath(bottomRightPath, alphaPaint);

        canvas.restore();
    }
}
