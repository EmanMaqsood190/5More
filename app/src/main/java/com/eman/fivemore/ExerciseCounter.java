package com.eman.fivemore;

import com.google.mlkit.vision.pose.Pose;

/** Anything that can count reps from a pose: squats, push-ups, and so on. */
public interface ExerciseCounter {
    /** Give it one camera frame's pose. Returns true if a new rep was just counted. */
    boolean onPose(Pose pose);

    int getReps();

    boolean isBodyVisible();

    /** The number shown in the small debug line on screen. */
    double getDebugValue();
}