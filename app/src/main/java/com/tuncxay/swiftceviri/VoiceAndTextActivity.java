package com.tuncxay.swiftceviri;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

public class VoiceAndTextActivity extends Activity {
    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;
    private EditText inputBox;
    private TextView resultBox;
    private String lastTranslated = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = getSharedPreferences("swift_prefs", MODE_PRIVATE);
        String myLang = prefs.getString("my_lang", "tr");
        String targetLang = prefs.getString("reply_lang", "fi");

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale(targetLang));
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 64, 48, 64);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("🎙️ Sesli & Yazılı Çeviri");
        title.setTextColor(Color.parseColor("#58A6FF"));
        title.setTextSize(22f);
        root.addView(title);

        inputBox = new EditText(this);
        inputBox.setHint("Metin yazın veya mikrofonla konuşun...");
        inputBox.setHintTextColor(Color.parseColor("#6E7681"));
        inputBox.setTextColor(Color.WHITE);
        inputBox.setBackgroundColor(Color.parseColor("#161B22"));
        inputBox.setPadding(32, 32, 32, 32);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 240);
        ip.setMargins(0, 32, 0, 24);
        inputBox.setLayoutParams(ip);
        root.addView(inputBox);

        Button micBtn = new Button(this);
        micBtn.setText("🎙️ Konuş (" + myLang.toUpperCase() + ")");
        micBtn.setTextColor(Color.WHITE);
        micBtn.setBackgroundColor(Color.parseColor("#8957E5"));
        micBtn.setOnClickListener(v -> startVoiceInput(myLang));
        root.addView(micBtn);

        Button transBtn = new Button(this);
        transBtn.setText("🔄 Çevir (" + myLang.toUpperCase() + " → " + targetLang.toUpperCase() + ")");
        transBtn.setTextColor(Color.WHITE);
        transBtn.setBackgroundColor(Color.parseColor("#238636"));
        transBtn.setOnClickListener(v -> {
            String txt = inputBox.getText().toString().trim();
            TranslatorEngine.translate(txt, myLang, targetLang, new TranslatorEngine.Callback() {
                @Override
                public void onSuccess(String res, String d) {
                    lastTranslated = res;
                    resultBox.setText(res);
                }
                @Override
                public void onError(String err) { resultBox.setText(err); }
            });
        });
        root.addView(transBtn);

        resultBox = new TextView(this);
        resultBox.setText("Çeviri sonucu burada görünecek...");
        resultBox.setTextColor(Color.parseColor("#3FB950"));
        resultBox.setBackgroundColor(Color.parseColor("#161B22"));
        resultBox.setPadding(32, 32, 32, 32);
        resultBox.setTextSize(16f);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 24, 0, 24);
        resultBox.setLayoutParams(rp);
        root.addView(resultBox);

        Button speakBtn = new Button(this);
        speakBtn.setText("🔊 Telaffuzu Dinle");
        speakBtn.setTextColor(Color.WHITE);
        speakBtn.setBackgroundColor(Color.parseColor("#1F6FEB"));
        speakBtn.setOnClickListener(v -> {
            if (!lastTranslated.isEmpty() && tts != null) {
                tts.speak(lastTranslated, TextToSpeech.QUEUE_FLUSH, null, "swift_tts");
            }
        });
        root.addView(speakBtn);

        setContentView(scroll);
    }

    private void startVoiceInput(String langCode) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 201);
            return;
        }
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) { Toast.makeText(VoiceAndTextActivity.this, "Dinleniyor...", Toast.LENGTH_SHORT).show(); }
            @Override public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) inputBox.setText(matches.get(0));
            }
            @Override public void onError(int e) { Toast.makeText(VoiceAndTextActivity.this, "Ses algılanamadı", Toast.LENGTH_SHORT).show(); }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float r) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(Bundle p) {}
            @Override public void onEvent(int e, Bundle b) {}
        });
        speechRecognizer.startListening(intent);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (speechRecognizer != null) speechRecognizer.destroy();
        super.onDestroy();
    }
}
