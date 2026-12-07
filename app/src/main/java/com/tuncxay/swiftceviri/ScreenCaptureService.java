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
        Notification notification = nb.setContentTitle("Swift Çeviri OCR")
                .setContentText("Ekran ve Oyun Çevirisi Hazır")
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

    public void captureAndTranslate(int cropX, int cropY, boolean fullScreen, String scriptHint, String targetLang, OcrEngine.OcrCallback cb) {
        if (imageReader == null) {
            cb.onError("Ekran yakalama izni verilmedi. Ana ekrandan 'Ekran/Oyun OCR İzni' butonuna basin.");
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Image image = imageReader.acquireLatestImage();
            if (image == null) {
                cb.onError("Ekran karesi yakalanamadi, tekrar deneyin.");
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

            Bitmap resultBmp;
            if (fullScreen || cropX < 0) {
                resultBmp = Bitmap.createBitmap(fullBitmap, 0, 0, width, height);
            } else {
                int boxW = Math.min(width, 700);
                int boxH = Math.min(height, 360);
                int left = Math.max(0, Math.min(width - boxW, cropX - boxW / 2));
                int top = Math.max(0, Math.min(height - boxH, cropY - boxH / 2));
                resultBmp = Bitmap.createBitmap(fullBitmap, left, top, boxW, boxH);
            }
            OcrEngine.recognizeBitmap(resultBmp, scriptHint, cb);
        }, 120);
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
