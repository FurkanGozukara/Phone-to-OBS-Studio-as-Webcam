package com.local.pococam;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

public final class MainActivity extends Activity implements SurfaceHolder.Callback, CameraService.Listener {
    private static final int CAMERA_PERMISSION = 7;
    private static final String EXTRA_AUTO_START = "auto_start";
    private static final int[] RESOLUTION_HEIGHTS = {720, 1080, 2160};
    private static final int[] FRAME_RATES = {30, 60};
    private static final String[] RESOLUTION_LABELS = {"720p", "1080p", "4K (2160p)"};
    private static final String[] FPS_LABELS = {"30 fps", "60 fps"};

    private SurfaceView preview;
    private TextView status;
    private Button startButton;
    private Button switchButton;
    private Spinner resolutionSpinner;
    private Spinner fpsSpinner;
    private CameraService service;
    private boolean bound;
    private boolean resumed;
    private boolean surfaceReady;
    private boolean streaming;
    private boolean frontCamera;
    private boolean startAfterPermission;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((CameraService.LocalBinder) binder).getService();
            bound = true;
            service.setListener(MainActivity.this);
            attachPreview();
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            bound = false;
            service = null;
            streaming = false;
            updateControls("Streaming service disconnected");
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        applyModeExtras(getIntent());
        preview.getHolder().addCallback(this);
        bindService(new Intent(this, CameraService.class), connection, Context.BIND_AUTO_CREATE);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
            startAfterPermission = getIntent().getBooleanExtra(EXTRA_AUTO_START, false);
        } else if (getIntent().getBooleanExtra(EXTRA_AUTO_START, false)) {
            requestStart();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (!streaming) applyModeExtras(intent);
        if (intent.getBooleanExtra(EXTRA_AUTO_START, false) && !streaming) requestStart();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(16, 20, 24));

        preview = new SurfaceView(this);
        root.addView(preview, new LinearLayout.LayoutParams(0, -1, 1f));

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.addView(controls, new LinearLayout.LayoutParams(dp(300), -1));

        TextView title = new TextView(this);
        title.setText("PocoCam");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        controls.addView(title, matchWrap());

        status = new TextView(this);
        status.setText("Connect USB, run the server, then tap Start\nScreen may be locked after LIVE appears");
        status.setTextColor(Color.LTGRAY);
        status.setTextSize(15);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = matchWrap();
        statusLp.setMargins(0, dp(10), 0, dp(10));
        controls.addView(status, statusLp);

        controls.addView(label("Resolution"), matchWrap());
        resolutionSpinner = spinner(RESOLUTION_LABELS);
        controls.addView(resolutionSpinner, matchWrap());

        controls.addView(label("Frame rate"), matchWrap());
        fpsSpinner = spinner(FPS_LABELS);
        fpsSpinner.setSelection(1);
        LinearLayout.LayoutParams fpsLp = matchWrap();
        fpsLp.setMargins(0, 0, 0, dp(8));
        controls.addView(fpsSpinner, fpsLp);

        startButton = button("Start");
        startButton.setOnClickListener(v -> {
            if (streaming) {
                if (service != null) service.requestStop();
                else startService(new Intent(this, CameraService.class).setAction(CameraService.ACTION_STOP));
            } else {
                requestStart();
            }
        });
        controls.addView(startButton, matchWrap());

        switchButton = button("Use front camera");
        switchButton.setOnClickListener(v -> {
            frontCamera = !frontCamera;
            switchButton.setText(frontCamera ? "Use back camera" : "Use front camera");
        });
        LinearLayout.LayoutParams switchLp = matchWrap();
        switchLp.setMargins(0, dp(10), 0, 0);
        controls.addView(switchButton, switchLp);

        setContentView(root);
    }

    private void requestStart() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            startAfterPermission = true;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
            return;
        }
        Intent intent = new Intent(this, CameraService.class)
                .setAction(CameraService.ACTION_START)
                .putExtra(CameraService.EXTRA_FRONT_CAMERA, frontCamera)
                .putExtra(CameraService.EXTRA_RESOLUTION_HEIGHT,
                        RESOLUTION_HEIGHTS[resolutionSpinner.getSelectedItemPosition()])
                .putExtra(CameraService.EXTRA_TARGET_FPS,
                        FRAME_RATES[fpsSpinner.getSelectedItemPosition()]);
        startForegroundService(intent);
        streaming = true;
        updateControls("Starting camera and USB stream…");
    }

    private void attachPreview() {
        if (!bound || service == null) return;
        Surface surface = preview.getHolder().getSurface();
        if (resumed && surfaceReady && surface != null && surface.isValid()) service.setPreviewSurface(surface);
        else service.setPreviewSurface(null);
    }

    @Override
    public void onStreamState(boolean isRunning, boolean isFrontCamera, int width, int height, String message) {
        runOnUiThread(() -> {
            streaming = isRunning;
            frontCamera = isFrontCamera;
            if (width > 0 && height > 0) {
                int previewHeight = Math.min(height, 720);
                preview.getHolder().setFixedSize(previewHeight * 16 / 9, previewHeight);
            }
            switchButton.setText(frontCamera ? "Use back camera" : "Use front camera");
            updateControls(message);
            attachPreview();
        });
    }

    private void updateControls(String message) {
        status.setText(message);
        startButton.setText(streaming ? "Stop" : "Start");
        switchButton.setEnabled(!streaming);
        resolutionSpinner.setEnabled(!streaming);
        fpsSpinner.setEnabled(!streaming);
    }

    private void applyModeExtras(Intent intent) {
        int height = intent.getIntExtra(CameraService.EXTRA_RESOLUTION_HEIGHT, 720);
        int fps = intent.getIntExtra(CameraService.EXTRA_TARGET_FPS, 60);
        for (int i = 0; i < RESOLUTION_HEIGHTS.length; i++) {
            if (RESOLUTION_HEIGHTS[i] == height) resolutionSpinner.setSelection(i);
        }
        for (int i = 0; i < FRAME_RATES.length; i++) {
            if (FRAME_RATES[i] == fps) fpsSpinner.setSelection(i);
        }
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private TextView label(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.LTGRAY);
        label.setTextSize(13);
        return label;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        return button;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        attachPreview();
    }

    @Override protected void onPause() {
        resumed = false;
        if (service != null) service.setPreviewSurface(null);
        super.onPause();
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        attachPreview();
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        surfaceReady = true;
        attachPreview();
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        if (service != null) service.setPreviewSurface(null);
    }

    @Override
    protected void onDestroy() {
        if (service != null) {
            service.setPreviewSurface(null);
            service.setListener(null);
        }
        if (bound) unbindService(connection);
        bound = false;
        service = null;
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != CAMERA_PERMISSION) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            if (startAfterPermission) {
                startAfterPermission = false;
                requestStart();
            }
        } else {
            startAfterPermission = false;
            updateControls("Camera permission is required");
        }
    }
}
