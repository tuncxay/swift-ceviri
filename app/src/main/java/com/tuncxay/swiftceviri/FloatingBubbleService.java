package com.tuncxay.swiftceviri;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingBubbleService extends Service {
    private WindowManager wm;
    private TextView bubbleView;
    private LinearLayout popupCard;
    private TextView popupText;
    private WindowManager.LayoutParams bubbleParams;
    private WindowManager.LayoutParams popupParams;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        bubbleView = new TextView(this);
        bubbleView.setText("🌐");
        bubbleView.setTextSize(22f);
        bubbleView.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor("#1F6FEB"));
        bg.setStroke(4, Color.parseColor("#58A6FF"));
        bubbleView.setBackground(bg);

        bubbleParams = new WindowManager.LayoutParams(
                140, 140, layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = 60;
        bubbleParams.y = 400;

        popupCard = new LinearLayout(this);
        popupCard.setOrientation(LinearLayout.VERTICAL);
        popupCard.setPadding(36, 28, 36, 28);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(28f);
        cardBg.setColor(Color.parseColor("#161B22"));
        cardBg.setStroke(3, Color.parseColor("#30363D"));
        popupCard.setBackground(cardBg);
        popupCard.setVisibility(View.GONE);

        popupText = new TextView(this);
        popupText.setTextColor(Color.WHITE);
        popupText.setTextSize(14f);
        popupCard.addView(popupText);
        popupCard.setOnClickListener(v -> popupCard.setVisibility(View.GONE));

        popupParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        popupParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        popupParams.y = 180;

        wm.addView(bubbleView, bubbleParams);
        wm.addView(popupCard, popupParams);

        setupDragAndDrop();
    }

    private void setupDragAndDrop() {
        bubbleView.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = bubbleParams.x;
                        initY = bubbleParams.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - touchX);
                        int dy = (int) (event.getRawY() - touchY);
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true;
                        bubbleParams.x = initX + dx;
                        bubbleParams.y = initY + dy;
                        wm.updateViewLayout(bubbleView, bubbleParams);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            handleDropAt((int) event.getRawX(), (int) event.getRawY());
                        } else {
                            popupCard.setVisibility(
                                popupCard.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void handleDropAt(int x, int y) {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        if (acc == null) {
            showResult("Erisilebilirlik izni kapali. Ayarlardan Swift Ceviri'yi acin.");
            return;
        }
        String found = acc.findTextAt(x, y);
        if (found == null) {
            showResult("Bu noktada okunabilir metin bulunamadi.");
            return;
        }
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String replyLang = prefs.getString("reply_lang", "en");

        showResult("Cevriliyor: " + found);

        // Eger metin bir yazma kutusundaysa karsi tarafin diline cevirip kutuya yaz
        if (acc.replaceInputBoxText(x, y, found)) {
            TranslatorEngine.translate(found, myLang, replyLang, new TranslatorEngine.Callback() {
                @Override
                public void onSuccess(String translatedText, String detectedLang) {
                    acc.replaceInputBoxText(x, y, translatedText);
                    showResult("Yanit hazir (" + replyLang.toUpperCase() + "):\n" + translatedText);
                }
                @Override
                public void onError(String error) { showResult(error); }
            });
        } else {
            // Gelen mesaji kendi dilimize cevir
            TranslatorEngine.autoTranslateToTarget(found, myLang, new TranslatorEngine.Callback() {
                @Override
                public void onSuccess(String translatedText, String detectedLang) {
                    showResult("[" + detectedLang.toUpperCase() + " -> " + myLang.toUpperCase() + "]\n" + translatedText);
                }
                @Override
                public void onError(String error) { showResult(error); }
            });
        }
    }

    private void showResult(String msg) {
        popupText.setText(msg);
        popupCard.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (bubbleView != null) wm.removeView(bubbleView);
        if (popupCard != null) wm.removeView(popupCard);
    }
}
