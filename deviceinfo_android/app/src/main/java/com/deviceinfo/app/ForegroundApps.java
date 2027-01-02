package com.deviceinfo.app;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Какое приложение было на экране в каждую минуту — по журналу Android (нужен доступ к истории
 * использования). Это приложение, открытое на экране: кто грузил процессор в фоне, Android не сообщает.
 */
final class ForegroundApps {
    private ForegroundApps() {}

    private static final int RESUMED = 1, PAUSED = 2, SCREEN_ON = 15, SCREEN_OFF = 16,
            SHUTDOWN = 26, STARTUP = 27;
    /** Насколько раньше первой минуты читать журнал — чтобы знать, что уже было открыто. */
    private static final long LOOKBACK_MS = 6 * 3600_000L;
    /** Второе приложение за минуту называется, только если было на экране не меньше этого. */
    private static final long SECOND_MS = 15_000;

    /** Минута (мс / 60000) → «приложение» или «приложение, второе»; null — нет доступа или ошибка. */
    static Map<Long, String> byMinute(Context ctx, long fromWall, long toWall) {
        try {
            if (!WakeCauses.hasAccess(ctx)) return null;
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents evs = usm == null ? null : usm.queryEvents(fromWall - LOOKBACK_MS, toWall);
            if (evs == null) return null;
            Map<Long, Map<String, Long>> ms = new HashMap<>();
            // открытые окна в порядке открытия (их бывает два: разделённый экран, всплывающее окно)
            LinkedHashMap<String, String> open = new LinkedHashMap<>();
            boolean screen = true;
            long t = fromWall;
            UsageEvents.Event ev = new UsageEvents.Event();
            while (evs.hasNextEvent()) {
                evs.getNextEvent(ev);
                long at = Math.min(ev.getTimeStamp(), toWall);
                if (at > t) {
                    if (screen) add(ms, t, at, last(open));
                    t = at;
                }
                int type = ev.getEventType();
                String key = ev.getPackageName() + "/" + ev.getClassName();
                if (type == RESUMED) { open.remove(key); open.put(key, ev.getPackageName()); }
                // ACTIVITY_STOPPED не учитывается: у того же класса окна оно приходит уже после открытия
                // нового экземпляра и стёрло бы его; для закрытия достаточно PAUSED
                else if (type == PAUSED) open.remove(key);
                else if (type == SCREEN_ON) screen = true;
                else if (type == SCREEN_OFF) screen = false;
                else if (type == SHUTDOWN || type == STARTUP) open.clear();
            }
            if (screen && toWall > t) add(ms, t, toWall, last(open));

            Map<String, String> labels = new HashMap<>();
            Map<Long, String> out = new HashMap<>();
            for (Map.Entry<Long, Map<String, Long>> m : ms.entrySet()) {
                List<Map.Entry<String, Long>> l = new ArrayList<>(m.getValue().entrySet());
                Collections.sort(l, (x, y) -> Long.compare(y.getValue(), x.getValue()));
                StringBuilder b = new StringBuilder(label(ctx, labels, l.get(0).getKey()));
                if (l.size() > 1 && l.get(1).getValue() >= SECOND_MS) b.append(", ").append(label(ctx, labels, l.get(1).getKey()));
                out.put(m.getKey(), b.toString());
            }
            return out;
        } catch (Throwable e) { return null; }
    }

    private static String last(LinkedHashMap<String, String> open) {
        String pkg = null;
        for (String p : open.values()) pkg = p;
        return pkg;
    }

    /** Добавить отрезок [from, to) приложению pkg с разбиением по минутам. */
    private static void add(Map<Long, Map<String, Long>> ms, long from, long to, String pkg) {
        if (pkg == null) return;
        while (from < to) {
            long minute = from / 60_000, cut = Math.min(to, (minute + 1) * 60_000);
            Map<String, Long> m = ms.get(minute);
            if (m == null) { m = new HashMap<>(); ms.put(minute, m); }
            Long old = m.get(pkg);
            m.put(pkg, (old == null ? 0 : old) + cut - from);
            from = cut;
        }
    }

    private static String label(Context ctx, Map<String, String> cache, String pkg) {
        String s = cache.get(pkg);
        if (s == null) { s = WakeCauses.label(ctx.getPackageManager(), pkg); cache.put(pkg, s); }
        return s;
    }
}
