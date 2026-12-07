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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingBubbleService extends Service {
    public static FloatingBubbleService instance;
    private WindowManager wm;
    private TextView bubbleView;
    private LinearLayout popupCard;
    private TextView headerText;
    private TextView popupText;
    private Button autoToggleBtn;
    private Button langCycleBtn;
    private WindowManager.LayoutParams bubbleParams;
    private final String[] quickLangs = {"fi", "en", "de", "ru", "ar", "es", "fr", "ja", "ko"};
    private int langIdx = 0;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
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

        headerText = new TextView(this);
        headerText.setText("Sohbet: Genel Mod");
        headerText.setTextColor(Color.parseColor("#58A6FF"));
        headerText.setTextSize(12f);
        popupCard.addView(headerText);

        popupText = new TextView(this);
        popupText.setText("Baloncugu mesajin uzerine surukleyin.");
        popupText.setTextColor(Color.WHITE);
        popupText.setTextSize(14f);
        popupText.setPadding(0, 12, 0, 20);
        popupCard.addView(popupText);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);

        langCycleBtn = new Button(this);
        langCycleBtn.setText("Dil: FI");
        langCycleBtn.setTextColor(Color.WHITE);
        langCycleBtn.setBackgroundColor(Color.parseColor("#21262D"));
        langCycleBtn.setOnClickListener(v -> cycleContactLang());
        controls.addView(langCycleBtn);

        autoToggleBtn = new Button(this);
        autoToggleBtn.setText("Oto: KAPALI");
        autoToggleBtn.setTextColor(Color.WHITE);
        autoToggleBtn.setBackgroundColor(Color.parseColor("#238636"));
        autoToggleBtn.setOnClickListener(v -> toggleContactAuto());
        controls.addView(autoToggleBtn);

        Button closeBtn = new Button(this);
        closeBtn.setText("✕");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setBackgroundColor(Color.parseColor("#DA3633"));
        closeBtn.setOnClickListener(v -> popupCard.setVisibility(View.GONE));
        controls.addView(closeBtn);

        popupCard.addView(controls);

        WindowManager.LayoutParams popupParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        popupParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        popupParams.y = 160;

        wm.addView(bubbleView, bubbleParams);
        wm.addView(popupCard, popupParams);
        setupDragAndDrop();
    }

    private void cycleContactLang() {
        langIdx = (langIdx + 1) % quickLangs.length;
        String chosen = quickLangs[langIdx];
        langCycleBtn.setText("Dil: " + chosen.toUpperCase());
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        String contact = (acc != null) ? acc.detectActiveContactName() : null;
        if (contact != null) {
            boolean auto = ContactLangStore.isAutoMode(this, contact);
            ContactLangStore.setContactConfig(this, contact, chosen, auto);
            headerText.setText("Kisi: " + contact + " (" + chosen.toUpperCase() + ")");
        }
    }

    private void toggleContactAuto() {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        String contact = (acc != null) ? acc.detectActiveContactName() : null;
        if (contact == null) {
            popupText.setText("Aktif sohbet kisisi algilanamadi.");
            return;
        }
        boolean next = !ContactLangStore.isAutoMode(this, contact);
        String lang = ContactLangStore.getContactLang(this, contact, quickLangs[langIdx]);
        ContactLangStore.setContactConfig(this, contact, lang, next);
        autoToggleBtn.setText(next ? "Oto: ACIK" : "Oto: KAPALI");
        headerText.setText("Kisi: " + contact + " (" + lang.toUpperCase() + ")");
        if (next) {
            String msg = acc.findLatestChatMessage();
            if (msg != null) triggerAutoChatTranslate(contact, msg);
        }
    }

    public void triggerAutoChatTranslate(String contact, String message) {
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String contactLang = ContactLangStore.getContactLang(this, contact, "en");
        headerText.setText("Oto Sohbet: " + contact + " [" + contactLang.toUpperCase() + "]");
        TranslatorEngine.translate(message, contactLang, myLang, new TranslatorEngine.Callback() {
            @Override
            public void onSuccess(String translatedText, String detectedLang) {
                popupText.setText(translatedText);
                popupCard.setVisibility(View.VISIBLE);
            }
            @Override
            public void onError(String error) { }
        });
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
                        initX = bubbleParams.x; initY = bubbleParams.y;
                        touchX = event.getRawX(); touchY = event.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - touchX);
                        int dy = (int) (event.getRawY() - touchY);
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true;
                        bubbleParams.x = initX + dx; bubbleParams.y = initY + dy;
                        wm.updateViewLayout(bubbleView, bubbleParams);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (moved) {
                            handleDropAt((int) event.getRawX(), (int) event.getRawY());
                        } else {
                            refreshHeaderForActiveChat();
                            popupCard.setVisibility(popupCard.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void refreshHeaderForActiveChat() {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        if (acc == null) return;
        String contact = acc.detectActiveContactName();
        if (contact != null) {
            String lang = ContactLangStore.getContactLang(this, contact, quickLangs[langIdx]);
            boolean auto = ContactLangStore.isAutoMode(this, contact);
            headerText.setText("Kisi: " + contact + " (" + lang.toUpperCase() + ")");
            langCycleBtn.setText("Dil: " + lang.toUpperCase());
            autoToggleBtn.setText(auto ? "Oto: ACIK" : "Oto: KAPALI");
        }
    }

    private void handleDropAt(int x, int y) {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        if (acc == null) {
            popupText.setText("Erisilebilirlik izni kapali.");
            popupCard.setVisibility(View.VISIBLE);
            return;
        }
        String found = acc.findTextAt(x, y);
        if (found == null) {
            popupText.setText("Bu noktada metin bulunamadi.");
            popupCard.setVisibility(View.VISIBLE);
            return;
        }
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String contact = acc.detectActiveContactName();
        String targetReplyLang = ContactLangStore.getContactLang(this, contact, prefs.getString("reply_lang", "fi"));

        popupText.setText("Cevriliyor...");
        popupCard.setVisibility(View.VISIBLE);

        if (acc.replaceInputBoxText(x, y, found)) {
            TranslatorEngine.translate(found, myLang, targetReplyLang, new TranslatorEngine.Callback() {
                @Override
                public void onSuccess(String translatedText, String detectedLang) {
                    acc.replaceInputBoxText(x, y, translatedText);
                    popupText.setText("Yanit (" + targetReplyLang.toUpperCase() + "):\n" + translatedText);
                }
                @Override
                public void onError(String error) { popupText.setText(error); }
            });
        } else {
            TranslatorEngine.autoTranslateToTarget(found, myLang, new TranslatorEngine.Callback() {
                @Override
                public void onSuccess(String translatedText, String detectedLang) {
                    popupText.setText("[" + detectedLang.toUpperCase() + " -> " + myLang.toUpperCase() + "]\n" + translatedText);
                }
                @Override
                public void onError(String error) { popupText.setText(error); }
            });
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
        if (bubbleView != null) wm.removeView(bubbleView);
        if (popupCard != null) wm.removeView(popupCard);
    }
}
