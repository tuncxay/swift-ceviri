package com.tuncxay.swiftceviri;

import android.animation.ValueAnimator;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class FloatingBubbleService extends Service {
    public static FloatingBubbleService instance;
    private WindowManager wm;
    private TextView bubbleView;
    private LinearLayout popupCard;
    private TextView headerText;
    private TextView popupText;
    private Button autoToggleBtn;
    private Button langCycleBtn;
    private Button subtitleToggleBtn;

    private LinearLayout subtitleBox;
    private TextView subtitleTranslatedText;
    private WindowManager.LayoutParams subtitleParams;
    private boolean liveSubtitleRunning = false;
    private String lastSubtitleOcr = "";
    private final Handler subtitleHandler = new Handler(Looper.getMainLooper());

    private WindowManager.LayoutParams bubbleParams;
    private InlineOverlayManager inlineManager;
    private final String[] quickLangs = {"fi", "en", "de", "ru", "ar", "es", "fr", "ja", "ko", "zh"};
    private int langIdx = 0;
    private TextToSpeech tts;
    private String lastResultText = "";
    private int screenWidth, screenHeight;
    private final Set<String> translatedCacheKeys = new HashSet<>();

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        screenWidth = dm.widthPixels;
        screenHeight = dm.heightPixels;
        inlineManager = new InlineOverlayManager(this, wm, screenWidth);

        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                String myLang = getSharedPreferences("swift_prefs", MODE_PRIVATE).getString("my_lang", "tr");
                tts.setLanguage(new Locale(myLang));
            }
        });

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        bubbleView = new TextView(this);
        bubbleView.setText("⇄");
        bubbleView.setTextColor(Color.WHITE);
        bubbleView.setTextSize(22f);
        bubbleView.setTypeface(null, Typeface.BOLD);
        bubbleView.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#2563EB"), Color.parseColor("#7C3AED")});
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(4, Color.parseColor("#93C5FD"));
        bubbleView.setBackground(bg);

        bubbleParams = new WindowManager.LayoutParams(
                132, 132, layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = screenWidth - 152;
        bubbleParams.y = 420;

        popupCard = new LinearLayout(this);
        popupCard.setOrientation(LinearLayout.VERTICAL);
        popupCard.setPadding(28, 22, 28, 22);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(30f);
        cardBg.setColor(Color.parseColor("#F20F172A"));
        cardBg.setStroke(2, Color.parseColor("#334155"));
        popupCard.setBackground(cardBg);
        popupCard.setVisibility(View.GONE);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        headerText = new TextView(this);
        headerText.setText("Swift Çeviri • Yerinde Mod");
        headerText.setTextColor(Color.parseColor("#38BDF8"));
        headerText.setTextSize(12f);
        headerText.setTypeface(null, Typeface.BOLD);
        headerText.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(headerText);

        TextView clearInlineBtn = new TextView(this);
        clearInlineBtn.setText("Temizle");
        clearInlineBtn.setTextColor(Color.parseColor("#FBBF24"));
        clearInlineBtn.setTextSize(12f);
        clearInlineBtn.setPadding(16, 6, 16, 6);
        clearInlineBtn.setOnClickListener(v -> clearInlineOverlays());
        topBar.addView(clearInlineBtn);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("✕");
        closeBtn.setTextColor(Color.parseColor("#94A3B8"));
        closeBtn.setTextSize(15f);
        closeBtn.setPadding(16, 6, 8, 6);
        closeBtn.setOnClickListener(v -> popupCard.setVisibility(View.GONE));
        topBar.addView(closeBtn);
        popupCard.addView(topBar);

        popupText = new TextView(this);
        popupText.setText("Mesaj, yorum veya menü üzerine baloncuğu bırakın.");
        popupText.setTextColor(Color.parseColor("#E2E8F0"));
        popupText.setTextSize(12.5f);
        popupText.setPadding(0, 10, 0, 16);
        popupCard.addView(popupText);
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);

        langCycleBtn = createChipBtn("DİL: FI", "#1E293B", "#475569");
        langCycleBtn.setOnClickListener(v -> cycleContactLang());
        row1.addView(langCycleBtn);

        autoToggleBtn = createChipBtn("OTO SOHBET: KAPALI", "#065F46", "#10B981");
        autoToggleBtn.setOnClickListener(v -> toggleContactAuto());
        row1.addView(autoToggleBtn);
        popupCard.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, 12, 0, 0);

        subtitleToggleBtn = createChipBtn("🎬 ALTYAZI", "#B45309", "#F59E0B");
        subtitleToggleBtn.setOnClickListener(v -> toggleLiveSubtitleBox());
        row2.addView(subtitleToggleBtn);

        Button ocrScreenBtn = createChipBtn("📷 EKRAN", "#1D4ED8", "#60A5FA");
        ocrScreenBtn.setOnClickListener(v -> runOcrAt(-1, -1, true));
        row2.addView(ocrScreenBtn);

        Button speakBtn = createChipBtn("🔊 OKU", "#6D28D9", "#A78BFA");
        speakBtn.setOnClickListener(v -> {
            if (!lastResultText.isEmpty() && tts != null) {
                tts.speak(lastResultText, TextToSpeech.QUEUE_FLUSH, null, "bubble_tts");
            }
        });
        row2.addView(speakBtn);
        popupCard.addView(row2);

        WindowManager.LayoutParams popupParams = new WindowManager.LayoutParams(
                screenWidth - 64,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        popupParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        popupParams.y = 130;

        setupLiveSubtitleBox(layoutFlag);

        wm.addView(bubbleView, bubbleParams);
        wm.addView(popupCard, popupParams);
        wm.addView(subtitleBox, subtitleParams);
        setupDragAndDrop();
    }

    private void setupLiveSubtitleBox(int layoutFlag) {
        subtitleBox = new LinearLayout(this);
        subtitleBox.setOrientation(LinearLayout.VERTICAL);
        subtitleBox.setPadding(28, 18, 28, 18);
        GradientDrawable subBg = new GradientDrawable();
        subBg.setCornerRadius(24f);
        subBg.setColor(Color.parseColor("#E6090D16"));
        subBg.setStroke(2, Color.parseColor("#38BDF8"));
        subtitleBox.setBackground(subBg);
        subtitleBox.setVisibility(View.GONE);

        LinearLayout subTop = new LinearLayout(this);
        subTop.setOrientation(LinearLayout.HORIZONTAL);
        TextView subTag = new TextView(this);
        subTag.setText("🎬 CANLI ALTYAZI ÇEVİRİSİ");
        subTag.setTextColor(Color.parseColor("#38BDF8"));
        subTag.setTextSize(10.5f);
        subTag.setTypeface(null, Typeface.BOLD);
        subTag.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        subTop.addView(subTag);

        TextView subClose = new TextView(this);
        subClose.setText("✕");
        subClose.setTextColor(Color.parseColor("#94A3B8"));
        subClose.setTextSize(14f);
        subClose.setPadding(16, 0, 4, 0);
        subClose.setOnClickListener(v -> stopLiveSubtitleBox());
        subTop.addView(subClose);
        subtitleBox.addView(subTop);

        subtitleTranslatedText = new TextView(this);
        subtitleTranslatedText.setText("Video altyazıları algılandıkça burada görünecek...");
        subtitleTranslatedText.setTextColor(Color.WHITE);
        subtitleTranslatedText.setTextSize(15f);
        subtitleTranslatedText.setTypeface(null, Typeface.BOLD);
        subtitleTranslatedText.setPadding(0, 8, 0, 0);
        subtitleBox.addView(subtitleTranslatedText);

        subtitleParams = new WindowManager.LayoutParams(
                screenWidth - 48,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        subtitleParams.gravity = Gravity.TOP | Gravity.START;
        subtitleParams.x = 24;
        subtitleParams.y = 140;

        subtitleBox.setOnTouchListener(new View.OnTouchListener() {
            private int ix, iy;
            private float tx, ty;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        ix = subtitleParams.x; iy = subtitleParams.y;
                        tx = e.getRawX(); ty = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        subtitleParams.x = ix + (int) (e.getRawX() - tx);
                        subtitleParams.y = iy + (int) (e.getRawY() - ty);
                        wm.updateViewLayout(subtitleBox, subtitleParams);
                        return true;
                }
                return false;
            }
        });
    }

    private void toggleLiveSubtitleBox() {
        if (liveSubtitleRunning) {
            stopLiveSubtitleBox();
        } else {
            if (ScreenCaptureService.instance == null) {
                popupText.setText("Altyazı için ana ekrandan '3. İzin: Ekran & Oyun OCR' açın.");
                return;
            }
            liveSubtitleRunning = true;
            lastSubtitleOcr = "";
            subtitleToggleBtn.setText("🎬 ALTYAZI: AÇIK");
            popupCard.setVisibility(View.GONE);
            subtitleBox.setVisibility(View.VISIBLE);
            subtitleHandler.post(subtitleLoopRunnable);
        }
    }

    private void stopLiveSubtitleBox() {
        liveSubtitleRunning = false;
        subtitleHandler.removeCallbacks(subtitleLoopRunnable);
        subtitleToggleBtn.setText("🎬 ALTYAZI");
        if (subtitleBox != null) subtitleBox.setVisibility(View.GONE);
    }
    private final Runnable subtitleLoopRunnable = new Runnable() {
        @Override
        public void run() {
            if (!liveSubtitleRunning) return;
            ScreenCaptureService cap = ScreenCaptureService.instance;
            if (cap != null) {
                Rect subRegion = new Rect(40, (int) (screenHeight * 0.55), screenWidth - 40, (int) (screenHeight * 0.90));
                String hint = quickLangs[langIdx];
                cap.captureRegion(subRegion, false, hint, new OcrEngine.OcrCallback() {
                    @Override
                    public void onTextFound(String text) {
                        String cleaned = text.replaceAll("\\s+", " ").trim();
                        if (!cleaned.isEmpty() && !cleaned.equalsIgnoreCase(lastSubtitleOcr)) {
                            lastSubtitleOcr = cleaned;
                            String myLang = getSharedPreferences("swift_prefs", MODE_PRIVATE).getString("my_lang", "tr");
                            TranslatorEngine.autoTranslateToTarget(cleaned, myLang, new TranslatorEngine.Callback() {
                                @Override public void onSuccess(String translatedText, String detectedLang) {
                                    lastResultText = translatedText;
                                    subtitleTranslatedText.setText(translatedText);
                                }
                                @Override public void onError(String error) { }
                            });
                        }
                    }
                    @Override public void onError(String error) { }
                });
            }
            if (liveSubtitleRunning) subtitleHandler.postDelayed(this, 1600);
        }
    };

    public void clearInlineOverlays() {
        translatedCacheKeys.clear();
        if (inlineManager != null) inlineManager.clearAll();
    }

    private Button createChipBtn(String text, String fill, String stroke) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(10.5f);
        b.setTypeface(null, Typeface.BOLD);
        b.setAllCaps(false);
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(20f);
        d.setColor(Color.parseColor(fill));
        d.setStroke(2, Color.parseColor(stroke));
        b.setBackground(d);
        b.setPadding(8, 14, 8, 14);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(6, 0, 6, 0);
        b.setLayoutParams(p);
        return b;
    }

    private void snapBubbleToEdge() {
        int targetX = (bubbleParams.x + 66 < screenWidth / 2) ? 20 : (screenWidth - 152);
        ValueAnimator anim = ValueAnimator.ofInt(bubbleParams.x, targetX);
        anim.setDuration(220);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            if (bubbleView != null && bubbleView.isAttachedToWindow()) {
                bubbleParams.x = (int) a.getAnimatedValue();
                wm.updateViewLayout(bubbleView, bubbleParams);
            }
        });
        anim.start();
    }

    private void cycleContactLang() {
        langIdx = (langIdx + 1) % quickLangs.length;
        String chosen = quickLangs[langIdx];
        langCycleBtn.setText("DİL: " + chosen.toUpperCase());
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        String contact = (acc != null) ? acc.detectActiveContactName() : null;
        if (contact != null) {
            boolean auto = ContactLangStore.isAutoMode(this, contact);
            ContactLangStore.setContactConfig(this, contact, chosen, auto);
            headerText.setText("Kişi: " + contact + " (" + chosen.toUpperCase() + ")");
        }
    }

    private void toggleContactAuto() {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        String contact = (acc != null) ? acc.detectActiveContactName() : null;
        if (contact == null) { popupText.setText("Aktif sohbet kişisi algılanamadı."); return; }
        boolean next = !ContactLangStore.isAutoMode(this, contact);
        String lang = ContactLangStore.getContactLang(this, contact, quickLangs[langIdx]);
        ContactLangStore.setContactConfig(this, contact, lang, next);
        autoToggleBtn.setText(next ? "OTO SOHBET: AÇIK" : "OTO SOHBET: KAPALI");
        headerText.setText("Kişi: " + contact + " (" + lang.toUpperCase() + ")");
        popupCard.setVisibility(View.GONE);
        if (next) translateVisibleMessagesInline(contact, acc.findVisibleMessageNodes());
        else clearInlineOverlays();
    }

    public void translateVisibleMessagesInline(String contact, List<ChatAccessibilityService.TextNodeHit> hits) {
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String contactLang = ContactLangStore.getContactLang(this, contact, "fi");
        for (ChatAccessibilityService.TextNodeHit hit : hits) {
            String cacheKey = hit.bounds.top + ":" + hit.text;
            if (translatedCacheKeys.contains(cacheKey)) continue;
            translatedCacheKeys.add(cacheKey);
            TranslatorEngine.translate(hit.text, contactLang, myLang, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String translatedText, String detectedLang) {
                    lastResultText = translatedText;
                    inlineManager.showInlineAt(hit.bounds, hit.text, translatedText);
                }
                @Override public void onError(String error) { }
            });
        }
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
                        bubbleView.setScaleX(1.12f); bubbleView.setScaleY(1.12f);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - touchX);
                        int dy = (int) (event.getRawY() - touchY);
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true;
                        bubbleParams.x = initX + dx; bubbleParams.y = initY + dy;
                        wm.updateViewLayout(bubbleView, bubbleParams);
                        return true;
                    case MotionEvent.ACTION_UP:
                        bubbleView.setScaleX(1.0f); bubbleView.setScaleY(1.0f);
                        if (moved) {
                            int dropX = (int) event.getRawX();
                            int dropY = (int) event.getRawY();
                            snapBubbleToEdge();
                            handleDropAt(dropX, dropY);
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
            headerText.setText("Kişi: " + contact + " (" + lang.toUpperCase() + ")");
            langCycleBtn.setText("DİL: " + lang.toUpperCase());
            autoToggleBtn.setText(auto ? "OTO SOHBET: AÇIK" : "OTO SOHBET: KAPALI");
        }
    }

    private void handleDropAt(int x, int y) {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        ChatAccessibilityService.TextNodeHit hit = (acc != null) ? acc.findHitAt(x, y) : null;
        if (hit == null) { runOcrAt(x, y, false); return; }
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String contact = acc.detectActiveContactName();
        String targetReplyLang = ContactLangStore.getContactLang(this, contact, prefs.getString("reply_lang", "fi"));

        if (acc.replaceInputBoxText(x, y, hit.text)) {
            TranslatorEngine.translate(hit.text, myLang, targetReplyLang, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String translatedText, String detectedLang) {
                    lastResultText = translatedText;
                    acc.replaceInputBoxText(x, y, translatedText);
                }
                @Override public void onError(String error) { }
            });
        } else {
            popupCard.setVisibility(View.GONE);
            TranslatorEngine.autoTranslateToTarget(hit.text, myLang, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String translatedText, String detectedLang) {
                    lastResultText = translatedText;
                    inlineManager.showInlineAt(hit.bounds, hit.text, translatedText);
                }
                @Override public void onError(String error) {
                    popupText.setText(error);
                    popupCard.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private void runOcrAt(int x, int y, boolean fullScreen) {
        ScreenCaptureService cap = ScreenCaptureService.instance;
        if (cap == null) {
            popupText.setText("Görsel/video yazısı için ana ekrandan '3. İzin: Ekran & Oyun OCR' açın.");
            popupCard.setVisibility(View.VISIBLE);
            return;
        }
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String hint = quickLangs[langIdx];
        if (fullScreen) {
            popupText.setText("Tüm ekran taranıyor (OCR)...");
            popupCard.setVisibility(View.VISIBLE);
        }
        Rect region = fullScreen ? null : new Rect(x - 320, y - 140, x + 320, y + 140);
        cap.captureRegion(region, fullScreen, hint, new OcrEngine.OcrCallback() {
            @Override public void onTextFound(String text) {
                TranslatorEngine.autoTranslateToTarget(text, myLang, new TranslatorEngine.Callback() {
                    @Override public void onSuccess(String translatedText, String detectedLang) {
                        lastResultText = translatedText;
                        if (!fullScreen && x > 0 && y > 0) {
                            popupCard.setVisibility(View.GONE);
                            inlineManager.showInlineAt(new Rect(x - 200, y - 45, x + 200, y + 45), text, translatedText);
                        } else {
                            headerText.setText("OCR • " + detectedLang.toUpperCase() + " → " + myLang.toUpperCase());
                            popupText.setText(translatedText);
                        }
                    }
                    @Override public void onError(String error) { popupText.setText(error); }
                });
            }
            @Override public void onError(String error) {
                popupText.setText(error);
                popupCard.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
        stopLiveSubtitleBox();
        clearInlineOverlays();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (bubbleView != null) wm.removeView(bubbleView);
        if (popupCard != null) wm.removeView(popupCard);
        if (subtitleBox != null) wm.removeView(subtitleBox);
    }
}
