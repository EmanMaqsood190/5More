package com.eman.fivemore;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;

/** Draws a blocky green skeleton over the camera preview. */
public class PoseOverlayView extends View {

    private static final float MIN_LIKELIHOOD = 0.5f;

    // Pairs of body points to connect with a line
    private static final int[][] BONES = {
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER},
            {PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP},
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP},
            {PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP},
            {PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW},
            {PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST},
            {PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW},
            {PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST},
            {PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE},
            {PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE},
            {PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE},
            {PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE}
    };

    private final Paint bonePaint = new Paint();
    private final Paint jointPaint = new Paint();
    private final float jointSize;
    private final float headSize;

    @Nullable
    private Pose pose;

    public PoseOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        int green = ContextCompat.getColor(context, R.color.grass);

        bonePaint.setColor(green);
        bonePaint.setStrokeWidth(8 * density);
        bonePaint.setStrokeCap(Paint.Cap.SQUARE);

        jointPaint.setColor(green);
        jointPaint.setStyle(Paint.Style.FILL);

        jointSize = 6 * density;
        headSize = 16 * density;
    }

    public void setPose(@Nullable Pose pose) {
        this.pose = pose;
        invalidate(); // redraw
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pose == null) return;

        for (int[] bone : BONES) {
            PoseLandmark a = pose.getPoseLandmark(bone[0]);
            PoseLandmark b = pose.getPoseLandmark(bone[1]);
            if (isVisible(a) && isVisible(b)) {
                PointF p1 = a.getPosition();
                PointF p2 = b.getPosition();
                canvas.drawLine(p1.x, p1.y, p2.x, p2.y, bonePaint);
                drawSquare(canvas, p1, jointSize);
                drawSquare(canvas, p2, jointSize);
            }
        }

        PoseLandmark nose = pose.getPoseLandmark(PoseLandmark.NOSE);
        if (isVisible(nose)) {
            drawSquare(canvas, nose.getPosition(), headSize);
        }
    }

    private void drawSquare(Canvas canvas, PointF center, float half) {
        canvas.drawRect(center.x - half, center.y - half, center.x + half, center.y + half, jointPaint);
    }

    private boolean isVisible(@Nullable PoseLandmark landmark) {
        return landmark != null && landmark.getInFrameLikelihood() >= MIN_LIKELIHOOD;
    }
}
