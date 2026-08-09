package com.local.pococam;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraConstrainedHighSpeedCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.util.Range;
import android.util.Size;
import android.view.Surface;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CameraService extends Service {
    public static final String ACTION_START = "com.local.pococam.START";
    public static final String ACTION_STOP = "com.local.pococam.STOP";
    public static final String EXTRA_FRONT_CAMERA = "front_camera";
    public static final String EXTRA_RESOLUTION_HEIGHT = "resolution_height";
    public static final String EXTRA_TARGET_FPS = "target_fps";

    private static final String CHANNEL_ID = "pococam_stream";
    private static final int NOTIFICATION_ID = 41;
    private static final int PORT = 8765;
    private static final int DEFAULT_HEIGHT = 720;
    private static final int DEFAULT_FPS = 60;

    public interface Listener {
        void onStreamState(boolean running, boolean frontCamera, int width, int height, String message);
    }

    public final class LocalBinder extends Binder {
        public CameraService getService() {
            return CameraService.this;
        }
    }

    private final LocalBinder binder = new LocalBinder();
    private final ArrayBlockingQueue<Packet> sendQueue = new ArrayBlockingQueue<>(16);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile Listener listener;
    private volatile Surface previewSurface;
    private volatile Socket networkSocket;
    private volatile String lastStatus = "Ready";
    private volatile boolean frontCamera;
    private int requestedHeight = DEFAULT_HEIGHT;
    private int requestedFps = DEFAULT_FPS;
    private CameraMode mode;
    private HandlerThread cameraThread;
    private Handler cameraHandler;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private int sessionGeneration;
    private MediaCodec encoder;
    private Surface encoderSurface;
    private Thread networkThread;
    private PowerManager.WakeLock wakeLock;
    private NotificationManager notificationManager;
    private boolean foreground;
    private long lastNotificationNs;
    private long statStartedNs;
    private int statFrames;
    private long statBytes;

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "PocoCam USB stream", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Shown while the phone camera is streaming to OBS over USB");
        channel.setSound(null, null);
        notificationManager.createNotificationChannel(channel);
    }

    @Override public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override public boolean onUnbind(Intent intent) {
        setListener(null);
        if (!running.get()) stopSelf();
        return false;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopStreamingInternal("Stopped", true);
            return START_NOT_STICKY;
        }
        if (ACTION_START.equals(action) && !running.get()) {
            frontCamera = intent.getBooleanExtra(EXTRA_FRONT_CAMERA, false);
            requestedHeight = validHeight(intent.getIntExtra(EXTRA_RESOLUTION_HEIGHT, DEFAULT_HEIGHT));
            requestedFps = validFps(intent.getIntExtra(EXTRA_TARGET_FPS, DEFAULT_FPS));
            promoteToForeground("Starting camera and USB stream");
            acquireWakeLock();
            startStreaming();
        }
        return START_NOT_STICKY;
    }

    public void setListener(Listener newListener) {
        listener = newListener;
        dispatchState();
    }

    public void setPreviewSurface(Surface surface) {
        if (surface != null && !surface.isValid()) surface = null;
        if (previewSurface == surface) return;
        previewSurface = surface;
        Handler handler = cameraHandler;
        if (handler != null && camera != null && running.get()) handler.post(this::createSession);
    }

    public void requestStop() {
        mainHandler.post(() -> stopStreamingInternal("Stopped", true));
    }

    private void startStreaming() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            stopStreamingInternal("Camera permission is required", true);
            return;
        }
        try {
            mode = chooseMode(frontCamera);
            running.set(true);
            sendQueue.clear();
            setStatus(String.format(Locale.US, "Connecting over USB…\n%d×%d @ %d fps",
                    mode.size.getWidth(), mode.size.getHeight(), mode.fps), true);
            startNetwork();
        } catch (Exception error) {
            stopStreamingInternal("Camera mode error: " + shortMessage(error), true);
        }
    }

    private CameraMode chooseMode(boolean front) throws CameraAccessException {
        CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        CameraMode highSpeed = null;
        CameraMode normal = null;
        for (String id : manager.getCameraIdList()) {
            CameraCharacteristics characteristics = manager.getCameraCharacteristics(id);
            Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
            int wanted = front ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK;
            if (facing == null || facing != wanted) continue;
            StreamConfigurationMap map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map == null) continue;

            Size[] highSpeedSizes = map.getHighSpeedVideoSizes();
            if (highSpeedSizes != null) {
                for (Size size : highSpeedSizes) {
                    if (!isRequestedSize(size)) continue;
                    Range<Integer> selectedRange = null;
                    for (Range<Integer> range : map.getHighSpeedVideoFpsRangesFor(size)) {
                        if (range.getUpper() != requestedFps || !range.contains(requestedFps)) continue;
                        if (selectedRange == null || range.getLower() > selectedRange.getLower()) selectedRange = range;
                    }
                    if (selectedRange != null && highSpeed == null) {
                        highSpeed = new CameraMode(id, size, requestedFps, true, selectedRange);
                    }
                }
            }

            Size size = requestedSize(map.getOutputSizes(MediaCodec.class));
            if (size == null) size = requestedSize(map.getOutputSizes(ImageFormat.PRIVATE));
            Range<Integer>[] ranges = characteristics.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
            Range<Integer> bestRange = null;
            if (ranges != null) {
                for (Range<Integer> range : ranges) {
                    if (range.getUpper() == requestedFps && range.contains(requestedFps) &&
                            (bestRange == null || range.getLower() > bestRange.getLower())) {
                        bestRange = range;
                    }
                }
            }
            if (size != null && bestRange != null && supportsNormalFps(map, size, requestedFps) && normal == null) {
                normal = new CameraMode(id, size, requestedFps, false, bestRange);
            }
        }
        if (highSpeed != null) return highSpeed;
        if (normal != null) return normal;
        String lens = front ? "Front" : "Back";
        throw new IllegalStateException(String.format(Locale.US,
                "%s camera does not expose %s @ %d fps through Camera2",
                lens, requestedHeight == 2160 ? "4K" : requestedHeight + "p", requestedFps));
    }

    private Size requestedSize(Size[] sizes) {
        if (sizes == null) return null;
        for (Size size : sizes) {
            if (isRequestedSize(size)) return size;
        }
        return null;
    }

    private boolean isRequestedSize(Size size) {
        return size.getHeight() == requestedHeight &&
                Math.abs(size.getWidth() * 9 - size.getHeight() * 16) <= 16;
    }

    private static boolean supportsNormalFps(StreamConfigurationMap map, Size size, int fps) {
        long minimum = 0;
        try { minimum = map.getOutputMinFrameDuration(MediaCodec.class, size); }
        catch (Exception ignored) { }
        if (minimum <= 0) {
            try { minimum = map.getOutputMinFrameDuration(ImageFormat.PRIVATE, size); }
            catch (Exception ignored) { }
        }
        long frameTime = (1_000_000_000L + fps - 1) / fps;
        return minimum <= 0 || minimum <= frameTime;
    }

    private static int validHeight(int value) {
        return value == 1080 || value == 2160 ? value : DEFAULT_HEIGHT;
    }

    private static int validFps(int value) {
        return value == 30 ? 30 : DEFAULT_FPS;
    }

    private static int bitrateFor(Size size, int fps) {
        int height = size.getHeight();
        if (height >= 2160) return fps >= 60 ? 40_000_000 : 24_000_000;
        if (height >= 1080) return fps >= 60 ? 12_000_000 : 8_000_000;
        return fps >= 60 ? 6_000_000 : 4_000_000;
    }

    private void startNetwork() {
        networkThread = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY);
            try (Socket socket = new Socket()) {
                networkSocket = socket;
                socket.setTcpNoDelay(true);
                socket.setSendBufferSize(256 * 1024);
                socket.connect(new InetSocketAddress("127.0.0.1", PORT), 2500);
                try (DataOutputStream out = new DataOutputStream(
                        new BufferedOutputStream(socket.getOutputStream(), 256 * 1024))) {
                    String hello = String.format(Locale.US, "POCOCAM/2 %d %d %d %d\n",
                            mode.size.getWidth(), mode.size.getHeight(), mode.fps, System.nanoTime());
                    out.write(hello.getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    mainHandler.post(this::startCamera);
                    while (running.get()) {
                        Packet packet = sendQueue.take();
                        out.writeInt(packet.data.length);
                        out.writeLong(packet.ptsUs);
                        out.writeInt(packet.flags);
                        out.write(packet.data);
                        out.flush();
                    }
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } catch (Exception error) {
                if (running.get()) fail("USB link failed: " + shortMessage(error) +
                        "\nRun the server and check USB debugging");
            } finally {
                networkSocket = null;
            }
        }, "PocoCam-network");
        networkThread.start();
    }

    private void startCamera() {
        if (!running.get()) return;
        try {
            cameraThread = new HandlerThread("PocoCam-camera", Process.THREAD_PRIORITY_DISPLAY);
            cameraThread.start();
            cameraHandler = new Handler(cameraThread.getLooper());
            configureEncoder();
            CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            manager.openCamera(mode.cameraId, cameraCallback, cameraHandler);
        } catch (Exception error) {
            fail("Start failed: " + shortMessage(error));
        }
    }

    private void configureEncoder() throws Exception {
        MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,
                mode.size.getWidth(), mode.size.getHeight());
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        format.setInteger(MediaFormat.KEY_BIT_RATE, bitrateFor(mode.size, mode.fps));
        format.setInteger(MediaFormat.KEY_FRAME_RATE, mode.fps);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        format.setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR);
        format.setInteger(MediaFormat.KEY_PREPEND_HEADER_TO_SYNC_FRAMES, 1);
        format.setInteger(MediaFormat.KEY_PRIORITY, 0);
        format.setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0);
        format.setInteger(MediaFormat.KEY_LATENCY, 1);
        format.setFloat(MediaFormat.KEY_OPERATING_RATE, mode.fps);

        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        encoder.setCallback(codecCallback, cameraHandler);
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        encoderSurface = encoder.createInputSurface();
        encoder.start();
    }

    private final CameraDevice.StateCallback cameraCallback = new CameraDevice.StateCallback() {
        @Override public void onOpened(CameraDevice device) {
            if (!running.get()) {
                device.close();
                return;
            }
            camera = device;
            createSession();
        }

        @Override public void onDisconnected(CameraDevice device) {
            device.close();
            if (running.get()) fail("Camera disconnected");
        }

        @Override public void onError(CameraDevice device, int error) {
            device.close();
            if (running.get()) fail("Camera error " + error);
        }
    };

    private void createSession() {
        if (!running.get() || camera == null || encoderSurface == null) return;
        final int generation = ++sessionGeneration;
        if (session != null) {
            try { session.close(); } catch (Exception ignored) { }
            session = null;
        }

        Surface candidate = previewSurface;
        final Surface activePreview = candidate != null && candidate.isValid() ? candidate : null;
        List<Surface> outputs = new ArrayList<>();
        if (activePreview != null) outputs.add(activePreview);
        outputs.add(encoderSurface);

        CameraCaptureSession.StateCallback callback = new CameraCaptureSession.StateCallback() {
            @Override public void onConfigured(CameraCaptureSession captureSession) {
                if (!running.get() || generation != sessionGeneration) {
                    captureSession.close();
                    return;
                }
                session = captureSession;
                startRepeating(captureSession, activePreview);
            }

            @Override public void onConfigureFailed(CameraCaptureSession captureSession) {
                captureSession.close();
                if (!running.get() || generation != sessionGeneration) return;
                if (activePreview != null) {
                    previewSurface = null;
                    createSession();
                } else {
                    fail("Camera rejected the 60 fps encoder session");
                }
            }
        };

        try {
            if (mode.highSpeed) camera.createConstrainedHighSpeedCaptureSession(outputs, callback, cameraHandler);
            else camera.createCaptureSession(outputs, callback, cameraHandler);
        } catch (Exception error) {
            if (activePreview != null) {
                previewSurface = null;
                createSession();
            } else {
                fail("Session failed: " + shortMessage(error));
            }
        }
    }

    private void startRepeating(CameraCaptureSession captureSession, Surface activePreview) {
        try {
            CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
            request.addTarget(encoderSurface);
            if (activePreview != null && activePreview.isValid()) request.addTarget(activePreview);
            request.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO);
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO);
            request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, mode.range);
            if (mode.highSpeed) {
                CameraConstrainedHighSpeedCaptureSession highSpeed =
                        (CameraConstrainedHighSpeedCaptureSession) captureSession;
                highSpeed.setRepeatingBurst(highSpeed.createHighSpeedRequestList(request.build()), null, cameraHandler);
            } else {
                captureSession.setRepeatingRequest(request.build(), null, cameraHandler);
            }
            statStartedNs = System.nanoTime();
            statFrames = 0;
            statBytes = 0;
            setStatus(String.format(Locale.US, "LIVE over USB\n%d×%d @ %d fps%s\nScreen may be locked",
                    mode.size.getWidth(), mode.size.getHeight(), mode.fps,
                    mode.highSpeed ? "" : " (camera fallback)"), true);
        } catch (Exception error) {
            fail("Capture failed: " + shortMessage(error));
        }
    }

    private final MediaCodec.Callback codecCallback = new MediaCodec.Callback() {
        @Override public void onInputBufferAvailable(MediaCodec codec, int index) { }

        @Override public void onOutputBufferAvailable(MediaCodec codec, int index, MediaCodec.BufferInfo info) {
            try {
                ByteBuffer buffer = codec.getOutputBuffer(index);
                if (buffer != null && info.size > 0 && running.get()) {
                    buffer.position(info.offset);
                    buffer.limit(info.offset + info.size);
                    byte[] data = new byte[info.size];
                    buffer.get(data);
                    Packet packet = new Packet(data, info.presentationTimeUs, info.flags);
                    if (!sendQueue.offer(packet)) {
                        sendQueue.clear();
                        sendQueue.offer(packet);
                        Bundle sync = new Bundle();
                        sync.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
                        codec.setParameters(sync);
                    }
                    if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) updateStats(info.size);
                }
            } finally {
                codec.releaseOutputBuffer(index, false);
            }
        }

        @Override public void onError(MediaCodec codec, MediaCodec.CodecException error) {
            if (running.get()) fail("Encoder failed: " + shortMessage(error));
        }

        @Override public void onOutputFormatChanged(MediaCodec codec, MediaFormat format) {
            ByteBuffer csd0 = format.getByteBuffer("csd-0");
            ByteBuffer csd1 = format.getByteBuffer("csd-1");
            int size = (csd0 == null ? 0 : csd0.remaining()) + (csd1 == null ? 0 : csd1.remaining());
            if (size == 0) return;
            byte[] config = new byte[size];
            int at = 0;
            if (csd0 != null) {
                int count = csd0.remaining();
                csd0.get(config, at, count);
                at += count;
            }
            if (csd1 != null) csd1.get(config, at, csd1.remaining());
            sendQueue.offer(new Packet(config, 0, MediaCodec.BUFFER_FLAG_CODEC_CONFIG));
        }
    };

    private void updateStats(int bytes) {
        statFrames++;
        statBytes += bytes;
        long now = System.nanoTime();
        double seconds = (now - statStartedNs) / 1_000_000_000.0;
        if (seconds < 1.0) return;
        double fps = statFrames / seconds;
        double mbps = statBytes * 8.0 / seconds / 1_000_000.0;
        statStartedNs = now;
        statFrames = 0;
        statBytes = 0;
        setStatus(String.format(Locale.US, "LIVE over USB\n%d×%d  %.1f fps  %.1f Mb/s\nScreen may be locked",
                mode.size.getWidth(), mode.size.getHeight(), fps, mbps), false);
    }

    private void fail(String message) {
        mainHandler.post(() -> stopStreamingInternal(message, true));
    }

    private void stopStreamingInternal(String message, boolean stopService) {
        running.set(false);
        sessionGeneration++;
        sendQueue.clear();

        Socket socket = networkSocket;
        networkSocket = null;
        if (socket != null) {
            try { socket.close(); } catch (Exception ignored) { }
        }
        if (networkThread != null) networkThread.interrupt();
        networkThread = null;

        if (session != null) {
            try { session.close(); } catch (Exception ignored) { }
            session = null;
        }
        if (camera != null) {
            try { camera.close(); } catch (Exception ignored) { }
            camera = null;
        }
        if (encoder != null) {
            try { encoder.stop(); } catch (Exception ignored) { }
            try { encoder.release(); } catch (Exception ignored) { }
            encoder = null;
        }
        if (encoderSurface != null) {
            encoderSurface.release();
            encoderSurface = null;
        }
        if (cameraThread != null) {
            cameraThread.quitSafely();
            cameraThread = null;
            cameraHandler = null;
        }

        previewSurface = null;
        mode = null;
        releaseWakeLock();
        if (foreground) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            foreground = false;
        }
        lastStatus = message;
        dispatchState();
        if (stopService) stopSelf();
    }

    private void promoteToForeground(String detail) {
        Notification notification = buildNotification(detail);
        foreground = true;
        lastNotificationNs = System.nanoTime();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification(String detail) {
        Intent openIntent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open = PendingIntent.getActivity(this, 1, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stopIntent = new Intent(this, CameraService.class).setAction(ACTION_STOP);
        PendingIntent stop = PendingIntent.getService(this, 2, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String oneLine = detail.replace('\n', ' ');
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("PocoCam streaming over USB")
                .setContentText(oneLine)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(android.R.drawable.ic_media_pause, "Stop", stop)
                .build();
    }

    private void setStatus(String message, boolean forceNotification) {
        lastStatus = message;
        dispatchState();
        if (!foreground) return;
        long now = System.nanoTime();
        if (forceNotification || now - lastNotificationNs >= 10_000_000_000L) {
            lastNotificationNs = now;
            notificationManager.notify(NOTIFICATION_ID, buildNotification(message));
        }
    }

    private void dispatchState() {
        Listener current = listener;
        if (current == null) return;
        boolean active = running.get();
        boolean front = frontCamera;
        CameraMode currentMode = mode;
        int width = currentMode == null ? 0 : currentMode.size.getWidth();
        int height = currentMode == null ? 0 : currentMode.size.getHeight();
        String message = lastStatus;
        mainHandler.post(() -> {
            if (listener == current) current.onStreamState(active, front, width, height, message);
        });
    }

    @SuppressLint("WakelockTimeout")
    private void acquireWakeLock() {
        if (wakeLock == null) {
            PowerManager manager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PocoCam:USBStream");
            wakeLock.setReferenceCounted(false);
        }
        if (!wakeLock.isHeld()) wakeLock.acquire();
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
    }

    private static String shortMessage(Throwable error) {
        String text = error.getMessage();
        return text == null || text.isEmpty() ? error.getClass().getSimpleName() : text;
    }

    @Override
    public void onDestroy() {
        stopStreamingInternal("Stopped", false);
        super.onDestroy();
    }

    private static final class CameraMode {
        final String cameraId;
        final Size size;
        final int fps;
        final boolean highSpeed;
        final Range<Integer> range;

        CameraMode(String cameraId, Size size, int fps, boolean highSpeed, Range<Integer> range) {
            this.cameraId = cameraId;
            this.size = size;
            this.fps = fps;
            this.highSpeed = highSpeed;
            this.range = range;
        }
    }

    private static final class Packet {
        final byte[] data;
        final long ptsUs;
        final int flags;

        Packet(byte[] data, long ptsUs, int flags) {
            this.data = data;
            this.ptsUs = ptsUs;
            this.flags = flags;
        }
    }
}
