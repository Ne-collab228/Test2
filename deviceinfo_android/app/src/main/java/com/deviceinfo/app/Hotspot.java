package com.deviceinfo.app;

import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;

import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Раздача интернета (точка доступа Wi-Fi, USB- и Bluetooth-модем): включена ли сейчас.
 *
 * Публичного API «раздаю ли я интернет» у обычных приложений нет, поэтому состояние определяется
 * несколькими способами, годится любой положительный ответ:
 *  1) скрытый метод WifiManager.isWifiApEnabled() (через рефлексию; на новых версиях Android может быть закрыт);
 *  2) сетевые интерфейсы раздачи, которые поднимаются только пока раздача включена (ap0, swlan0, rndis0, bt-pan…);
 *  3) системная рассылка WIFI_AP_STATE_CHANGED (состояние 13 — включена);
 *  4) системная рассылка TETHER_STATE_CHANGED (список активных интерфейсов раздачи).
 * Какой способ сработал и какие интерфейсы видны — записывается в {@link #diag}: в отчёте это видно, если
 * на конкретной прошивке ни один способ не работает.
 */
final class Hotspot {
    private Hotspot() {}

    static final String ACTION_AP = "android.net.wifi.WIFI_AP_STATE_CHANGED";
    static final String ACTION_TETHER = "android.net.conn.TETHER_STATE_CHANGED";
    /** WifiManager.WIFI_AP_STATE_ENABLED. */
    static final int AP_ENABLED = 13;

    /** Имена интерфейсов раздачи: точка доступа, USB- и Bluetooth-модем. */
    private static final Pattern IFACE = Pattern.compile("^(ap\\d+|swlan\\d+|softap\\d*|wlan[1-9]\\d*|rndis\\d+|ncm\\d+|usb\\d+|bt-pan|bnep\\d+)$");

    /** Сейчас раздача включена (последний результат {@link #detect}). */
    static volatile boolean on;
    /** Чем определено: пусто — раздача не обнаружена. */
    static volatile String how = "";
    /** Подробности для отчёта: что видно по каждому способу. */
    static volatile String diag = "способы ещё не проверялись";

    /** Последнее состояние по системным рассылкам (null — рассылок не было). */
    private static volatile Integer apState;
    private static volatile Boolean tetherActive;

    static boolean isTetherIface(String name) { return name != null && IFACE.matcher(name).matches(); }

    /** Сбросить сведения о рассылках (при старте службы). */
    static void reset() { apState = null; tetherActive = null; on = false; how = ""; }

    /** Учесть системную рассылку; true — это рассылка про раздачу. */
    static boolean fromIntent(Intent i) {
        if (i == null || i.getAction() == null) return false;
        if (ACTION_AP.equals(i.getAction())) {
            apState = i.getIntExtra("wifi_state", i.getIntExtra("android.net.wifi.WIFI_AP_STATE", -1));
            return true;
        }
        if (ACTION_TETHER.equals(i.getAction())) {
            ArrayList<String> act = null;
            try { act = i.getStringArrayListExtra("tetherArray"); } catch (Throwable ignored) { }
            tetherActive = act != null && !act.isEmpty();
            return true;
        }
        return false;
    }

    /** Опросить систему и обновить {@link #on}, {@link #how}, {@link #diag}. */
    static boolean detect(Context ctx) {
        StringBuilder d = new StringBuilder();
        String by = "";
        // 1) WifiManager.isWifiApEnabled()
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            java.lang.reflect.Method m = WifiManager.class.getDeclaredMethod("isWifiApEnabled");
            m.setAccessible(true);
            boolean v = (Boolean) m.invoke(wm);
            d.append("isWifiApEnabled=").append(v);
            if (v) by = "isWifiApEnabled";
        } catch (Throwable e) { d.append("isWifiApEnabled=недоступен"); }
        // 2) интерфейсы
        List<String> all = new ArrayList<>(), up = new ArrayList<>();
        try {
            java.util.Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            if (en != null) for (NetworkInterface ni : Collections.list(en)) {
                String n = ni.getName();
                boolean isUp = false;
                try { isUp = ni.isUp(); } catch (Throwable ignored) { }
                all.add(n + (isUp ? "↑" : ""));
                if (isUp && isTetherIface(n)) up.add(n);
            }
        } catch (Throwable e) { d.append(" · интерфейсы: ошибка"); }
        try { // запасной список имён из /sys/class/net (если Java-перечисление пустое)
            if (all.isEmpty()) {
                String[] names = new java.io.File("/sys/class/net").list();
                if (names != null) { java.util.Arrays.sort(names); all.addAll(java.util.Arrays.asList(names)); }
            }
        } catch (Throwable ignored) { }
        d.append(" · интерфейсы: ").append(all.isEmpty() ? "не видны" : String.join(" ", all));
        if (!up.isEmpty() && by.isEmpty()) by = "интерфейс " + up.get(0);
        // 3) и 4) системные рассылки
        Integer ap = apState; Boolean te = tetherActive;
        d.append(" · WIFI_AP_STATE=").append(ap == null ? "нет рассылки" : ap);
        d.append(" · TETHER=").append(te == null ? "нет рассылки" : te ? "активна" : "нет");
        if (by.isEmpty() && ap != null && ap == AP_ENABLED) by = "рассылка WIFI_AP_STATE";
        if (by.isEmpty() && Boolean.TRUE.equals(te)) by = "рассылка TETHER_STATE";
        how = by;
        diag = d.toString();
        on = !by.isEmpty();
        return on;
    }
}
