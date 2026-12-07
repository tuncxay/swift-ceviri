package com.tuncxay.swiftceviri;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

public class InlineOverlayManager {
    private final WindowManager wm;
    private final Context ctx;
    private final Map<String, View> activeOverlays = new HashMap<>();
    private final int screenWidth;

    public InlineOverlayManager(Context ctx, WindowManager wm, int screenWidth) {
        this.ctx = ctx;
        this.wm = wm;
        this.screenWidth = screenWidth;
    }

    public void showInlineAt(Rect bounds, String originalText, String translatedText) {
        if (bounds == null || translatedText == null || translatedText.isEmpty()) return;
        String key = bounds.left + "_" + bounds.top;
        removeOverlay(key);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        boolean isOutgoing = bounds.left > (screenWidth / 4);

        TextView tv = new TextView(ctx);
        tv.setText(translatedText);
        tv.setTextColor(Color.parseColor("#111B21"));
        tv.setTextSize(15f);
        tv.setLineSpacing(4f, 1.0f);
        tv.setPadding(24, 16, 24, 18);

        GradientDrawable bubbleBg = new GradientDrawable();
        bubbleBg.setCornerRadius(24f);
        bubbleBg.setColor(Color.parseColor(isOutgoing ? "#E7FFDB" : "#FFFFFF"));
        bubbleBg.setStroke(2, Color.parseColor(isOutgoing ? "#BCE3B0" : "#E2E8F0"));
        tv.setBackground(bubbleBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) tv.setElevation(8f);

        // Dokunulduğunda orijinal metni geri göstermek için kaplamayı kaldır
        tv.setOnClickListener(v -> removeOverlay(key));

        int boxWidth = Math.max(bounds.width() + 24, 220);
        int maxAllowedWidth = screenWidth - Math.max(16, bounds.left - 8) - 24;
        if (boxWidth > maxAllowedWidth) boxWidth = maxAllowedWidth;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                boxWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = Math.max(16, bounds.left - 8);
        params.y = Math.max(80, bounds.top - 6);

        try {
            wm.addView(tv, params);
            activeOverlays.put(key, tv);
        } catch (Exception ignored) { }
    }

    public void removeOverlay(String key) {
        View v = activeOverlays.remove(key);
        if (v != null && v.isAttachedToWindow()) {
            try { wm.removeView(v); } catch (Exception ignored) { }
        }
    }

    public void clearAll() {
        for (View v : activeOverlays.values()) {
            if (v != null && v.isAttachedToWindow()) {
                try { wm.removeView(v); } catch (Exception ignored) { }
            }
        }
        activeOverlays.clear();
    }

    public int count() {
        return activeOverlays.size();
    }
}
