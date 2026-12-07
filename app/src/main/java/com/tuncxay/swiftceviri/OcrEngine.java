package com.tuncxay.swiftceviri;

import android.graphics.Bitmap;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

public class OcrEngine {
    public interface OcrCallback {
        void onTextFound(String text);
        void onError(String error);
    }

    public static void recognizeBitmap(Bitmap bitmap, String scriptHint, OcrCallback cb) {
        if (bitmap == null) {
            cb.onError("Ekran goruntusu alinamadi.");
            return;
        }
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        TextRecognizer recognizer = getRecognizer(scriptHint);

        recognizer.process(image)
            .addOnSuccessListener(visionText -> {
                String result = visionText.getText().trim();
                recognizer.close();
                if (result.isEmpty()) {
                    cb.onError("Gorselde okunabilir yazi bulunamadi.");
                } else {
                    cb.onTextFound(result);
                }
            })
            .addOnFailureListener(e -> {
                recognizer.close();
                cb.onError("OCR hatasi: " + e.getMessage());
            });
    }

    private static TextRecognizer getRecognizer(String hint) {
        if ("ja".equals(hint)) {
            return TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build());
        } else if ("ko".equals(hint)) {
            return TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build());
        } else if ("zh".equals(hint)) {
            return TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        }
        return TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    }
}
