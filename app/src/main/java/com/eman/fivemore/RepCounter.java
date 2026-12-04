package com.eman.fivemore;

import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseLandmark;

/**
 * Counts squats from ML Kit pose results.
 * Depth = (hip-to-ankle height) / (knee-to-ankle height).
 * Standing is about 2.0. A squat brings the hips down near knee level (about 1.2).
 */
public class RepCounter implements ExerciseCounter {

    private static final float MIN_LIKELIHOOD = 0.5f;  // how sure ML Kit must be about a point
    private static final double DOWN_DEPTH = 1.35;     // below this = you are down
    private static final double UP_DEPTH = 1.75;       // above this = you stood back up
    private static final float MIN_SHIN_PIXELS = 20f;  // ignore tiny or broken readings

    private int reps = 0;
    private boolean isDown = false;
    private boolean bodyVisible = false;
    private double lastDepth = 0;

    /** Give it one camera frame's pose. Returns true if a new rep was just counted. */
    @Override
    public boolean onPose(Pose pose) {
        Double left = depth(pose, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE);
        Double right = depth(pose, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE);

        if (left == null && right == null) {
            bodyVisible = false;
            return false;
        }
        bodyVisible = true;

        double depth;
        if (left != null && right != null) {
            depth = (left + right) / 2;
        } else if (left != null) {
            depth = left;
        } else {
            depth = right;
        }
        lastDepth = depth;

        if (!isDown && depth < DOWN_DEPTH) {
            isDown = true;
        } else if (isDown && depth > UP_DEPTH) {
            isDown = false;
            reps++;
            return true;
        }
        return false;
    }

    private Double depth(Pose pose, int hipType, int kneeType, int ankleType) {
        PoseLandmark hip = pose.getPoseLandmark(hipType);
        PoseLandmark knee = pose.getPoseLandmark(kneeType);
        PoseLandmark ankle = pose.getPoseLandmark(ankleType);

        if (hip == null || knee == null || ankle == null) return null;
        if (hip.getInFrameLikelihood() < MIN_LIKELIHOOD
                || knee.getInFrameLikelihood() < MIN_LIKELIHOOD
                || ankle.getInFrameLikelihood() < MIN_LIKELIHOOD) return null;

        // Screen y grows downward, so ankle.y is the biggest number.
        float shin = ankle.getPosition().y - knee.getPosition().y;
        if (shin < MIN_SHIN_PIXELS) return null;

        float hipToAnkle = ankle.getPosition().y - hip.getPosition().y;
        return (double) hipToAnkle / shin;
    }

    @Override
    public int getReps() { return reps; }

    @Override
    public boolean isBodyVisible() { return bodyVisible; }

    @Override
    public double getDebugValue() { return lastDepth; }
}