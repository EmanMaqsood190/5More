package com.eman.fivemore;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.mlkit.vision.MlKitAnalyzer;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.mlkit.vision.interfaces.Detector;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class QuestActivity extends AppCompatActivity {

    private static final int TARGET_REPS = 5;
    private static final int BONUS_REPS = 8;
    private static final int BONUS_SECONDS = 15 * 60;

    // TESTING ONLY: 0 = always squats, 1 = always push-ups, -1 = random (real app)
    private static final int TEST_FORCE = -1;

    private PreviewView previewView;
    private PoseOverlayView poseOverlay;
    private TextView titleText;
    private TextView hintText;
    private TextView depthText;
    private TextView repText;

    private PoseDetector poseDetector;
    private ExerciseCounter counter;
    private boolean isPushUp;
    private boolean dialogShown = false;
    private boolean finishing = false;
    private AlertDialog doneDialog;
    private static final boolean SHOW_DEBUG = false; // true = show depth/elbow number for tuning

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    hintText.setText(R.string.camera_permission_needed);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quest);

        previewView = findViewById(R.id.previewView);
        poseOverlay = findViewById(R.id.poseOverlay);
        titleText = findViewById(R.id.titleText);
        hintText = findViewById(R.id.hintText);
        depthText = findViewById(R.id.depthText);
        repText = findViewById(R.id.repText);

        // Pick today's exercise
        if (TEST_FORCE == -1) {
            isPushUp = new Random().nextBoolean();
        } else {
            isPushUp = (TEST_FORCE == 1);
        }
        if (isPushUp) {
            counter = new PushUpCounter();
            titleText.setText(R.string.quest_title_pushup);
            hintText.setText(R.string.hint_pushup_position);
        } else {
            counter = new RepCounter();
            titleText.setText(R.string.quest_title_squat);
            hintText.setText(R.string.hint_step_back);
        }
        updateRepText();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        PoseDetectorOptions options = new PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.STREAM_MODE) // made for live video
                .build();
        poseDetector = PoseDetection.getClient(options);

        List<Detector<?>> detectors = new ArrayList<>();
        detectors.add(poseDetector);

        LifecycleCameraController cameraController = new LifecycleCameraController(this);
        cameraController.setCameraSelector(CameraSelector.DEFAULT_FRONT_CAMERA);

        // VIEW_REFERENCED = ML Kit gives body points already matched to the screen,
        // so the skeleton lines up with your body (mirroring handled for us).
        cameraController.setImageAnalysisAnalyzer(
                ContextCompat.getMainExecutor(this),
                new MlKitAnalyzer(
                        detectors,
                        ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                        ContextCompat.getMainExecutor(this),
                        this::onAnalyzerResult));

        cameraController.bindToLifecycle(this);
        previewView.setController(cameraController);
    }

    private void onAnalyzerResult(MlKitAnalyzer.Result result) {
        if (finishing) return;
        Pose pose = result.getValue(poseDetector);
        if (pose == null) return;

        poseOverlay.setPose(pose);
        counter.onPose(pose);

        if (!counter.isBodyVisible()) {
            hintText.setText(isPushUp ? R.string.hint_pushup_position : R.string.hint_step_back);
            depthText.setText("");
        } else {
            depthText.setText(SHOW_DEBUG ? getString(
                    isPushUp ? R.string.debug_angle : R.string.debug_depth,
                    counter.getDebugValue()) : "");
            if (counter.getReps() >= BONUS_REPS) {
                hintText.setText(R.string.hint_bonus);
            } else if (counter.getReps() >= TARGET_REPS) {
                hintText.setText(R.string.hint_done);
            } else {
                hintText.setText(isPushUp ? R.string.hint_pushup : R.string.hint_squat);
            }
        }
        updateRepText();
        checkProgress();
    }

    private void checkProgress() {
        int reps = counter.getReps();
        if (reps >= BONUS_REPS) {
            if (doneDialog != null && doneDialog.isShowing()) doneDialog.dismiss();
            finishQuest(true);
        } else if (reps >= TARGET_REPS && !dialogShown) {
            dialogShown = true;
            doneDialog = new AlertDialog.Builder(this)
                    .setTitle("Quest done!")
                    .setMessage("Do 3 more reps (8 total) for +15 minutes?")
                    .setCancelable(false)
                    .setNegativeButton("Open feed", (d, w) -> finishQuest(false))
                    .setPositiveButton("3 more", null)
                    .show();
        }
    }

    /** Saves "quest done today" (+ bonus time), then Nav opens the feed. */
    private void finishQuest(boolean bonus) {
        if (finishing) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Nav.route(this);
            return;
        }
        finishing = true;

        Map<String, Object> update = new HashMap<>();
        update.put("questDone", true);
        if (bonus) update.put("bonusSeconds", FieldValue.increment(BONUS_SECONDS));

        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                .update(update)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Nav.route(this);
                    } else {
                        finishing = false;
                        hintText.setText("Could not save. Check your internet.");
                    }
                });
    }

    private void updateRepText() {
        repText.setText(getString(R.string.rep_count, counter.getReps(), TARGET_REPS));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (doneDialog != null && doneDialog.isShowing()) doneDialog.dismiss();
        if (poseDetector != null) {
            poseDetector.close();
        }
    }
}