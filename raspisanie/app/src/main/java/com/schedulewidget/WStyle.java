package com.schedulewidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.HashMap;

/* JADX INFO: Access modifiers changed from: package-private */
/* loaded from: classes.dex */
public class WStyle {
    static final int CUSTOM = 5;
    int alpha;
    int c1;
    int c2;
    int scale;
    int theme;
    static final String[] NAMES = {"Океан", "Закат", "Лес", "Ночь", "Сирень", "Свой"};
    static final int[][] PRESETS = {new int[]{-14795662, -14003560}, new int[]{-44753, -2284426}, new int[]{-15511970, -11756950}, new int[]{-14473946, -12036765}, new int[]{-10060054, -9024606}};
    private static final HashMap<Long, Bitmap> CACHE = new HashMap<>();

    WStyle() {
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static SharedPreferences sp(Context context) {
        return context.getSharedPreferences("w", 0);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static WStyle get(Context context) {
        SharedPreferences sp = sp(context);
        WStyle wStyle = new WStyle();
        wStyle.theme = Math.max(0, Math.min(CUSTOM, sp.getInt("theme_all", 0)));
        wStyle.alpha = sp.getInt("alpha", 100);
        wStyle.scale = sp.getInt("scale", 100);
        int i = wStyle.theme;
        if (i == CUSTOM) {
            wStyle.c1 = sp.getInt("c1", -14795662);
            wStyle.c2 = sp.getInt("c2", -14003560);
        } else {
            int[] iArr = PRESETS[i];
            wStyle.c1 = iArr[0];
            wStyle.c2 = iArr[1];
        }
        return wStyle;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void putTheme(Context context, int i) {
        sp(context).edit().putInt("theme_all", i).apply();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void putCustom(Context context, int i, int i2) {
        sp(context).edit().putInt("theme_all", CUSTOM).putInt("c1", i).putInt("c2", i2).apply();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void putAlpha(Context context, int i) {
        sp(context).edit().putInt("alpha", i).apply();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void putScale(Context context, int i) {
        sp(context).edit().putInt("scale", i).apply();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public Bitmap bitmap() {
        return gradient(this.c1, this.c2);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static Bitmap gradient(int i, int i2) {
        long j = (i << 32) ^ (i2 & 4294967295L);
        HashMap<Long, Bitmap> hashMap = CACHE;
        Bitmap bitmap = hashMap.get(Long.valueOf(j));
        if (bitmap != null) {
            return bitmap;
        }
        if (hashMap.size() > 8) {
            hashMap.clear();
        }
        Bitmap createBitmap = Bitmap.createBitmap(480, 150, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        Paint paint = new Paint(1);
        float f = 150;
        float f2 = 480;
        paint.setShader(new LinearGradient(0.0f, f, f2, 0.0f, i, i2, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(0.0f, 0.0f, f2, f), 44.0f, 44.0f, paint);
        hashMap.put(Long.valueOf(j), createBitmap);
        return createBitmap;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static int parseHex(String str, int i) {
        try {
            String trim = str.trim();
            if (!trim.startsWith("#")) {
                trim = "#" + trim;
            }
            return (Color.parseColor(trim) & 16777215) | (-16777216);
        } catch (Exception e) {
            return i;
        }
    }
}
