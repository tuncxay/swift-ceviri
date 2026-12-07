package com.tuncxay.swiftceviri;

import android.content.Context;
import android.content.SharedPreferences;

public class ContactLangStore {
    private static final String PREF = "swift_contact_langs";

    public static void setContactConfig(Context ctx, String contactKey, String langCode, boolean autoMode) {
        if (contactKey == null || contactKey.isEmpty()) return;
        SharedPreferences p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        p.edit()
         .putString("lang_" + contactKey, langCode)
         .putBoolean("auto_" + contactKey, autoMode)
         .apply();
    }

    public static String getContactLang(Context ctx, String contactKey, String fallback) {
        if (contactKey == null || contactKey.isEmpty()) return fallback;
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                  .getString("lang_" + contactKey, fallback);
    }

    public static boolean isAutoMode(Context ctx, String contactKey) {
        if (contactKey == null || contactKey.isEmpty()) return false;
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                  .getBoolean("auto_" + contactKey, false);
    }
}
