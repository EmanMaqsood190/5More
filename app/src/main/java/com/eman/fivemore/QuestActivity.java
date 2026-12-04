package com.eman.fivemore;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.mlkit.vision.MlKitAnalyzer;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.mlkit.vision.interfaces.Detector;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;

import java.util.ArrayList;
import java.util.List;

public class QuestActivity extends AppCompatActivity {

    private static final int TARGET_REPS = 5;
    private static final int BONUS_REPS = 8;

    private PreviewView previewView;
    private PoseOverlayView poseOverlay;
    private TextView hintText;
    private TextView depthText;
    private TextView repText;

    private PoseDetector poseDetector;
    private final RepCounter repCounter = new RepCounter();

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
        hintText = findViewById(R.id.hintText);
        depthText = findViewById(R.id.depthText);
        repText = findViewById(R.id.repText);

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
        Pose pose = result.getValue(poseDetector);
        if (pose == null) return;

        poseOverlay.setPose(pose);
        repCounter.onPose(pose);

        if (!repCounter.isBodyVisible()) {
            hintText.setText(R.string.hint_step_back);
            depthText.setText("");
        } else {
            depthText.setText(getString(R.string.debug_depth, repCounter.getLastDepth()));
            if (repCounter.getReps() >= BONUS_REPS) {
                hintText.setText(R.string.hint_bonus);
            } else if (repCounter.getReps() >= TARGET_REPS) {
                hintText.setText(R.string.hint_done);
            } else {
                hintText.setText(R.string.hint_squat);
            }
        }
        updateRepText();
    }

    private void updateRepText() {
        repText.setText(getString(R.string.rep_count, repCounter.getReps(), TARGET_REPS));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (poseDetector != null) {
            poseDetector.close();
        }
    }
}