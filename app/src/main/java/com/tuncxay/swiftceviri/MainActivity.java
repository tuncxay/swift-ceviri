package com.tuncxay.swiftceviri;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_MEDIA_PROJ = 1001;
    private final String[] langNames = {"🇹🇷 Türkçe", "🇫🇮 Fince", "🇬🇧 İngilizce", "🇩🇪 Almanca", "🇷🇺 Rusça", "🇸🇦 Arapça", "🇪🇸 İspanyolca", "🇫🇷 Fransızca", "🇯🇵 Japonca", "🇰🇷 Korece", "🇨🇳 Çince"};
    private final String[] langCodes = {"tr", "fi", "en", "de", "ru", "ar", "es", "fr", "ja", "ko", "zh"};
    private TextView overlayBadge, accBadge, ocrBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor("#090D16"));
        }
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#090D16"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(44, 56, 44, 64);
        scroll.addView(root);

        // Üst Başlık Kartı
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, 32);

        TextView logo = new TextView(this);
        logo.setText("⇄");
        logo.setTextColor(Color.WHITE);
        logo.setTextSize(22f);
        logo.setTypeface(null, Typeface.BOLD);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(roundRect("#2563EB", "#60A5FA", 32f, 2));
        LinearLayout.LayoutParams logoP = new LinearLayout.LayoutParams(108, 108);
        logoP.setMargins(0, 0, 28, 0);
        logo.setLayoutParams(logoP);
        header.addView(logo);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Swift Çeviri");
        title.setTextColor(Color.parseColor("#F8FAFC"));
        title.setTextSize(23f);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Anlık Sohbet, Ekran & Ses Çevirmeni • v1.4");
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(12.5f);
        titleCol.addView(sub);
        header.addView(titleCol);
        root.addView(header);

        // Dil Seçici Kartı
        LinearLayout langCard = createCard();
        TextView langHeader = sectionLabel("DİL ÇİFTİ AYARI");
        langCard.addView(langHeader);

        LinearLayout spinnerRow = new LinearLayout(this);
        spinnerRow.setOrientation(LinearLayout.HORIZONTAL);
        spinnerRow.setGravity(Gravity.CENTER_VERTICAL);
        spinnerRow.setPadding(0, 16, 0, 20);

        Spinner myLangSpinner = new Spinner(this);
        myLangSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langNames));
        myLangSpinner.setBackground(roundRect("#1E293B", "#334155", 24f, 2));
        LinearLayout.LayoutParams spP1 = new LinearLayout.LayoutParams(0, 116, 1f);
        myLangSpinner.setLayoutParams(spP1);
        spinnerRow.addView(myLangSpinner);

        TextView swapBtn = new TextView(this);
        swapBtn.setText("⇄");
        swapBtn.setTextColor(Color.parseColor("#38BDF8"));
        swapBtn.setTextSize(18f);
        swapBtn.setGravity(Gravity.CENTER);
        swapBtn.setPadding(20, 0, 20, 0);
        spinnerRow.addView(swapBtn);

        Spinner replyLangSpinner = new Spinner(this);
        replyLangSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langNames));
        replyLangSpinner.setSelection(1);
        replyLangSpinner.setBackground(roundRect("#1E293B", "#334155", 24f, 2));
        LinearLayout.LayoutParams spP2 = new LinearLayout.LayoutParams(0, 116, 1f);
        replyLangSpinner.setLayoutParams(spP2);
        spinnerRow.addView(replyLangSpinner);

        swapBtn.setOnClickListener(v -> {
            int p1 = myLangSpinner.getSelectedItemPosition();
            int p2 = replyLangSpinner.getSelectedItemPosition();
            myLangSpinner.setSelection(p2);
            replyLangSpinner.setSelection(p1);
        });
        langCard.addView(spinnerRow);

        Button saveBtn = createPillBtn("Çevrimdışı Dil Modellerini Kaydet & İndir", "#059669", "#34D399");
        saveBtn.setOnClickListener(v -> {
            String myCode = langCodes[myLangSpinner.getSelectedItemPosition()];
            String replyCode = langCodes[replyLangSpinner.getSelectedItemPosition()];
            prefs.edit().putString("my_lang", myCode).putString("reply_lang", replyCode).apply();
            Toast.makeText(this, "Modeller hazırlanıyor: " + myCode.toUpperCase() + " ⇄ " + replyCode.toUpperCase(), Toast.LENGTH_SHORT).show();
            TranslatorEngine.translate("Merhaba", myCode, replyCode, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String t, String d) { Toast.makeText(MainActivity.this, "Çevrimdışı modeller hazır!", Toast.LENGTH_SHORT).show(); }
                @Override public void onError(String e) { Toast.makeText(MainActivity.this, e, Toast.LENGTH_LONG).show(); }
            });
        });
        langCard.addView(saveBtn);
        root.addView(langCard);

        // İzinler Kartı
        LinearLayout permCard = createCard();
        permCard.addView(sectionLabel("SİSTEM İZİNLERİ"));

        overlayBadge = new TextView(this);
        permCard.addView(createPermRow("Üstte Gösterme (Yüzen Baloncuk)", overlayBadge, v ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));

        accBadge = new TextView(this);
        permCard.addView(createPermRow("Erişilebilirlik (Sohbet Okuma/Yazma)", accBadge, v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));

        ocrBadge = new TextView(this);
        permCard.addView(createPermRow("Ekran & Oyun OCR Yakalama", ocrBadge, v -> {
            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            if (mpm != null) startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJ);
        }));
        root.addView(permCard);

        // Baloncuk Kontrol Kartı
        LinearLayout actionCard = createCard();
        actionCard.addView(sectionLabel("YÜZEN ÇEVİRİ BALONCUĞU"));

        LinearLayout bubbleRow = new LinearLayout(this);
        bubbleRow.setOrientation(LinearLayout.HORIZONTAL);
        bubbleRow.setPadding(0, 16, 0, 0);

        Button startBtn = createPillBtn("▶ Başlat", "#2563EB", "#60A5FA");
        LinearLayout.LayoutParams bP1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f);
        bP1.setMargins(0, 0, 16, 0);
        startBtn.setLayoutParams(bP1);
        startBtn.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Önce Üstte Gösterme iznini açın!", Toast.LENGTH_SHORT).show();
                return;
            }
            startService(new Intent(this, FloatingBubbleService.class));
            Toast.makeText(this, "Yüzen baloncuk aktif!", Toast.LENGTH_SHORT).show();
        });
        bubbleRow.addView(startBtn);

        Button stopBtn = createPillBtn("■ Durdur", "#DC2626", "#F87171");
        LinearLayout.LayoutParams bP2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        stopBtn.setLayoutParams(bP2);
        stopBtn.setOnClickListener(v -> {
            stopService(new Intent(this, FloatingBubbleService.class));
            stopService(new Intent(this, ScreenCaptureService.class));
            updatePermissionBadges();
        });
        bubbleRow.addView(stopBtn);
        actionCard.addView(bubbleRow);
        root.addView(actionCard);

        // Ek Araçlar Kartı
        LinearLayout toolsCard = createCard();
        toolsCard.addView(sectionLabel("EK ÇEVİRİ ARAÇLARI"));

        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        toolRow.setPadding(0, 16, 0, 0);

        Button voiceBtn = createPillBtn("🎙️ Sesli & Metin", "#7C3AED", "#A78BFA");
        LinearLayout.LayoutParams tP1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tP1.setMargins(0, 0, 16, 0);
        voiceBtn.setLayoutParams(tP1);
        voiceBtn.setOnClickListener(v -> startActivity(new Intent(this, VoiceAndTextActivity.class)));
        toolRow.addView(voiceBtn);

        Button camBtn = createPillBtn("📸 Kamera OCR", "#0284C7", "#38BDF8");
        LinearLayout.LayoutParams tP2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        camBtn.setLayoutParams(tP2);
        camBtn.setOnClickListener(v -> startActivity(new Intent(this, CameraTranslateActivity.class)));
        toolRow.addView(camBtn);

        toolsCard.addView(toolRow);
        root.addView(toolsCard);

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionBadges();
    }

    private void updatePermissionBadges() {
        setBadge(overlayBadge, Settings.canDrawOverlays(this));
        setBadge(accBadge, isAccessibilityEnabled());
        setBadge(ocrBadge, ScreenCaptureService.instance != null);
    }

    private void setBadge(TextView badge, boolean active) {
        badge.setText(active ? "● Aktif" : "○ Aç");
        badge.setTextColor(Color.parseColor(active ? "#34D399" : "#FBBF24"));
        badge.setBackground(roundRect(active ? "#064E3B" : "#451A03", active ? "#10B981" : "#D97706", 20f, 2));
    }

    private boolean isAccessibilityEnabled() {
        String expected = new ComponentName(this, ChatAccessibilityService.class).flattenToString();
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        while (splitter.hasNext()) {
            if (splitter.next().equalsIgnoreCase(expected)) return true;
        }
        return false;
    }

    private LinearLayout createPermRow(String label, TextView badge, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundRect("#1E293B", "#334155", 22f, 2));
        row.setPadding(28, 24, 24, 24);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 16, 0, 0);
        row.setLayoutParams(rp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(13.5f);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv);

        badge.setTextSize(12f);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(22, 10, 22, 10);
        row.addView(badge);

        row.setOnClickListener(listener);
        return row;
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect("#111827", "#1F2937", 32f, 2));
        card.setPadding(32, 28, 32, 32);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, 24);
        card.setLayoutParams(p);
        return card;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#64748B"));
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setLetterSpacing(0.08f);
        return tv;
    }

    private Button createPillBtn(String text, String fillHex, String strokeHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13.5f);
        b.setTypeface(null, Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackground(roundRect(fillHex, strokeHex, 26f, 2));
        b.setPadding(28, 26, 28, 26);
        return b;
    }

    private GradientDrawable roundRect(String fillHex, String strokeHex, float radius, int strokeW) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(radius);
        d.setColor(Color.parseColor(fillHex));
        d.setStroke(strokeW, Color.parseColor(strokeHex));
        return d;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_MEDIA_PROJ && resultCode == RESULT_OK && data != null) {
            Intent svc = new Intent(this, ScreenCaptureService.class);
            svc.putExtra("resultCode", resultCode);
            svc.putExtra("data", data);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
            else startService(svc);
            updatePermissionBadges();
            Toast.makeText(this, "Ekran & Oyun OCR aktif!", Toast.LENGTH_SHORT).show();
        }
    }
}
