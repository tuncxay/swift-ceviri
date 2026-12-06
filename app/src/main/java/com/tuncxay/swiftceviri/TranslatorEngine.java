package com.tuncxay.swiftceviri;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

public class TranslatorEngine {
    public interface Callback {
        void onSuccess(String translatedText, String detectedLang);
        void onError(String error);
    }

    public static void autoTranslateToTarget(String text, String targetLangCode, Callback cb) {
        if (text == null || text.trim().isEmpty()) {
            cb.onError("Cevrilecek metin bulunamadi.");
            return;
        }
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
                translate(text, source, targetLangCode, cb);
            })
            .addOnFailureListener(e -> translate(text, TranslateLanguage.ENGLISH, targetLangCode, cb));
    }

    public static void translate(String text, String sourceLang, String targetLang, Callback cb) {
        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(sourceLang)
                .setTargetLanguage(targetLang)
                .build();
        Translator translator = Translation.getClient(options);
        DownloadConditions conditions = new DownloadConditions.Builder().build();

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener(unused ->
                translator.translate(text)
                    .addOnSuccessListener(result -> {
                        cb.onSuccess(result, sourceLang);
                        translator.close();
                    })
                    .addOnFailureListener(e -> {
                        cb.onError("Ceviri hatasi: " + e.getMessage());
                        translator.close();
                    })
            )
            .addOnFailureListener(e -> {
                cb.onError("Dil modeli indirilemedi: " + e.getMessage());
                translator.close();
            });
    }
}
