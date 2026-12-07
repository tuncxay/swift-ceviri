package com.tuncxay.swiftceviri;

import android.os.Handler;
import android.os.Looper;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import org.json.JSONArray;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.Executors;

public class TranslatorEngine {
    public interface Callback {
        void onSuccess(String translatedText, String detectedLang);
        void onError(String error);
    }

    public static void autoTranslateToTarget(String text, String targetLangCode, Callback cb) {
        if (text == null || text.trim().isEmpty()) {
            cb.onError("Çevrilecek metin yok.");
            return;
        }
        tryOnlineTranslate(text, "auto", targetLangCode, new Callback() {
            @Override
            public void onSuccess(String translatedText, String detectedLang) {
                cb.onSuccess(translatedText, detectedLang);
            }
            @Override
            public void onError(String err) {
                offlineAutoTranslate(text, targetLangCode, cb);
            }
        });
    }

    public static void translate(String text, String sourceLang, String targetLang, Callback cb) {
        if (text == null || text.trim().isEmpty()) {
            cb.onError("Çevrilecek metin yok.");
            return;
        }
        tryOnlineTranslate(text, sourceLang, targetLang, new Callback() {
            @Override
            public void onSuccess(String translatedText, String detectedLang) {
                cb.onSuccess(translatedText, detectedLang);
            }
            @Override
            public void onError(String err) {
                offlineTranslate(text, sourceLang, targetLang, cb);
            }
        });
    }

    private static void tryOnlineTranslate(String text, String src, String tgt, Callback cb) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String q = URLEncoder.encode(text, "UTF-8");
                String u = "https://translate.googleapis.com/translate_a/single?client=gtx&sl="
                        + src + "&tl=" + tgt + "&dt=t&q=" + q;
                HttpURLConnection conn = (HttpURLConnection) new URL(u).openConnection();
                conn.setConnectTimeout(3500);
                conn.setReadTimeout(4500);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0");
                if (conn.getResponseCode() != 200) throw new Exception("HTTP " + conn.getResponseCode());

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONArray root = new JSONArray(sb.toString());
                JSONArray sentences = root.getJSONArray(0);
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < sentences.length(); i++) {
                    out.append(sentences.getJSONArray(i).getString(0));
                }
                String detected = root.length() > 2 && !root.isNull(2) ? root.getString(2) : src;
                String finalRes = out.toString().trim();
                if (finalRes.isEmpty()) throw new Exception("Boş yanıt");

                new Handler(Looper.getMainLooper()).post(() -> cb.onSuccess(finalRes, detected));
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> cb.onError(e.getMessage()));
            }
        });
    }

    private static void offlineAutoTranslate(String text, String targetLangCode, Callback cb) {
        LanguageIdentification.getClient().identifyLanguage(text)
            .addOnSuccessListener(langCode -> {
                String source = (langCode == null || langCode.equals("und"))
                        ? TranslateLanguage.ENGLISH
                        : TranslateLanguage.fromLanguageTag(langCode);
                if (source == null) source = TranslateLanguage.ENGLISH;
                if (source.equals(targetLangCode)) {
                    source = targetLangCode.equals(TranslateLanguage.TURKISH)
                            ? TranslateLanguage.ENGLISH : TranslateLanguage.TURKISH;
                }
                offlineTranslate(text, source, targetLangCode, cb);
            })
            .addOnFailureListener(e -> offlineTranslate(text, TranslateLanguage.ENGLISH, targetLangCode, cb));
    }

    private static void offlineTranslate(String text, String sourceLang, String targetLang, Callback cb) {
        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(sourceLang)
                .setTargetLanguage(targetLang)
                .build();
        Translator translator = Translation.getClient(options);
        DownloadConditions conditions = new DownloadConditions.Builder().build();
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener(unused ->
                translator.translate(text)
                    .addOnSuccessListener(res -> { cb.onSuccess(res, sourceLang); translator.close(); })
                    .addOnFailureListener(e -> { cb.onError("Çeviri hatası: " + e.getMessage()); translator.close(); })
            )
            .addOnFailureListener(e -> { cb.onError("Model indirilemedi: " + e.getMessage()); translator.close(); });
    }
}
