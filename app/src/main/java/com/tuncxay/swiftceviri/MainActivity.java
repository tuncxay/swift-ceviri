package com.tuncxay.swiftceviri;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_MEDIA_PROJ = 1001;
    private final String[] langNames = {"Türkçe (tr)", "Fince (fi)", "İngilizce (en)", "Almanca (de)", "Rusça (ru)", "Arapça (ar)", "İspanyolca (es)", "Fransızca (fr)", "Japonca (ja)", "Korece (ko)", "Çince (zh)"};
    private final String[] langCodes = {"tr", "fi", "en", "de", "ru", "ar", "es", "fr", "ja", "ko", "zh"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 64, 48, 64);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("SWIFT ÇEVİRİ v1.3 FINAL");
        title.setTextColor(Color.parseColor("#58A6FF"));
        title.setTextSize(24f);
        root.addView(title);

        Spinner myLangSpinner = new Spinner(this);
        myLangSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langNames));
        root.addView(myLangSpinner);

        Spinner replyLangSpinner = new Spinner(this);
        replyLangSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langNames));
        replyLangSpinner.setSelection(1);
        root.addView(replyLangSpinner);

        Button saveBtn = createBtn("Dilleri Kaydet & Çevrimdışı Modelleri İndir", "#238636");
        saveBtn.setOnClickListener(v -> {
            String myCode = langCodes[myLangSpinner.getSelectedItemPosition()];
            String replyCode = langCodes[replyLangSpinner.getSelectedItemPosition()];
            prefs.edit().putString("my_lang", myCode).putString("reply_lang", replyCode).apply();
            Toast.makeText(this, "Kaydedildi: " + myCode + " <-> " + replyCode, Toast.LENGTH_SHORT).show();
            TranslatorEngine.translate("Merhaba", myCode, replyCode, new TranslatorEngine.Callback() {
                @Override public void onSuccess(String t, String d) { Toast.makeText(MainActivity.this, "Dil modelleri hazır!", Toast.LENGTH_SHORT).show(); }
                @Override public void onError(String e) { Toast.makeText(MainActivity.this, e, Toast.LENGTH_LONG).show(); }
            });
        });
        root.addView(saveBtn);

        Button overlayBtn = createBtn("1. İzin: Üstte Gösterme (Baloncuk)", "#1F6FEB");
        overlayBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        root.addView(overlayBtn);

        Button accBtn = createBtn("2. İzin: Erişilebilirlik Hizmetini Aç", "#8957E5");
        accBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accBtn);

        Button ocrBtn = createBtn("3. İzin: Ekran & Oyun OCR Yakalamayı Aç", "#0969DA");
        ocrBtn.setOnClickListener(v -> {
            MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            if (mpm != null) startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJ);
        });
        root.addView(ocrBtn);

        Button startBtn = createBtn("▶ Yüzen Çeviri Baloncuğunu Başlat", "#D29922");
        startBtn.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Önce 1. İzni verin!", Toast.LENGTH_SHORT).show();
                return;
            }
            startService(new Intent(this, FloatingBubbleService.class));
            Toast.makeText(this, "Baloncuk aktif!", Toast.LENGTH_SHORT).show();
        });
        root.addView(startBtn);

        Button stopBtn = createBtn("■ Baloncuğu Kapat", "#DA3633");
        stopBtn.setOnClickListener(v -> {
            stopService(new Intent(this, FloatingBubbleService.class));
            stopService(new Intent(this, ScreenCaptureService.class));
        });
        root.addView(stopBtn);

        setContentView(scroll);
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
            Toast.makeText(this, "Ekran & Oyun OCR servisi aktif!", Toast.LENGTH_SHORT).show();
        }
    }

    private Button createBtn(String text, String color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(color));
        b.setAllCaps(false);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setPadding(36, 32, 36, 32);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 20, 0, 0);
        b.setLayoutParams(p);
        return b;
    }
}
