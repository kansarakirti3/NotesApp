package com.example.notesapp.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class DrawingCanvasView extends View {

    public static class StrokePath {
        public Path path;
        public Paint paint;
        public int color;
        public float strokeWidth;
        public boolean isEraser;
        public boolean isMarker;
        public List<float[]> points;

        public StrokePath(Path path, Paint paint, int color, float strokeWidth, boolean isEraser, boolean isMarker, List<float[]> points) {
            this.path = path;
            this.paint = paint;
            this.color = color;
            this.strokeWidth = strokeWidth;
            this.isEraser = isEraser;
            this.isMarker = isMarker;
            this.points = points;
        }
    }

    private Path currentPath;
    private List<float[]> currentPoints = new ArrayList<>();
    private Paint currentPaint;
    private int currentColor = Color.parseColor("#A855F7"); // Default purple
    private float currentStrokeWidth = 12f;
    private boolean isEraser = false;
    private boolean isMarker = false;

    private final List<StrokePath> paths = new ArrayList<>();
    private final List<StrokePath> undonePaths = new ArrayList<>();

    private Bitmap loadedBitmap = null;
    private OnFirstTouchListener firstTouchListener;
    private boolean hasTouched = false;

    public interface OnFirstTouchListener {
        void onFirstTouch();
    }

    public DrawingCanvasView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        currentPath = new Path();
        setupCurrentPaint();
    }

    private void setupCurrentPaint() {
        currentPaint = new Paint();
        currentPaint.setAntiAlias(true);
        currentPaint.setStyle(Paint.Style.STROKE);
        currentPaint.setStrokeJoin(Paint.Join.ROUND);
        currentPaint.setStrokeCap(Paint.Cap.ROUND);

        if (isEraser) {
            currentPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            currentPaint.setStrokeWidth(currentStrokeWidth * 2.5f);
        } else {
            currentPaint.setXfermode(null);
            currentPaint.setColor(currentColor);
            currentPaint.setStrokeWidth(currentStrokeWidth);
            if (isMarker) {
                currentPaint.setAlpha(130);
            } else {
                currentPaint.setAlpha(255);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int layer = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        if (loadedBitmap != null && !loadedBitmap.isRecycled()) {
            canvas.drawBitmap(loadedBitmap, 0, 0, null);
        }
        for (StrokePath sp : paths) {
            canvas.drawPath(sp.path, sp.paint);
        }
        if (currentPath != null && currentPaint != null) {
            canvas.drawPath(currentPath, currentPaint);
        }
        canvas.restoreToCount(layer);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        if (!hasTouched && firstTouchListener != null) {
            hasTouched = true;
            firstTouchListener.onFirstTouch();
        }

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                undonePaths.clear();
                currentPath = new Path();
                currentPoints = new ArrayList<>();
                currentPath.moveTo(x, y);
                currentPoints.add(new float[]{x, y});
                invalidate();
                break;
            case MotionEvent.ACTION_MOVE:
                currentPath.lineTo(x, y);
                if (currentPoints != null) currentPoints.add(new float[]{x, y});
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
                currentPath.lineTo(x, y);
                if (currentPoints != null) currentPoints.add(new float[]{x, y});
                paths.add(new StrokePath(currentPath, new Paint(currentPaint), currentColor, currentStrokeWidth, isEraser, isMarker, currentPoints));
                currentPath = new Path();
                currentPoints = new ArrayList<>();
                invalidate();
                break;
            default:
                return false;
        }
        return true;
    }

    public void setOnFirstTouchListener(OnFirstTouchListener listener) {
        this.firstTouchListener = listener;
    }

    public void setStrokeColor(int color) {
        isEraser = false;
        currentColor = color;
        setupCurrentPaint();
    }

    public int getCurrentColor() {
        return currentColor;
    }

    public void setStrokeWidth(float width) {
        this.currentStrokeWidth = width;
        setupCurrentPaint();
    }

    public void setPenMode() {
        isMarker = false;
        isEraser = false;
        setupCurrentPaint();
    }

    public void setMarkerMode() {
        isMarker = true;
        isEraser = false;
        setupCurrentPaint();
    }

    public void setEraserMode(boolean eraser) {
        isEraser = eraser;
        setupCurrentPaint();
    }

    public void undo() {
        if (!paths.isEmpty()) {
            undonePaths.add(paths.remove(paths.size() - 1));
            invalidate();
        }
    }

    public void redo() {
        if (!undonePaths.isEmpty()) {
            paths.add(undonePaths.remove(undonePaths.size() - 1));
            invalidate();
        }
    }

    public boolean hasDrawing() {
        return !paths.isEmpty() || (loadedBitmap != null && !loadedBitmap.isRecycled());
    }

    public Bitmap getCanvasBitmap() {
        if (getWidth() <= 0 || getHeight() <= 0) return null;
        Bitmap bitmap = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        draw(canvas);
        return bitmap;
    }

    public void loadBitmap(Bitmap bitmap) {
        if (bitmap != null) {
            this.loadedBitmap = bitmap;
            hasTouched = true;
            if (firstTouchListener != null) {
                firstTouchListener.onFirstTouch();
            }
            invalidate();
        }
    }

    public void clearCanvas() {
        paths.clear();
        undonePaths.clear();
        loadedBitmap = null;
        hasTouched = false;
        invalidate();
    }

    public String getStrokesAsJson() {
        try {
            org.json.JSONArray jArray = new org.json.JSONArray();
            for (StrokePath sp : paths) {
                org.json.JSONObject jObj = new org.json.JSONObject();
                jObj.put("color", sp.color);
                jObj.put("width", sp.strokeWidth);
                jObj.put("eraser", sp.isEraser);
                jObj.put("marker", sp.isMarker);
                org.json.JSONArray ptsArray = new org.json.JSONArray();
                if (sp.points != null) {
                    for (float[] pt : sp.points) {
                        org.json.JSONArray ptArr = new org.json.JSONArray();
                        ptArr.put((double) pt[0]);
                        ptArr.put((double) pt[1]);
                        ptsArray.put(ptArr);
                    }
                }
                jObj.put("points", ptsArray);
                jArray.put(jObj);
            }
            return jArray.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public boolean loadStrokesFromJson(String jsonStr) {
        if (jsonStr == null || jsonStr.trim().isEmpty()) return false;
        try {
            org.json.JSONArray jArray = new org.json.JSONArray(jsonStr);
            paths.clear();
            undonePaths.clear();
            for (int i = 0; i < jArray.length(); i++) {
                org.json.JSONObject jObj = jArray.getJSONObject(i);
                int color = jObj.optInt("color", Color.parseColor("#A855F7"));
                float width = (float) jObj.optDouble("width", 12.0);
                boolean eraser = jObj.optBoolean("eraser", false);
                boolean marker = jObj.optBoolean("marker", false);

                Paint paint = new Paint();
                paint.setAntiAlias(true);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeCap(Paint.Cap.ROUND);
                if (eraser) {
                    paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                    paint.setStrokeWidth(width * 2.5f);
                } else {
                    paint.setXfermode(null);
                    paint.setColor(color);
                    paint.setStrokeWidth(width);
                    if (marker) {
                        paint.setAlpha(130);
                    } else {
                        paint.setAlpha(255);
                    }
                }

                Path path = new Path();
                List<float[]> points = new ArrayList<>();
                org.json.JSONArray ptsArray = jObj.optJSONArray("points");
                if (ptsArray != null && ptsArray.length() > 0) {
                    for (int j = 0; j < ptsArray.length(); j++) {
                        org.json.JSONArray ptArr = ptsArray.getJSONArray(j);
                        float px = (float) ptArr.getDouble(0);
                        float py = (float) ptArr.getDouble(1);
                        points.add(new float[]{px, py});
                        if (j == 0) {
                            path.moveTo(px, py);
                        } else {
                            path.lineTo(px, py);
                        }
                    }
                }
                StrokePath sp = new StrokePath(path, paint, color, width, eraser, marker, points);
                paths.add(sp);
            }
            loadedBitmap = null;
            hasTouched = true;
            if (firstTouchListener != null) {
                firstTouchListener.onFirstTouch();
            }
            invalidate();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
