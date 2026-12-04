package com.eman.fivemore;

import android.graphics.PointF;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;

/**
 * Counts push-ups from the elbow angle (shoulder - elbow - wrist).
 * Arms straight is about 170 degrees. At the bottom of a push-up it is under 90.
 * Phone on the floor, seen from the side: only one arm is clearly visible,
 * so we use whichever arm ML Kit is more sure about.
 */
public class PushUpCounter implements ExerciseCounter {

    private static final float MIN_LIKELIHOOD = 0.5f;
    private static final double DOWN_ANGLE = 95;   // below this = you are down
    private static final double UP_ANGLE = 150;    // above this = arms straight again

    private int reps = 0;
    private boolean isDown = false;
    private boolean bodyVisible = false;
    private double lastAngle = 0;

    @Override
    public boolean onPose(Pose pose) {
        float leftScore = score(pose, PoseLandmark.LEFT_SHOULDER,
                PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST);
        float rightScore = score(pose, PoseLandmark.RIGHT_SHOULDER,
                PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST);

        if (leftScore < MIN_LIKELIHOOD && rightScore < MIN_LIKELIHOOD) {
            bodyVisible = false;
            return false;
        }
        bodyVisible = true;

        double angle;
        if (leftScore >= rightScore) {
            angle = elbowAngle(pose, PoseLandmark.LEFT_SHOULDER,
                    PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST);
        } else {
            angle = elbowAngle(pose, PoseLandmark.RIGHT_SHOULDER,
                    PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST);
        }
        lastAngle = angle;

        if (!isDown && angle < DOWN_ANGLE) {
            isDown = true;
        } else if (isDown && angle > UP_ANGLE) {
            isDown = false;
            reps++;
            return true;
        }
        return false;
    }

    /** Lowest confidence among the three points (0 if any point is missing). */
    private float score(Pose pose, int shoulderType, int elbowType, int wristType) {
        PoseLandmark s = pose.getPoseLandmark(shoulderType);
        PoseLandmark e = pose.getPoseLandmark(elbowType);
        PoseLandmark w = pose.getPoseLandmark(wristType);
        if (s == null || e == null || w == null) return 0f;
        return Math.min(s.getInFrameLikelihood(),
                Math.min(e.getInFrameLikelihood(), w.getInFrameLikelihood()));
    }

    /** Angle at the elbow in degrees, between the upper arm and the forearm. */
    private double elbowAngle(Pose pose, int shoulderType, int elbowType, int wristType) {
        PointF s = pose.getPoseLandmark(shoulderType).getPosition();
        PointF e = pose.getPoseLandmark(elbowType).getPosition();
        PointF w = pose.getPoseLandmark(wristType).getPosition();

        double ax = s.x - e.x, ay = s.y - e.y;   // elbow -> shoulder
        double bx = w.x - e.x, by = w.y - e.y;   // elbow -> wrist
        double mag = Math.hypot(ax, ay) * Math.hypot(bx, by);
        if (mag < 1) return 180;

        double cos = (ax * bx + ay * by) / mag;
        cos = Math.max(-1.0, Math.min(1.0, cos));
        return Math.toDegrees(Math.acos(cos));
    }

    @Override
    public int getReps() { return reps; }

    @Override
    public boolean isBodyVisible() { return bodyVisible; }

    @Override
    public double getDebugValue() { return lastAngle; }
}
