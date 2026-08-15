package com.example.notesapp.utils;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.OvershootInterpolator;
import androidx.recyclerview.widget.RecyclerView;

public class Card3DEffectHelper {

    private static final float CARD_TILT_ANGLE = 26.0f; // High tilt angle for dramatic 3D
    private static final float BUTTON_TILT_ANGLE = 32.0f; 
    private static final float LIFT_Z_DP = 28.0f; // Big 3D Z elevation shadow lift

    public static void enableUnclipped3D(View view) {
        if (view == null) return;
        ViewParent parent = view.getParent();
        while (parent instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) parent;
            vg.setClipChildren(false);
            vg.setClipToPadding(false);
            parent = vg.getParent();
        }
    }

    public static void apply3DTouchEffect(final View view) {
        if (view == null) return;

        final float density = view.getResources().getDisplayMetrics().density;
        final float liftPx = LIFT_Z_DP * density;

        // Set close 3D camera perspective distance so tilt is EXTREMELY visible & dramatic!
        view.setCameraDistance(3200 * density);

        view.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private boolean isMoved = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                enableUnclipped3D(v);
                int width = v.getWidth();
                int height = v.getHeight();
                if (width <= 0 || height <= 0) return false;

                float x = event.getX();
                float y = event.getY();

                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = x;
                        downY = y;
                        isMoved = false;
                        v.animate().cancel();
                        v.animate()
                         .scaleX(0.93f)
                         .scaleY(0.93f)
                         .translationZ(liftPx)
                         .setDuration(90)
                         .start();
                        updateTilt(v, x, y, width, height, CARD_TILT_ANGLE);
                        break;

                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(x - downX) > 12 || Math.abs(y - downY) > 12) {
                            isMoved = true;
                        }
                        updateTilt(v, x, y, width, height, CARD_TILT_ANGLE);
                        break;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().cancel();
                        v.animate()
                         .rotationX(0f)
                         .rotationY(0f)
                         .scaleX(1.0f)
                         .scaleY(1.0f)
                         .translationZ(4.0f * density)
                         .setDuration(380)
                         .setInterpolator(new OvershootInterpolator(1.8f))
                         .start();

                        if (!isMoved && event.getAction() == MotionEvent.ACTION_UP) {
                            v.performClick();
                        }
                        break;
                }
                return true;
            }
        });
    }

    public static void apply3DButtonEffect(final View button) {
        if (button == null) return;

        final float density = button.getResources().getDisplayMetrics().density;
        button.setCameraDistance(3000 * density);
        button.setElevation(10.0f * density);
        button.setTranslationZ(6.0f * density);

        button.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private boolean isMoved = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                enableUnclipped3D(v);
                int width = v.getWidth();
                int height = v.getHeight();
                if (width <= 0 || height <= 0) return false;

                float x = event.getX();
                float y = event.getY();

                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = x;
                        downY = y;
                        isMoved = false;
                        v.animate().cancel();
                        v.animate()
                         .scaleX(0.82f)
                         .scaleY(0.82f)
                         .translationZ(24.0f * density)
                         .setDuration(80)
                         .start();
                        updateTilt(v, x, y, width, height, BUTTON_TILT_ANGLE);
                        break;

                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(x - downX) > 10 || Math.abs(y - downY) > 10) {
                            isMoved = true;
                        }
                        updateTilt(v, x, y, width, height, BUTTON_TILT_ANGLE);
                        break;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().cancel();
                        v.animate()
                         .rotationX(0f)
                         .rotationY(0f)
                         .scaleX(1.0f)
                         .scaleY(1.0f)
                         .translationZ(6.0f * density)
                         .setDuration(350)
                         .setInterpolator(new OvershootInterpolator(2.4f))
                         .start();

                        if (!isMoved && event.getAction() == MotionEvent.ACTION_UP) {
                            v.performClick();
                        }
                        break;
                }
                return true;
            }
        });
    }

    public static void apply3DToButtons(View... views) {
        if (views == null) return;
        for (View v : views) {
            if (v != null) apply3DButtonEffect(v);
        }
    }

    private static void updateTilt(View v, float x, float y, int width, int height, float maxAngle) {
        float centerX = width / 2.0f;
        float centerY = height / 2.0f;

        float percentX = (x - centerX) / centerX;
        float percentY = (y - centerY) / centerY;

        percentX = Math.max(-1.0f, Math.min(1.0f, percentX));
        percentY = Math.max(-1.0f, Math.min(1.0f, percentY));

        float rotX = -percentY * maxAngle;
        float rotY = percentX * maxAngle;

        v.setRotationX(rotX);
        v.setRotationY(rotY);
    }

    public static void attach3DScrollEffect(RecyclerView recyclerView) {
        if (recyclerView == null) return;

        recyclerView.setClipChildren(false);
        recyclerView.setClipToPadding(false);

        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);

                int childCount = recyclerView.getChildCount();
                int rvHeight = recyclerView.getHeight();
                if (rvHeight <= 0) return;

                float density = recyclerView.getResources().getDisplayMetrics().density;
                int centerRv = rvHeight / 2;

                for (int i = 0; i < childCount; i++) {
                    View child = recyclerView.getChildAt(i);
                    child.setCameraDistance(3200 * density);

                    int childCenterY = (child.getTop() + child.getBottom()) / 2;
                    float distanceFromCenter = childCenterY - centerRv;
                    float scrollPercent = distanceFromCenter / (rvHeight / 2.0f);
                    scrollPercent = Math.max(-1.0f, Math.min(1.0f, scrollPercent));

                    float tiltAngle = scrollPercent * 20.0f; 
                    child.setRotationX(-tiltAngle);

                    float depthZ = (1.0f - Math.abs(scrollPercent)) * 24.0f * density;
                    child.setTranslationZ(depthZ);
                }
            }
        });
    }
}
