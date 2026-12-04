package com.schedulewidget;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

/* JADX INFO: Access modifiers changed from: package-private */
/* loaded from: classes.dex */
public class Ui {
    static boolean dark;
    static int ACCENT = -14003560;
    static int ACCENT_TEXT = -14003560;
    static int BG = -854791;
    static int CARD = -1;
    static int CARD_RUN = -1839873;
    static int BADGE_OFF = -1643790;
    static int TEXT = -14998477;
    static int MUTED = -8747879;
    static int HINT = -5195576;

    Ui() {
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static int mode(Context context) {
        return context.getSharedPreferences("ui", 0).getInt("mode", 0);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void setMode(Context context, int i) {
        context.getSharedPreferences("ui", 0).edit().putInt("mode", i).apply();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void init(Activity activity) {
        int mode = mode(activity);
        boolean z = true;
        boolean z2 = (activity.getResources().getConfiguration().uiMode & 48) == 32;
        if (mode != 2 && (mode != 0 || !z2)) {
            z = false;
        }
        dark = z;
        if (z) {
            ACCENT = -12619828;
            ACCENT_TEXT = -7359233;
            BG = -15657700;
            CARD = -14933459;
            CARD_RUN = -14535337;
            BADGE_OFF = -14011840;
            TEXT = -1446411;
            MUTED = -7102280;
            HINT = -10787207;
        } else {
            ACCENT = -14003560;
            ACCENT_TEXT = -14003560;
            BG = -854791;
            CARD = -1;
            CARD_RUN = -1839873;
            BADGE_OFF = -1643790;
            TEXT = -14998477;
            MUTED = -8747879;
            HINT = -5195576;
        }
        activity.setTheme(z ? android.R.style.Theme.Material.NoActionBar : android.R.style.Theme.Material.Light.NoActionBar);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static int dialogTheme() {
        return dark ? android.R.style.Theme.Material.Dialog.Alert : android.R.style.Theme.Material.Light.Dialog.Alert;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static int dp(Context context, float f) {
        return Math.round(f * context.getResources().getDisplayMetrics().density);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static GradientDrawable round(Context context, int i, float f) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(context, f));
        return gradientDrawable;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static TextView text(Context context, String str, float f, int i, boolean z) {
        TextView textView = new TextView(context);
        textView.setText(str);
        textView.setTextSize(f);
        textView.setTextColor(i);
        if (z) {
            textView.setTypeface(null, 1);
        }
        return textView;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static TextView pill(Context context, String str, int i, int i2) {
        TextView text = text(context, str, 13.0f, i2, true);
        text.setGravity(17);
        text.setPadding(dp(context, 14.0f), dp(context, 8.0f), dp(context, 14.0f), dp(context, 8.0f));
        text.setBackground(round(context, i, 18.0f));
        return text;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static LinearLayout.LayoutParams lp(int i, int i2) {
        return new LinearLayout.LayoutParams(i, i2);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static LinearLayout.LayoutParams margins(Context context, LinearLayout.LayoutParams layoutParams, float f, float f2, float f3, float f4) {
        layoutParams.setMargins(dp(context, f), dp(context, f2), dp(context, f3), dp(context, f4));
        return layoutParams;
    }
}
