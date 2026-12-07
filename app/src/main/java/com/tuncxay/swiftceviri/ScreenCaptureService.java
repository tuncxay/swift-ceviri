package com.tuncxay.swiftceviri;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static ScreenCaptureService instance;
    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private int width, height, density;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        instance = this;
        createNotificationChannel();
        Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, "swift_ocr_channel")
                : new Notification.Builder(this);
        Notification notification = nb.setContentTitle("Swift Çeviri OCR & Altyazı")
                .setContentText("Canlı Ekran ve Video Altyazı Çevirisi Aktif")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .build();
        startForeground(101, notification);

        if (intent != null && intent.hasExtra("resultCode") && intent.hasExtra("data")) {
            int code = intent.getIntExtra("resultCode", Activity.RESULT_CANCELED);
            Intent data = intent.getParcelableExtra("data");
            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            if (mpm != null && data != null) {
                mediaProjection = mpm.getMediaProjection(code, data);
                setupVirtualDisplay();
            }
        }
        return START_NOT_STICKY;
    }

    private void setupVirtualDisplay() {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics metrics = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(metrics);
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        density = metrics.densityDpi;

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
        virtualDisplay = mediaProjection.createVirtualDisplay(
                "SwiftOcrDisplay", width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, null);
    }

    public void captureRegion(Rect region, boolean fullScreen, String scriptHint, OcrEngine.OcrCallback cb) {
        if (imageReader == null) {
            cb.onError("Ekran yakalama izni kapalı. Ana ekrandan 'Ekran & Oyun OCR' iznini açın.");
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Image image = imageReader.acquireLatestImage();
            if (image == null) {
                cb.onError("Kare yakalanamadı.");
                return;
            }
            Image.Plane[] planes = image.getPlanes();
            ByteBuffer buffer = planes[0].getBuffer();
            int pixelStride = planes[0].getPixelStride();
            int rowStride = planes[0].getRowStride();
            int rowPadding = rowStride - pixelStride * width;

            Bitmap fullBitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888);
            fullBitmap.copyPixelsFromBuffer(buffer);
            image.close();

            Bitmap cropped;
            if (fullScreen || region == null) {
                cropped = Bitmap.createBitmap(fullBitmap, 0, 0, width, height);
            } else {
                int l = Math.max(0, Math.min(width - 40, region.left));
                int t = Math.max(0, Math.min(height - 40, region.top));
                int w = Math.max(40, Math.min(width - l, region.width()));
                int h = Math.max(40, Math.min(height - t, region.height()));
                cropped = Bitmap.createBitmap(fullBitmap, l, t, w, h);
            }
            OcrEngine.recognizeBitmap(cropped, scriptHint, cb);
        }, 90);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel("swift_ocr_channel", "Swift OCR", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
        if (virtualDisplay != null) virtualDisplay.release();
        if (mediaProjection != null) mediaProjection.stop();
    }
}
