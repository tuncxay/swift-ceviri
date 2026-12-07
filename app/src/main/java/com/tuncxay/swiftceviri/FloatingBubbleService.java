package com.tuncxay.swiftceviri;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class FloatingBubbleService extends Service {
    public static FloatingBubbleService instance;
    private WindowManager wm;
    private View bubbleView, radialMenuView, tooltipCard;
    private WindowManager.LayoutParams bubbleParams;
    private TextView tooltipHeader, tooltipBody;
    private TextToSpeech tts;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isMenuOpen = false;
    private String lastText = "";

    private final String[] langCodes = {"tr", "fi", "en", "de", "es", "fr", "ru", "ar", "ja", "ko"};
    private final String[] langNames = {"Türkçe", "Fince", "İngilizce", "Almanca", "İspanyolca", "Fransızca", "Rusça", "Arapça", "Japonca", "Korece"};
    private int sourceIdx = 0, targetIdx = 1;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        startNotif();

        SharedPreferences p = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String s = p.getString("source_lang", "tr"), t = p.getString("target_lang", "fi");
        for (int i = 0; i < langCodes.length; i++) {
            if (langCodes[i].equals(s)) sourceIdx = i;
            if (langCodes[i].equals(t)) targetIdx = i;
        }
        tts = new TextToSpeech(this, st -> { if (st == TextToSpeech.SUCCESS) tts.setLanguage(new Locale(langCodes[targetIdx])); });
        createBubble();
        createTooltip();
    }

    private void startNotif() {
        String id = "swift_bubble_ch";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(new NotificationChannel(id, "Swift Çeviri", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, id) : new Notification.Builder(this);
        startForeground(101, nb.setContentTitle("Swift Çeviri Aktif").setContentText("Büyüteci yazının üzerine sürükleyin").setSmallIcon(android.R.drawable.ic_menu_search).build());
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private int overlayType() { return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE; }

    private GradientDrawable oval(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    private GradientDrawable rect(int fill, int r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(r));
        g.setColor(fill);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private void createBubble() {
        TextView tv = new TextView(this);
        tv.setText("🔍");
        tv.setTextSize(22);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(oval(Color.parseColor("#EE1E2430"), Color.parseColor("#60A5FA")));
        tv.setElevation(dp(8));

        bubbleParams = new WindowManager.LayoutParams(dp(56), dp(56), overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = dp(16);
        bubbleParams.y = dp(260);

        tv.setOnTouchListener(new View.OnTouchListener() {
            int ix, iy; float tx, ty; boolean drag;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        ix = bubbleParams.x; iy = bubbleParams.y; tx = e.getRawX(); ty = e.getRawY(); drag = false;
                        v.setScaleX(1.12f); v.setScaleY(1.12f); return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int)(e.getRawX() - tx), dy = (int)(e.getRawY() - ty);
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) drag = true;
                        bubbleParams.x = ix + dx; bubbleParams.y = iy + dy;
                        wm.updateViewLayout(bubbleView, bubbleParams); return true;
                    case MotionEvent.ACTION_UP:
                        v.setScaleX(1f); v.setScaleY(1f);
                        if (!drag) toggleMenu();
                        else translateAt((int)e.getRawX(), (int)e.getRawY());
                        return true;
                }
                return false;
            }
        });
        bubbleView = tv;
        wm.addView(bubbleView, bubbleParams);
    }

    private void toggleMenu() { if (isMenuOpen) closeMenu(); else openMenu(); }

    private void openMenu() {
        if (isMenuOpen) return;
        isMenuOpen = true;
        bubbleView.setVisibility(View.GONE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = dm.widthPixels, h = dm.heightPixels;
        int cx = w - dp(54), cy = Math.max(dp(180), Math.min(bubbleParams.y, h - dp(220)));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#880B0F17"));
        root.setOnClickListener(v -> closeMenu());

        TextView closeBtn = circleBtn("✕", Color.WHITE, Color.parseColor("#111827"));
        closeBtn.setOnClickListener(v -> closeMenu());
        addAt(root, closeBtn, 54, 54, cx - dp(27), cy - dp(27));

        TextView pwrBtn = circleBtn("⏻", Color.parseColor("#2A161D"), Color.parseColor("#F87171"));
        pwrBtn.setOnClickListener(v -> { closeMenu(); stopSelf(); });
        addAt(root, pwrBtn, 44, 44, cx - dp(22), cy - dp(92));

        TextView homeBtn = circleBtn("⌂", Color.parseColor("#1E293B"), Color.WHITE);
        homeBtn.setOnClickListener(v -> { closeMenu(); startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
        addAt(root, homeBtn, 44, 44, cx - dp(22), cy + dp(48));

        addWrap(root, pillAction("📱", "Ekran", v -> { closeMenu(); runOcr(w/2, h/2, true); }), cx - dp(130), cy - dp(138));
        addWrap(root, pillAction("📷", "Kamera", v -> { closeMenu(); startActivity(new Intent(this, CameraTranslateActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }), cx - dp(190), cy - dp(82));
        addWrap(root, pillAction("🎙", "Ses & Metin", v -> { closeMenu(); startActivity(new Intent(this, VoiceAndTextActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }), cx - dp(180), cy + dp(52));

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(16), dp(10), dp(16), dp(10));
        pill.setBackground(rect(Color.parseColor("#F21E222D"), 28, Color.parseColor("#475569")));

        TextView srcTv = langLabel(langNames[sourceIdx]);
        TextView tgtTv = langLabel(langNames[targetIdx]);
        TextView swpTv = new TextView(this);
        swpTv.setText("⇄"); swpTv.setTextColor(Color.WHITE); swpTv.setGravity(Gravity.CENTER);
        swpTv.setBackground(oval(Color.parseColor("#3B82F6"), 0));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(34), dp(34));
        slp.setMargins(dp(10), 0, dp(10), 0);

        srcTv.setOnClickListener(v -> { sourceIdx = (sourceIdx + 1) % langCodes.length; srcTv.setText(langNames[sourceIdx]); saveLang(); });
        tgtTv.setOnClickListener(v -> { targetIdx = (targetIdx + 1) % langCodes.length; tgtTv.setText(langNames[targetIdx]); saveLang(); });
        swpTv.setOnClickListener(v -> { int t = sourceIdx; sourceIdx = targetIdx; targetIdx = t; srcTv.setText(langNames[sourceIdx]); tgtTv.setText(langNames[targetIdx]); saveLang(); });

        pill.addView(srcTv); pill.addView(swpTv, slp); pill.addView(tgtTv);
        addWrap(root, pill, dp(20), cy - dp(24));

        radialMenuView = root;
        wm.addView(radialMenuView, new WindowManager.LayoutParams(-1, -1, overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT));
    }

    private void closeMenu() {
        if (!isMenuOpen) return;
        isMenuOpen = false;
        if (radialMenuView != null) { wm.removeView(radialMenuView); radialMenuView = null; }
        bubbleView.setVisibility(View.VISIBLE);
    }

    private TextView circleBtn(String ic, int bg, int fg) {
        TextView t = new TextView(this); t.setText(ic); t.setTextColor(fg); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        t.setBackground(oval(bg, Color.parseColor("#475569"))); return t;
    }

    private TextView langLabel(String txt) {
        TextView t = new TextView(this); t.setText(txt); t.setTextColor(Color.WHITE); t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD); t.setPadding(dp(8), dp(4), dp(8), dp(4)); return t;
    }

    private View pillAction(String ic, String lbl, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.HORIZONTAL); b.setGravity(Gravity.CENTER_VERTICAL); b.setOnClickListener(l);
        TextView t = new TextView(this); t.setText(lbl); t.setTextColor(Color.WHITE); t.setTextSize(12);
        t.setPadding(dp(10), dp(4), dp(10), dp(4)); t.setBackground(rect(Color.parseColor("#DD1E293B"), 14, Color.parseColor("#475569")));
        TextView c = circleBtn(ic, Color.parseColor("#25324B"), Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46)); lp.leftMargin = dp(6);
        b.addView(t); b.addView(c, lp); return b;
    }

    private void addAt(FrameLayout p, View v, int wDp, int hDp, int x, int y) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(wDp), dp(hDp)); lp.leftMargin = x; lp.topMargin = y; p.addView(v, lp);
    }

    private void addWrap(FrameLayout p, View v, int x, int y) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2); lp.leftMargin = x; lp.topMargin = y; p.addView(v, lp);
    }

    private void saveLang() {
        getSharedPreferences("swift_prefs", MODE_PRIVATE).edit()
            .putString("source_lang", langCodes[sourceIdx]).putString("target_lang", langCodes[targetIdx]).putString("my_lang", langCodes[targetIdx]).apply();
    }

    private void createTooltip() {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(14), dp(10), dp(14), dp(10));
        c.setBackground(rect(Color.parseColor("#F5111827"), 16, Color.parseColor("#3B82F6"))); c.setVisibility(View.GONE);
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
        tooltipHeader = new TextView(this); tooltipHeader.setTextColor(Color.parseColor("#60A5FA")); tooltipHeader.setTextSize(12); tooltipHeader.setTypeface(null, Typeface.BOLD);

        TextView spk = new TextView(this); spk.setText("🔊"); spk.setPadding(dp(8), 2, dp(8), 2);
        spk.setOnClickListener(v -> { if (tts != null && !lastText.isEmpty()) { tts.setLanguage(new Locale(langCodes[targetIdx])); tts.speak(lastText, TextToSpeech.QUEUE_FLUSH, null, "t"); }});
        TextView cpy = new TextView(this); cpy.setText("📋"); cpy.setPadding(dp(8), 2, dp(8), 2);
        cpy.setOnClickListener(v -> { ClipboardManager cm = (ClipboardManager)getSystemService(CLIPBOARD_SERVICE); if (cm != null && !lastText.isEmpty()) { cm.setPrimaryClip(ClipData.newPlainText("Swift", lastText)); Toast.makeText(this, "Kopyalandı", Toast.LENGTH_SHORT).show(); }});
        TextView cls = new TextView(this); cls.setText("✕"); cls.setTextColor(Color.LTGRAY); cls.setPadding(dp(8), 2, 4, 2);
        cls.setOnClickListener(v -> c.setVisibility(View.GONE));

        r.addView(tooltipHeader, new LinearLayout.LayoutParams(0, -2, 1f)); r.addView(spk); r.addView(cpy); r.addView(cls);
        tooltipBody = new TextView(this); tooltipBody.setTextColor(Color.WHITE); tooltipBody.setTextSize(15); tooltipBody.setPadding(0, dp(6), 0, 2);
        c.addView(r); c.addView(tooltipBody);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(getResources().getDisplayMetrics().widthPixels - dp(32), -2, overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.y = dp(90);
        tooltipCard = c; wm.addView(tooltipCard, lp);
    }

    private void showTip(String h, String b) { mainHandler.post(() -> { tooltipHeader.setText(h); tooltipBody.setText(b); tooltipCard.setVisibility(View.VISIBLE); }); }

    private void translateAt(int x, int y) {
        ChatAccessibilityService acc = ChatAccessibilityService.instance;
        String src = langCodes[sourceIdx], tgt = langCodes[targetIdx];
        if (acc == null) { showTip("İzin Gerekli", "Metin okumak için Erişilebilirlik iznini açın."); return; }
        ChatAccessibilityService.NodeMatch m = acc.findNodeAt(x, y);
        if (m == null || m.text.isEmpty()) { runOcr(x, y, false); return; }

        if (m.editableNode != null) {
            showTip("Yanıt Çevriliyor...", m.text);
            TranslatorEngine.translate(m.text, src, tgt, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String res, String det) {
                    lastText = res;
                    boolean ok = acc.replaceInputText(m.editableNode, res);
                    showTip(ok ? "Kutuya Yazıldı (" + langNames[targetIdx] + ")" : langNames[sourceIdx] + " → " + langNames[targetIdx], res);
                }
                @Override public void onError(String err) { showTip("Hata", err); }
            });
        } else {
            showTip("Çevriliyor...", m.text);
            TranslatorEngine.autoTranslateToTarget(m.text, tgt, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String res, String det) { lastText = res; showTip(det.toUpperCase() + " → " + langNames[targetIdx], res); }
                @Override public void onError(String err) { showTip("Hata", err); }
            });
        }
    }

    private void runOcr(int x, int y, boolean full) {
        ScreenCaptureService cap = ScreenCaptureService.instance;
        if (cap == null) { showTip("OCR Kapalı", "Ana ekrandan 'Ekran & Oyun OCR' iznini açın."); return; }
        String src = langCodes[sourceIdx], tgt = langCodes[targetIdx];
        showTip("OCR Taranıyor...", full ? "Tüm ekran okunuyor..." : "Bölge okunuyor...");
        cap.captureAndTranslate(x, y, full, src, tgt, new OcrEngine.OcrCallback() {
            @Override public void onTextFound(String txt) {
                TranslatorEngine.autoTranslateToTarget(txt, tgt, new TranslatorEngine.Callback() {
                    @Override public void onSuccess(String res, String det) { lastText = res; showTip("OCR • " + det.toUpperCase() + " → " + langNames[targetIdx], res); }
                    @Override public void onError(String err) { showTip("Hata", err); }
                });
            }
            @Override public void onError(String err) { showTip("OCR Hatası", err); }
        });
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() {
        super.onDestroy(); instance = null;
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (bubbleView != null) wm.removeView(bubbleView);
        if (radialMenuView != null) wm.removeView(radialMenuView);
        if (tooltipCard != null) wm.removeView(tooltipCard);
    }
}
