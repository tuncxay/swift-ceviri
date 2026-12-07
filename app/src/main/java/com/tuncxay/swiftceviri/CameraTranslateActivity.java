package com.tuncxay.swiftceviri;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class CameraTranslateActivity extends Activity {
    private static final int REQ_CAM = 301;
    private ImageView preview;
    private TextView ocrOutput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 64, 48, 64);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("📸 Kamera & Belge Çevirici");
        title.setTextColor(Color.parseColor("#58A6FF"));
        title.setTextSize(22f);
        root.addView(title);

        Button captureBtn = new Button(this);
        captureBtn.setText("📷 Tabela / Menü / Kitap Fotoğrafı Çek");
        captureBtn.setTextColor(Color.WHITE);
        captureBtn.setBackgroundColor(Color.parseColor("#238636"));
        captureBtn.setOnClickListener(v -> openCamera());
        root.addView(captureBtn);

        preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(600);
        root.addView(preview);

        ocrOutput = new TextView(this);
        ocrOutput.setText("Fotoğraf çekildiğinde metin otomatik okunup çevrilecektir.");
        ocrOutput.setTextColor(Color.WHITE);
        ocrOutput.setBackgroundColor(Color.parseColor("#161B22"));
        ocrOutput.setPadding(32, 32, 32, 32);
        ocrOutput.setTextSize(15f);
        root.addView(ocrOutput);

        setContentView(scroll);
        openCamera();
    }

    private void openCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
            return;
        }
        Intent takePic = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (takePic.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(takePic, REQ_CAM);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CAM && resultCode == RESULT_OK && data != null && data.getExtras() != null) {
            Bitmap bmp = (Bitmap) data.getExtras().get("data");
            if (bmp != null) {
                preview.setImageBitmap(bmp);
                ocrOutput.setText("Görsel okunuyor...");
                SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
                String myLang = prefs.getString("my_lang", "tr");
                OcrEngine.recognizeBitmap(bmp, "latin", new OcrEngine.OcrCallback() {
                    @Override
                    public void onTextFound(String text) {
                        ocrOutput.setText("Okunan:\n" + text + "\n\nÇevriliyor...");
                        TranslatorEngine.autoTranslateToTarget(text, myLang, new TranslatorEngine.Callback() {
                            @Override
                            public void onSuccess(String res, String d) {
                                ocrOutput.setText("Okunan (" + d.toUpperCase() + "):\n" + text + "\n\nÇeviri (" + myLang.toUpperCase() + "):\n" + res);
                            }
                            @Override
                            public void onError(String e) { ocrOutput.setText(e); }
                        });
                    }
                    @Override
                    public void onError(String error) { ocrOutput.setText(error); }
                });
            }
        }
    }
}
