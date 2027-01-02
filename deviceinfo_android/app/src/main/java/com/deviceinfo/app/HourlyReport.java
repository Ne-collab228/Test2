package com.deviceinfo.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * Автоотчёты в GitHub, пока идёт слежение за расходом: каждый час — короткий (что было за час),
 * раз в сутки — полный. Файлы сжаты (.txt.gz); в каждой папке хранится не больше KEEP файлов,
 * лишние (самые старые) удаляются.
 *
 * За час копятся: события (экран, зарядка, музыка), ток / загрузка процессора / температура
 * при включённом экране (раз в 10 с из службы слежения) и итоги EnergyStats на начало периода.
 */
public final class HourlyReport {
    static final String PREFS = "hourly";
    static final String PREF_ON = "hourly_upload";
    static final int KEEP = 48;
    static final int MAX_EVENTS = 300;
    static final long DAY_MS = 24 * 3600_000L;
    static final int REQ_ALARM = 30;

    private HourlyReport() { }

    // ---------- накопление за период ----------
    static long startWall;
    static double startLevel = Double.NaN;
    /** Итоги на начало периода: {offMs, offPct, offAwake, onMs, onPct, auMs, auPct}. */
    static double[] base;
    static final List<String> events = new ArrayList<>();
    static int n; static double sumMa, minMa = Double.NaN, maxMa = Double.NaN;
    static int nLoad; static double sumLoad, maxLoad = Double.NaN;
    static double minT = Double.NaN, maxT = Double.NaN;
    /** Ряд по минутам при включённом экране: {минута (мс/60000), замеров, сумма мА, макс мА, замеров CPU, сумма CPU, макс CPU, макс °C}. */
    static final List<double[]> mins = new ArrayList<>();
    static final int MAX_MINS = 240, SHOW_MINS = 60;
    /** Кто будил за период (строка из extras) — для сводки вверху. */
    static String wakers;
    /** Приложение на экране по минутам (из extras, см. ForegroundApps); null — нет доступа. */
    static Map<Long, String> minApps;
    private static Boolean lastScreen, lastPlugged, lastAudio;
    /** VPN: состояние на последнем событии, когда оно было, и сколько времени за период с VPN и без него (мс). */
    private static Boolean lastVpn, lastHot;
    static long vpnWall, vpnOnMs, vpnOffMs, hotWall, hotOnMs, hotOffMs;
    /** Нагрузка CPU и ток при включённом экране за период отдельно с VPN и без него. */
    static VpnSplit.Load vpnLoad = new VpnSplit.Load();
    private static boolean loaded;
    /** Время последнего события и накопленное за период: экран включён, на зарядке, на зарядке с экраном. */
    static long lastEvWall, screenMs, chargeMs, chargeOnMs;
    /** Сколько раз за период служба делала замер при включённом экране (раз в 10 с). */
    static int ticks;
    /** С какого времени не удаётся отправить отчёт (0 — отправляется) и последняя ошибка. */
    static long failSince;
    static String failErr;

    static boolean enabled(Context c) {
        return c.getSharedPreferences(MainActivity.GH, Context.MODE_PRIVATE).getBoolean(PREF_ON, true);
    }

    /** Итоги EnergyStats вместе с идущим отрезком. */
    static double[] snapshot(EnergyStats s, long el, long upt, double lvl) {
        EnergyStats.Totals off = s.withOpen(false, el, upt, lvl), on = s.withOpen(true, el, upt, lvl);
        return new double[]{off.ms, off.pct, off.awakeMs, on.ms, on.pct, s.offAudio.ms + s.openAudioMs(el), s.offAudio.pct};
    }

    /** Начать новый период. */
    static synchronized void begin(EnergyStats s, long wall, long el, long upt, double lvl) {
        startWall = wall; startLevel = lvl;
        base = s == null ? null : snapshot(s, el, upt, lvl);
        events.clear();
        n = 0; sumMa = 0; minMa = Double.NaN; maxMa = Double.NaN;
        nLoad = 0; sumLoad = 0; maxLoad = Double.NaN;
        minT = Double.NaN; maxT = Double.NaN;
        mins.clear(); wakers = null; minApps = null;
        screenMs = 0; chargeMs = 0; chargeOnMs = 0; ticks = 0;
        lastEvWall = wall;
        vpnOnMs = 0; vpnOffMs = 0; vpnWall = wall; vpnLoad = new VpnSplit.Load();
        hotOnMs = 0; hotOffMs = 0; hotWall = wall;
        IdleNet.resetPeriod(el);
    }

    /** Время последней попытки отправки (по часам телефона). */
    static volatile long lastTry;
    /** Отчёт считается пропущенным, если с последней попытки прошло больше этого. */
    static final long OVERDUE_MS = 65 * 60_000L;

    /**
     * Часовой будильник неточный: в глубоком сне система может отложить его надолго, а обновление
     * приложения его снимает. Поэтому при каждом событии службы проверяется, не пропущен ли отчёт.
     */
    static boolean overdue(Context ctx, long wall) {
        try {
            if (!enabled(ctx)) return false;
            if (ctx.getSharedPreferences(MainActivity.GH, Context.MODE_PRIVATE).getString("token", "").isEmpty()) return false;
            long ref = Math.max(Math.max(lastTry, prefs(ctx).getLong("last_try", 0)), startWall);
            return overdue(ref, wall);
        } catch (Throwable e) { return false; }
    }

    static boolean overdue(long ref, long wall) { return ref > 0 && (wall - ref > OVERDUE_MS || wall < ref - DAY_MS); }

    /** Дополнительные разделы отчёта: экран за день и почему телефон мало спал (сеть, приложения). */
    static String extras(Context ctx, long from, long wall, long el, boolean period) {
        if (period) {
            Map<Long, String> fg = ForegroundApps.byMinute(ctx, from, wall);
            synchronized (HourlyReport.class) { minApps = fg; }
        }
        StringBuilder sb = new StringBuilder();
        String st = ScreenTime.summary(ctx, el, wall);
        if (st != null) sb.append("\n[Экран за день]\n").append(st).append('\n');
        StringBuilder w = new StringBuilder();
        long[] net = IdleNet.snapshot(period, el);
        String nt = IdleNet.text(net), hint = IdleNet.hint(net);
        if (nt != null) w.append("Сеть при выключенном экране: ").append(nt).append('\n');
        if (hint != null) w.append("  → ").append(hint).append('\n');
        List<WakeCauses.App> apps = null;
        try { apps = WakeCauses.query(ctx, from, wall); } catch (Throwable ignored) { }
        if (apps == null) w.append("Кто будил: нет доступа к истории использования (Device Info → Энергия → «Дать доступ»)\n");
        else w.append(WakeCauses.chart(apps, 8).line()).append('\n');
        if (apps != null && period) synchronized (HourlyReport.class) { wakers = WakeCauses.chart(apps, 3).line(); }
        sb.append("\n[Почему не спал / кто будил]\n").append(w);
        return sb.toString();
    }

    /** Накопленное {экран вкл, на зарядке, на зарядке с экраном} до момента wall (с идущим промежутком). */
    static synchronized long[] spans(long wall) {
        long sc = screenMs, ch = chargeMs, co = chargeOnMs;
        long dt = lastEvWall > 0 && wall > lastEvWall ? wall - lastEvWall : 0;
        if (Boolean.TRUE.equals(lastScreen)) sc += dt;
        if (Boolean.TRUE.equals(lastPlugged)) { ch += dt; if (Boolean.TRUE.equals(lastScreen)) co += dt; }
        return new long[]{sc, ch, co};
    }

    /**
     * Предупреждение, если замеров при включённом экране намного меньше ожидаемого (раз в 10 с) —
     * значит, система приостанавливала приложение. null — всё в порядке.
     */
    static synchronized String lowSamples(long wall) {
        long expected = spans(wall)[0] / 10_000;
        if (expected < 30 || ticks >= expected * 0.3) return null;
        return Util.f("замеров мало (%d из ~%d): похоже, система приостанавливала приложение (режим экономии?). "
                + "Помогает: Настройки → Батарея → Запуск приложений → Device Info → вручную, включить работу в фоне.", ticks, expected);
    }

    /** Поминутный ряд: последние SHOW_MINS минут при включённом экране; null — замеров не было. */
    private static String seriesText() {
        if (mins.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        int from = Math.max(0, mins.size() - SHOW_MINS);
        if (from > 0) b.append("(показаны последние ").append(SHOW_MINS).append(" из ").append(mins.size()).append(" минут)\n");
        for (int i = from; i < mins.size(); i++) {
            double[] m = mins.get(i);
            b.append(hm((long) m[0] * 60_000L)).append("  ");
            if (m[1] > 0) b.append(Util.f("ток %.0f (макс %.0f) мА", m[2] / m[1], m[3])); else b.append("ток —");
            if (m[4] > 0) b.append(Util.f(" · CPU %.0f %% (макс %.0f %%)", m[5] / m[4], m[6]));
            if (!Double.isNaN(m[7])) b.append(Util.f(" · %.1f °C", m[7]));
            String app = minApps == null ? null : minApps.get((long) m[0]);
            if (app != null) b.append(" · ").append(app);
            b.append('\n');
        }
        return b.toString();
    }

    /** Время (мс) минуты с наибольшим значением в колонке col ряда; -1 — нет данных. */
    private static long peak(int col) {
        long best = -1; double v = Double.NEGATIVE_INFINITY;
        for (double[] m : mins) if (!Double.isNaN(m[col]) && m[col] > v) { v = m[col]; best = (long) m[0] * 60_000L; }
        return best;
    }

    private static String at(long wall) { return wall < 0 ? "" : " в " + hm(wall); }

    private static String hm(long wall) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(wall)); }

    private static void ev(long wall, String what, double lvl) {
        if (events.size() >= MAX_EVENTS) return;
        events.add(hm(wall) + " " + what + (Double.isNaN(lvl) ? "" : Util.f(" · %.0f %%", lvl)));
    }

    /** Событие из службы слежения (экран / батарея / зарядка). Записываются только изменения. */
    static synchronized void event(long wall, double lvl, boolean screen, boolean plugged, boolean audio, double tempC) {
        if (startWall == 0) startWall = wall;
        if (Double.isNaN(startLevel)) startLevel = lvl;
        temp(tempC);
        long[] sp = spans(wall);
        screenMs = sp[0]; chargeMs = sp[1]; chargeOnMs = sp[2];
        if (wall > lastEvWall) lastEvWall = wall;
        if (lastScreen == null || lastScreen != screen) ev(wall, screen ? "экран вкл" : "экран выкл", lvl);
        if (lastPlugged == null || lastPlugged != plugged) {
            if (lastPlugged != null || plugged) ev(wall, plugged ? "зарядка подключена" : "зарядка отключена", lvl);
        }
        if (lastAudio == null || lastAudio != audio) {
            if (lastAudio != null || audio) ev(wall, audio ? "играет звук" : "звук выкл", lvl);
        }
        lastScreen = screen; lastPlugged = plugged; lastAudio = audio;
    }

    /** Накопленное за период время {с VPN, без VPN} до момента wall (с идущим промежутком), мс. */
    static synchronized long[] vpnSpans(long wall) {
        long on = vpnOnMs, off = vpnOffMs;
        long dt = vpnWall > 0 && wall > vpnWall ? Math.min(wall - vpnWall, 6 * 3600_000L) : 0;
        if (Boolean.TRUE.equals(lastVpn)) on += dt; else if (Boolean.FALSE.equals(lastVpn)) off += dt;
        return new long[]{on, off};
    }

    /** Состояние VPN из службы слежения: накапливает время с VPN и без него, переключения идут в [События]. */
    static synchronized void vpn(long wall, double lvl, boolean on) {
        long[] sp = vpnSpans(wall);
        vpnOnMs = sp[0]; vpnOffMs = sp[1];
        if (wall > vpnWall) vpnWall = wall;
        if (lastVpn != null && lastVpn != on) ev(wall, on ? "VPN вкл" : "VPN выкл", lvl);
        lastVpn = on;
    }

    /** Накопленное за период время {с раздачей интернета, без раздачи} до момента wall (с идущим промежутком), мс. */
    static synchronized long[] hotSpans(long wall) {
        long on = hotOnMs, off = hotOffMs;
        long dt = hotWall > 0 && wall > hotWall ? Math.min(wall - hotWall, 6 * 3600_000L) : 0;
        if (Boolean.TRUE.equals(lastHot)) on += dt; else if (Boolean.FALSE.equals(lastHot)) off += dt;
        return new long[]{on, off};
    }

    /** Состояние раздачи интернета из службы слежения: время с раздачей и без, переключения идут в [События]. */
    static synchronized void hotspot(long wall, double lvl, boolean on) {
        long[] sp = hotSpans(wall);
        hotOnMs = sp[0]; hotOffMs = sp[1];
        if (wall > hotWall) hotWall = wall;
        if (lastHot != null && lastHot != on) ev(wall, on ? "раздача интернета вкл" : "раздача интернета выкл", lvl);
        lastHot = on;
    }

    private static void temp(double t) {
        if (Double.isNaN(t) || t < -20 || t > 90) return;
        minT = Double.isNaN(minT) ? t : Math.min(minT, t);
        maxT = Double.isNaN(maxT) ? t : Math.max(maxT, t);
    }

    /** Замер при включённом экране (раз в 10 с): ток разряда мА, загрузка CPU %, температура °C. */
    static void sample(double drainMa, double loadPct, double tempC) { sample(drainMa, loadPct, tempC, VpnSplit.mode()); }

    /** То же; vpn — включён ли VPN в момент замера (нагрузка с VPN и без него считается отдельно). */
    static void sample(double drainMa, double loadPct, double tempC, boolean vpn) {
        sample(drainMa, loadPct, tempC, vpn ? VpnSplit.VPN : VpnSplit.PLAIN);
    }

    /** То же; mode — режим в момент замера: VpnSplit.PLAIN, VPN или HOT (раздача интернета). */
    static synchronized void sample(double drainMa, double loadPct, double tempC, int mode) {
        ticks++;
        vpnLoad.add(mode, drainMa, loadPct);
        VpnSplit.sample(mode, drainMa, loadPct);
        if (!Double.isNaN(drainMa) && drainMa > 0 && drainMa < 8000) {
            n++; sumMa += drainMa;
            minMa = Double.isNaN(minMa) ? drainMa : Math.min(minMa, drainMa);
            maxMa = Double.isNaN(maxMa) ? drainMa : Math.max(maxMa, drainMa);
        }
        if (!Double.isNaN(loadPct)) {
            nLoad++; sumLoad += loadPct;
            maxLoad = Double.isNaN(maxLoad) ? loadPct : Math.max(maxLoad, loadPct);
        }
        temp(tempC);
        addMinute(System.currentTimeMillis(), drainMa, loadPct, tempC);
    }

    /** Добавить замер в поминутный ряд. */
    static synchronized void addMinute(long wall, double ma, double load, double tempC) {
        double m = Math.floor(wall / 60_000.0);
        double[] b = mins.isEmpty() ? null : mins.get(mins.size() - 1);
        if (b == null || b[0] != m) {
            b = new double[]{m, 0, 0, Double.NaN, 0, 0, Double.NaN, Double.NaN};
            mins.add(b);
            if (mins.size() > MAX_MINS) mins.remove(0);
        }
        if (!Double.isNaN(ma) && ma > 0 && ma < 8000) { b[1]++; b[2] += ma; b[3] = Double.isNaN(b[3]) ? ma : Math.max(b[3], ma); }
        if (!Double.isNaN(load)) { b[4]++; b[5] += load; b[6] = Double.isNaN(b[6]) ? load : Math.max(b[6], load); }
        if (!Double.isNaN(tempC) && tempC > -20 && tempC < 90) b[7] = Double.isNaN(b[7]) ? tempC : Math.max(b[7], tempC);
    }

    /** Замер из службы: ток, последняя загрузка CPU (если свежая), температура батареи. */
    static void sample(Context ctx) {
        try {
            double[] r = BatteryMeter.read(ctx);
            double ma = r == null || r[2] != 0 ? Double.NaN : -r[3] * BatteryMeter.sign();
            long now = SystemClock.elapsedRealtime();
            long lt = CpuPage.LOAD.lastT();
            double load = lt < 0 || now - lt > 30_000 ? Double.NaN : CpuPage.LOAD.last();
            Intent b = ctx.registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            double t = b == null ? Double.NaN : b.getIntExtra("temperature", Integer.MIN_VALUE) / 10.0;
            sample(ma, load, t);
        } catch (Throwable ignored) { }
    }

    // ---------- текст ----------
    static String fmtPeriod(long from, long to) {
        SimpleDateFormat d = new SimpleDateFormat("dd.MM HH:mm", Locale.US);
        return d.format(new Date(from)) + " – " + hm(to) + " (" + Util.duration((to - from) / 1000.0) + ")"
                + new SimpleDateFormat(", Z", Locale.US).format(new Date(to));
    }

    /** Короткий отчёт за период до момента wall. */
    static String text(EnergyStats s, String version, long wall, long el, long upt, double lvl) {
        return text(s, version, wall, el, upt, lvl, null);
    }

    /** extra — дополнительные разделы перед событиями (см. extras). */
    static synchronized String text(EnergyStats s, String version, long wall, long el, long upt, double lvl, String extra) {
        StringBuilder sb = new StringBuilder();
        sb.append("Device Info ").append(version).append(" — часовой отчёт\n")
                .append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\n");
        long from = startWall > 0 ? startWall : wall;
        sb.append("Период: ").append(fmtPeriod(from, wall)).append('\n');
        if (!Double.isNaN(startLevel) && !Double.isNaN(lvl))
            sb.append(Util.f("Заряд: %.0f %% → %.0f %% (%+.0f %%)\n", startLevel, lvl, lvl - startLevel));
        if (startLevel >= 99.5 && lvl >= 99.5)
            sb.append("  Заряд держался на 100 % — расход по процентам не виден (после зарядки Honor какое-то время показывает 100 %).\n");
        if (failSince > 0)
            sb.append("Не удавалось отправить с ").append(hm(failSince)).append(failErr != null ? " (" + failErr + ")" : "")
                    .append(" — здесь весь период\n");
        final int sumPos = sb.length();
        final List<String> an = new ArrayList<>();
        final StringBuilder sm = new StringBuilder();
        if (s != null) {
            double[] now = snapshot(s, el, upt, lvl);
            double[] b0 = base != null && base.length == now.length ? base : new double[now.length];
            if (now[0] < b0[0] || now[3] < b0[3] || now[5] < b0[5]) b0 = new double[now.length]; // статистику сбросили
            double offMs = Math.max(0, now[0] - b0[0]), offPct = Math.max(0, now[1] - b0[1]), offAw = Math.max(0, now[2] - b0[2]);
            double onMs = Math.max(0, now[3] - b0[3]), onPct = Math.max(0, now[4] - b0[4]);
            double auMs = Math.max(0, now[5] - b0[5]), auPct = Math.max(0, now[6] - b0[6]);
            if (offMs >= 5 * 60_000) {
                sm.append("Простой: ").append(Util.duration(offMs / 1000.0));
                if (offMs >= 20 * 60_000) sm.append(Util.f(" · %.1f %%/ч", offPct / (offMs / 3600_000.0)));
                else sm.append(Util.f(" · ушло %.0f %%", offPct));
                sm.append(Util.f(" · процессор спал %.0f %%\n", 100 * (1 - Math.min(1, offAw / offMs))));
                if (offMs >= 20 * 60_000) {
                    double rate = offPct / (offMs / 3600_000.0), sleep = 100 * (1 - Math.min(1, offAw / offMs));
                    if (rate >= 3) an.add(Util.f("простой %.1f %%/ч — выше нормы (до ~1 %%/ч)", rate));
                    if (sleep < 30) an.add(Util.f("мало глубокого сна в простое: %.0f %%", sleep));
                }
            } else sm.append("Простой: почти не было (").append(Util.duration(offMs / 1000.0)).append(")\n");
            sm.append("Экран: ").append(Util.duration(onMs / 1000.0)).append(Util.f(" · ушло %.0f %%", onPct));
            if (onMs >= 10 * 60_000) sm.append(Util.f(" (≈ %.0f %%/ч)", onPct / (onMs / 3600_000.0)));
            sm.append('\n');
            if (auMs > 0) sm.append("Звук при выкл. экране: ").append(Util.duration(auMs / 1000.0)).append(Util.f(" · ушло %.0f %%\n", auPct));
            sb.append("\n[Экран выключен]\n");
            sb.append("Время: ").append(Util.duration(offMs / 1000.0)).append(Util.f(" · ушло %.0f %%", offPct));
            if (offMs >= 30 * 60_000) sb.append(Util.f(" (≈ %.1f %%/ч)", offPct / (offMs / 3600_000.0)));
            sb.append('\n');
            if (offMs >= 5 * 60_000) sb.append(Util.f("Процессор спал: %.0f %% времени\n", 100 * (1 - Math.min(1, offAw / offMs))));
            if (auMs > 0) sb.append("Играл звук (музыка, видео): ").append(Util.duration(auMs / 1000.0))
                    .append(Util.f(" · ушло %.0f %% (в простой не входит)\n", auPct));
            sb.append("\n[Экран включён]\n");
            sb.append("Время: ").append(Util.duration(onMs / 1000.0)).append(Util.f(" · ушло %.0f %%", onPct));
            if (onMs >= 10 * 60_000) sb.append(Util.f(" (≈ %.0f %%/ч)", onPct / (onMs / 3600_000.0)));
            sb.append('\n');
        }
        long[] sp = spans(wall);
        if (sp[1] > 0) sb.append("\nНа зарядке: ").append(Util.duration(sp[1] / 1000.0))
                .append(" (экран вкл ").append(Util.duration(sp[2] / 1000.0)).append(" / выкл ")
                .append(Util.duration(Math.max(0, sp[1] - sp[2]) / 1000.0)).append(") — в расход выше не входит\n");
        long[] vs = vpnSpans(wall);
        if (vs[0] + vs[1] >= 60_000) {
            String v = vs[0] <= 0 ? "не был включён" : vs[1] <= 0 ? "был включён весь период"
                    : "включён " + Util.duration(vs[0] / 1000.0) + " из " + Util.duration((vs[0] + vs[1]) / 1000.0)
                    + Util.f(" (%.0f %%)", 100.0 * vs[0] / (vs[0] + vs[1]));
            sb.append("\n[VPN]\nVPN ").append(v).append('\n');
            sm.append("VPN: ").append(v).append('\n');
        }
        long[] hs = hotSpans(wall);
        if (hs[0] + hs[1] >= 60_000) {
            String h = hs[0] <= 0 ? "не была включена" : hs[1] <= 0 ? "была включена весь период"
                    : "включена " + Util.duration(hs[0] / 1000.0) + " из " + Util.duration((hs[0] + hs[1]) / 1000.0)
                    + Util.f(" (%.0f %%)", 100.0 * hs[0] / (hs[0] + hs[1]));
            sb.append("\n[Раздача интернета]\nРаздача ").append(h).append('\n');
            sm.append("Раздача интернета: ").append(h).append('\n');
            if (hs[0] >= 10 * 60_000) an.add("раздача интернета " + h + " — держит телефон бодрым, расход в простое выше обычного");
        }
        String low = lowSamples(wall);
        if (low != null) sb.append("Внимание: ").append(low).append('\n');
        if (n > 0) sb.append(Util.f("Ток: в среднем %.0f мА, от %.0f до %.0f мА (%d замеров)\n", sumMa / n, minMa, maxMa, n));
        if (nLoad > 0) sb.append(Util.f("Загрузка CPU: в среднем %.0f %%, макс %.0f %%\n", sumLoad / nLoad, maxLoad));
        if (vpnLoad.any()) sb.append("\n[Нагрузка с VPN, без VPN и с раздачей (экран включён)]\n").append(VpnSplit.loadLines(vpnLoad, "Нагрузка"));
        if (!Double.isNaN(minT)) sb.append(Util.f("\nТемпература батареи: %.1f–%.1f °C\n", minT, maxT));
        String series = seriesText();
        if (series != null) sb.append("\n[Ток и CPU по минутам (экран включён)]\n").append(series);
        if (n > 0) sm.append(Util.f("Ток с экраном: в среднем %.0f мА, пик %.0f мА\n", sumMa / n, maxMa));
        if (nLoad > 0) sm.append(Util.f("CPU: в среднем %.0f %%, макс %.0f %%\n", sumLoad / nLoad, maxLoad));
        if (vpnLoad.any()) {
            sm.append("Нагрузка с VPN: ").append(vpnLoad.line(VpnSplit.VPN)).append('\n');
            sm.append("Нагрузка без VPN: ").append(vpnLoad.line(VpnSplit.PLAIN)).append('\n');
            if (vpnLoad.has(VpnSplit.HOT)) sm.append("Нагрузка с раздачей: ").append(vpnLoad.line(VpnSplit.HOT)).append('\n');
        }
        if (!Double.isNaN(minT)) sm.append(Util.f("Температура батареи: %.1f–%.1f °C\n", minT, maxT));
        if (wakers != null) sm.append("Кто будил: ").append(wakers).append('\n');
        if (!Double.isNaN(maxMa) && maxMa >= 1500) an.add(Util.f("пик тока %.0f мА%s", maxMa, at(peak(3))));
        if (!Double.isNaN(maxLoad) && maxLoad >= 90) an.add(Util.f("CPU до %.0f %%%s", maxLoad, at(peak(6))));
        if (!Double.isNaN(maxT) && maxT >= 40) an.add(Util.f("нагрев батареи до %.1f °C", maxT));
        if (low != null) an.add("мало замеров тока/CPU — система приостанавливала приложение");
        if (failSince > 0) an.add("не удавалось отправить отчёт с " + hm(failSince));
        int scrOn = 0;
        for (String e : events) if (e.contains("экран вкл")) scrOn++;
        if (scrOn >= 15) an.add("экран включали " + scrOn + " раз за период");
        if (!Double.isNaN(startLevel) && !Double.isNaN(lvl) && startLevel - lvl >= 10 && sp[1] == 0)
            an.add(Util.f("заряд упал на %.0f %% за период", startLevel - lvl));
        sm.append(an.isEmpty() ? "Аномалии: нет\n" : "Аномалии (" + an.size() + "):\n");
        for (String a : an) sm.append("  ! ").append(a).append('\n');
        sb.insert(sumPos, "\n[Сводка]\n" + sm);
        double[] cs = ChargeLog.startMs >= from || ChargeLog.charging || ChargeLog.lastT() >= from ? ChargeLog.summary() : null;
        if (cs != null) {
            sb.append("\n[Зарядка]\n").append(Util.f("%.0f → %.0f %% за %s · пик %.1f Вт, в среднем %.1f Вт\n",
                    cs[2], cs[3], Util.duration(cs[4] / 1000.0), cs[0], cs[1]));
            if (ChargeLog.startMs > 0 && ChargeLog.startMs < from)
                sb.append("(зарядка с ").append(hm(ChargeLog.startMs)).append(ChargeLog.charging ? ", идёт" : "").append(")\n");
            else if (ChargeLog.charging) sb.append("(идёт)\n");
            String v = ChargeLog.verdict(cs[0]);
            if (v != null) sb.append(v).append('\n');
        }
        if (extra != null) sb.append(extra);
        sb.append("\n[События]\n");
        if (events.isEmpty()) sb.append("нет\n");
        for (String e : events) sb.append(e).append('\n');
        if (events.size() >= MAX_EVENTS) sb.append("… (дальше не записано)\n");
        if (s != null) {
            sb.append("\n[С начала слежения]\n");
            if (s.since > 0) sb.append("Слежение с ").append(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(s.since))).append('\n');
            EnergyStats.Totals off = s.withOpen(false, el, upt, lvl), on = s.withOpen(true, el, upt, lvl);
            double offR = EnergyStats.offRate(off), onR = EnergyStats.onRate(on), sl = s.longSleepShare();
            sb.append("Простой: ").append(Double.isNaN(offR) ? Util.f("сбор данных (%.1f из 2 ч)", off.ms / 3600_000.0)
                    : Util.f("%.2f %%/ч · %s", offR, EnergyPage.GRADE[EnergyStats.offGrade(offR)])).append('\n');
            sb.append("Экран: ").append(Double.isNaN(onR) ? Util.f("сбор данных (%.0f из 30 мин)", on.ms / 60_000.0)
                    : Util.f("%.1f %%/ч", onR)).append('\n');
            sb.append("Глубокий сон: ").append(Double.isNaN(sl) ? "сбор данных"
                    : Util.f("%.0f %% · %s", sl * 100, EnergyPage.SLEEP[EnergyStats.sleepGrade(sl)])).append('\n');
            if (s.offAudio.ms > 0) sb.append("Звук при выключенном экране: ").append(Util.duration(s.offAudio.ms / 1000.0))
                    .append(Util.f(" · ушло %.0f %%\n", s.offAudio.pct));
            sb.append(vpnCompare(el, upt, lvl));
        }
        return sb.toString();
    }

    /** Строки «VPN вкл / VPN выкл» с накопленным расходом для отчётов; пусто, если данных нет. */
    static String vpnCompare(long el, long upt, double lvl) {
        if (!VpnSplit.hasData()) return "";
        VpnSplit.Side a = VpnSplit.withVpn(el, upt, lvl), b = VpnSplit.noVpn(el, upt, lvl);
        StringBuilder sb = new StringBuilder();
        sb.append("VPN вкл: ").append(VpnSplit.line(a)).append('\n');
        sb.append("VPN выкл: ").append(VpnSplit.line(b)).append('\n');
        String d = VpnSplit.diff(a, b, 0);
        if (d != null) sb.append("Разница (с VPN − без): ").append(d).append('\n');
        if (VpnSplit.hasHotData()) {
            VpnSplit.Side h = VpnSplit.hot(el, upt, lvl);
            sb.append("Раздача вкл: ").append(VpnSplit.line(h)).append('\n');
            String dh = VpnSplit.diff(h, b, 0);
            if (dh != null) sb.append("Разница (раздача − обычный режим): ").append(dh).append('\n');
            sb.append("  («VPN вкл» и «VPN выкл» — без времени с раздачей интернета, оно считается отдельно)\n");
        }
        sb.append(VpnSplit.loadLines(VpnSplit.load, "Нагрузка (экран вкл)"));
        return sb.toString();
    }

    /** Полный отчёт по всем вкладкам (раз в сутки). */
    static String fullText(Context app, String version) {
        List<Page> pages = Pages.create();
        for (Page p : pages) { try { synchronized (p) { p.tick(app); } } catch (Throwable ignored) { } }
        try { Thread.sleep(1500); } catch (InterruptedException ignored) { }
        for (Page p : pages) { try { synchronized (p) { p.tick(app); } } catch (Throwable ignored) { } }
        StringBuilder sb = new StringBuilder();
        sb.append("Device Info ").append(version).append(" — суточный отчёт (полный)\n")
                .append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\n")
                .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date())).append('\n')
                .append("Снят в фоне службой слежения\n");
        // самое важное — первым: сводка, затем «Энергия» и «Батарея», остальные вкладки ниже
        sb.append("\n===== Сводка =====\n").append(dailySummary(app, pages));
        List<Page> sorted = new ArrayList<>(pages);
        Collections.sort(sorted, (x, y) -> Integer.compare(rank(x.title()), rank(y.title()))); // сортировка устойчивая
        for (Page p : sorted) sb.append("\n===== ").append(p.title()).append(" =====\n").append(MainActivity.buildSafe(p, app).toText());
        return GitHubUploader.redact(sb.toString());
    }

    private static int rank(String title) { return "Энергия".equals(title) ? 0 : "Батарея".equals(title) ? 1 : 2; }

    /** Короткая сводка суточного отчёта: расход, сон, экран, кто будил, оглавление. */
    static String dailySummary(Context app, List<Page> pages) {
        StringBuilder b = new StringBuilder();
        try {
            long wall = System.currentTimeMillis(), el = SystemClock.elapsedRealtime(), upt = SystemClock.uptimeMillis();
            double[] r = BatteryMeter.read(app);
            double lvl = r == null ? Double.NaN : r[0];
            EnergyStats s = EnergyService.stats;
            if (!Double.isNaN(lvl)) b.append(Util.f("Заряд сейчас: %.0f %%\n", lvl));
            if (s != null) {
                EnergyStats.Totals off = s.withOpen(false, el, upt, lvl), on = s.withOpen(true, el, upt, lvl);
                double offR = EnergyStats.offRate(off), onR = EnergyStats.onRate(on), sl = s.longSleepShare();
                b.append("Простой: ").append(Double.isNaN(offR) ? "сбор данных" : Util.f("%.2f %%/ч · %s", offR, EnergyPage.GRADE[EnergyStats.offGrade(offR)])).append('\n');
                b.append("Экран включён: ").append(Double.isNaN(onR) ? "сбор данных" : Util.f("%.1f %%/ч", onR)).append('\n');
                b.append("Глубокий сон: ").append(Double.isNaN(sl) ? "сбор данных" : Util.f("%.0f %% · %s", sl * 100, EnergyPage.SLEEP[EnergyStats.sleepGrade(sl)])).append('\n');
                if (s.offAudio.ms > 0) b.append("Звук при выкл. экране: ").append(Util.duration(s.offAudio.ms / 1000.0)).append(Util.f(" · ушло %.0f %%\n", s.offAudio.pct));
                b.append(vpnCompare(el, upt, lvl));
                if (s.since > 0) b.append("Слежение с ").append(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(s.since))).append('\n');
            }
            try {
                List<WakeCauses.App> apps = WakeCauses.query(app, wall - DAY_MS, wall);
                b.append("Кто будил за 24 ч: ").append(apps == null ? "нет доступа к истории использования" : WakeCauses.chart(apps, 5).line()).append('\n');
            } catch (Throwable ignored) { }
            try { String st = ScreenTime.summary(app, el, wall); if (st != null) b.append("Экран за день:\n").append(st).append('\n'); } catch (Throwable ignored) { }
        } catch (Throwable ignored) { }
        b.append("Дальше: Энергия, Батарея, затем остальные вкладки (");
        boolean first = true;
        for (Page p : pages) { String t = p.title(); if (rank(t) == 2) { b.append(first ? "" : ", ").append(t); first = false; } }
        b.append(")\n");
        return b.toString();
    }

    static byte[] gzip(String s) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bo)) { gz.write(s.getBytes(StandardCharsets.UTF_8)); }
            return bo.toByteArray();
        } catch (Exception e) { return s.getBytes(StandardCharsets.UTF_8); }
    }

    /** Какие файлы удалить, чтобы осталось keep самых новых (имена начинаются с даты — сортируются по времени). */
    static List<String> toDelete(List<String> names, int keep) {
        List<String> l = new ArrayList<>();
        for (String s : names) if (s.endsWith(".txt.gz")) l.add(s);
        Collections.sort(l);
        return l.size() <= keep ? new ArrayList<>() : new ArrayList<>(l.subList(0, l.size() - keep));
    }

    // ---------- отправка ----------
    static String dir(String kind) {
        return "device-reports/" + Build.MODEL.replaceAll("[^A-Za-z0-9._-]", "_") + "/" + kind;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** Загрузить файл и убрать лишние старые. Возвращает null или текст ошибки. */
    static String push(String token, String repo, String branch, String kind, String name, byte[] data, String msg) {
        String d = dir(kind);
        GitHubUploader.Result r = GitHubUploader.upload(token, repo, branch, d + "/" + name, data, msg);
        if (!r.ok) return r.message;
        List<GitHubUploader.Entry> list = GitHubUploader.list(token, repo, branch, d);
        if (list != null) {
            List<String> names = new ArrayList<>();
            for (GitHubUploader.Entry e : list) names.add(e.name);
            List<String> del = toDelete(names, KEEP);
            int k = 0;
            for (String nm : del) {
                if (k++ >= 5) break;
                for (GitHubUploader.Entry e : list) if (e.name.equals(nm)) {
                    GitHubUploader.delete(token, repo, branch, e.path, e.sha, "Удалён старый автоотчёт " + nm);
                    break;
                }
            }
        }
        return null;
    }

    /** Часовой запуск (в фоне, из службы). */
    static void run(Context ctx, EnergyStats s, String version) {
        SharedPreferences gh = ctx.getSharedPreferences(MainActivity.GH, Context.MODE_PRIVATE);
        String token = gh.getString("token", "");
        if (token.isEmpty() || !enabled(ctx)) return;
        String repo = gh.getString("repo", MainActivity.DEFAULT_REPO), branch = gh.getString("branch", MainActivity.DEFAULT_BRANCH);
        PowerManager.WakeLock wl = null;
        try {
            wl = ((PowerManager) ctx.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "deviceinfo:hourly");
            wl.acquire(120_000);
        } catch (Throwable ignored) { }
        try {
            long wall = System.currentTimeMillis(), el = SystemClock.elapsedRealtime(), upt = SystemClock.uptimeMillis();
            double[] r = BatteryMeter.read(ctx);
            double lvl = r == null ? Double.NaN : r[0];
            String ts = new SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(new Date(wall));
            lastTry = wall;
            prefs(ctx).edit().putLong("last_try", wall).apply();
            long from;
            synchronized (HourlyReport.class) { from = startWall > 0 ? startWall : wall - 3600_000L; }
            try { // температура в момент отчёта: на 100 % событий батареи может не быть весь час
                Intent bi = ctx.registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (bi != null) synchronized (HourlyReport.class) { temp(bi.getIntExtra("temperature", Integer.MIN_VALUE) / 10.0); }
            } catch (Throwable ignored) { }
            String extra = null;
            try { extra = extras(ctx, from, wall, el, true); } catch (Throwable ignored) { }
            String text = text(s, version, wall, el, upt, lvl, extra);
            String err = push(token, repo, branch, "hourly", ts + "_v" + version + ".txt.gz", gzip(text),
                    "Часовой отчёт Device Info " + version + ": " + Build.MODEL);
            SharedPreferences.Editor ed = prefs(ctx).edit();
            if (err == null) {
                begin(s, wall, el, upt, lvl);
                synchronized (HourlyReport.class) { failSince = 0; failErr = null; }
                prefs(ctx).edit().putLong("last_ok", wall).remove("last_err").commit(); // до суточного — он это показывает
            } else {
                synchronized (HourlyReport.class) { if (failSince == 0) failSince = wall; failErr = err.length() > 80 ? err.substring(0, 80) + "…" : err; }
                ed.putString("last_err", hm(wall) + " " + err);
            }
            long lastDaily = prefs(ctx).getLong("last_daily", 0);
            if (err == null && (wall - lastDaily >= DAY_MS - 30 * 60_000L || wall < lastDaily)) {
                String e2 = push(token, repo, branch, "daily", ts + "_v" + version + ".txt.gz", gzip(fullText(ctx, version)),
                        "Суточный отчёт Device Info " + version + ": " + Build.MODEL);
                if (e2 == null) ed.putLong("last_daily", wall);
                else ed.putString("last_err", hm(wall) + " полный: " + e2);
            }
            ed.apply();
            save(ctx);
        } catch (Throwable ignored) {
        } finally {
            try { if (wl != null && wl.isHeld()) wl.release(); } catch (Throwable ignored) { }
        }
    }

    /** Следующий запуск — в начале следующего часа по часам телефона. */
    static void schedule(Context ctx) {
        try {
            long now = System.currentTimeMillis();
            long next = (now / 3600_000L + 1) * 3600_000L + 30_000; // :00:30
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + (next - now), alarmIntent(ctx));
        } catch (Throwable ignored) { }
    }

    static void cancel(Context ctx) {
        try { ((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE)).cancel(alarmIntent(ctx)); } catch (Throwable ignored) { }
    }

    private static PendingIntent alarmIntent(Context ctx) {
        Intent i = new Intent(ctx, Alarm.class);
        return PendingIntent.getBroadcast(ctx, REQ_ALARM, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Будильник раз в час. Службу слежения отсюда не запускаем (из фона Android этого не даёт),
     * а передаём работу уже идущей службе. Wake lock берётся сразу, чтобы телефон не уснул
     * до начала отправки.
     */
    public static class Alarm extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            PowerManager.WakeLock wl = null;
            try {
                wl = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "deviceinfo:hourly-alarm");
                wl.acquire(150_000);
            } catch (Throwable ignored) { }
            EnergyService.hourly(c.getApplicationContext(), wl);
        }
    }

    /** Строка состояния для вкладки «Энергия». */
    static String status(Context ctx) {
        SharedPreferences p = prefs(ctx);
        long ok = p.getLong("last_ok", 0);
        String err = p.getString("last_err", null);
        String s = ok > 0 ? "последний " + new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(ok)) : "ещё не было";
        return err != null ? s + " · ошибка " + err : s;
    }

    // ---------- хранение (переживает перезапуск службы) ----------
    static synchronized void save(Context ctx) {
        try {
            JSONArray ev = new JSONArray();
            for (String e : events) ev.put(e);
            JSONArray b = new JSONArray();
            if (base != null) for (double d : base) b.put(d);
            prefs(ctx).edit().putLong("start", startWall).putFloat("start_lvl", (float) startLevel)
                    .putString("events", ev.toString()).putString("base", b.toString())
                    .putInt("n", n).putFloat("sum_ma", (float) sumMa).putFloat("min_ma", (float) minMa).putFloat("max_ma", (float) maxMa)
                    .putInt("n_load", nLoad).putFloat("sum_load", (float) sumLoad).putFloat("max_load", (float) maxLoad)
                    .putFloat("min_t", (float) minT).putFloat("max_t", (float) maxT)
                    .putLong("last_ev", lastEvWall).putLong("scr_ms", screenMs).putLong("chg_ms", chargeMs).putLong("chg_on_ms", chargeOnMs)
                    .putInt("ticks", ticks).putString("mins", minsJson()).putLong("fail_since", failSince).putString("fail_err", failErr)
                    .putInt("ls", tri(lastScreen)).putInt("lp", tri(lastPlugged)).putInt("la", tri(lastAudio))
                    .putString("vpn_load", vpnLoad.ser()).putInt("lv", tri(lastVpn)).putInt("lh", tri(lastHot))
                    .putLong("hot_wall", hotWall).putLong("hot_on", hotOnMs).putLong("hot_off", hotOffMs).putLong("vpn_wall", vpnWall).putLong("vpn_on", vpnOnMs).putLong("vpn_off", vpnOffMs).apply();
        } catch (Throwable ignored) { }
    }

    private static String minsJson() {
        JSONArray a = new JSONArray();
        for (double[] m : mins) {
            JSONArray r = new JSONArray();
            for (double d : m) { try { r.put(Double.isNaN(d) ? -1 : d); } catch (Throwable ignored) { } }
            a.put(r);
        }
        return a.toString();
    }

    private static int tri(Boolean b) { return b == null ? -1 : (b ? 1 : 0); }

    private static Boolean untri(int v) { return v < 0 ? null : v == 1; }

    static synchronized void load(Context ctx, EnergyStats s) {
        if (loaded) return;
        loaded = true;
        try {
            SharedPreferences p = prefs(ctx);
            // последнее известное состояние — чтобы после перезапуска службы (обновление приложения)
            // не записывать заново «экран вкл / зарядка / звук»
            lastScreen = untri(p.getInt("ls", -1)); lastPlugged = untri(p.getInt("lp", -1)); lastAudio = untri(p.getInt("la", -1));
            lastVpn = untri(p.getInt("lv", -1)); lastHot = untri(p.getInt("lh", -1));
            failSince = p.getLong("fail_since", 0); failErr = p.getString("fail_err", null);
            if (!p.contains("start") || System.currentTimeMillis() - p.getLong("start", 0) > 3 * 3600_000L) {
                long el = SystemClock.elapsedRealtime();
                double[] r = BatteryMeter.read(ctx);
                begin(s, System.currentTimeMillis(), el, SystemClock.uptimeMillis(), r == null ? Double.NaN : r[0]);
                return;
            }
            startWall = p.getLong("start", 0); startLevel = p.getFloat("start_lvl", Float.NaN);
            events.clear();
            JSONArray ev = new JSONArray(p.getString("events", "[]"));
            for (int i = 0; i < ev.length(); i++) events.add(ev.getString(i));
            JSONArray b = new JSONArray(p.getString("base", "[]"));
            base = b.length() == 0 ? null : new double[b.length()];
            for (int i = 0; i < b.length(); i++) base[i] = b.getDouble(i);
            n = p.getInt("n", 0); sumMa = p.getFloat("sum_ma", 0); minMa = p.getFloat("min_ma", Float.NaN); maxMa = p.getFloat("max_ma", Float.NaN);
            nLoad = p.getInt("n_load", 0); sumLoad = p.getFloat("sum_load", 0); maxLoad = p.getFloat("max_load", Float.NaN);
            minT = p.getFloat("min_t", Float.NaN); maxT = p.getFloat("max_t", Float.NaN);
            lastEvWall = p.getLong("last_ev", startWall); screenMs = p.getLong("scr_ms", 0);
            chargeMs = p.getLong("chg_ms", 0); chargeOnMs = p.getLong("chg_on_ms", 0); ticks = p.getInt("ticks", 0);
            vpnLoad = VpnSplit.Load.parse(p.getString("vpn_load", ""));
            hotWall = p.getLong("hot_wall", startWall); hotOnMs = p.getLong("hot_on", 0); hotOffMs = p.getLong("hot_off", 0);
            vpnWall = p.getLong("vpn_wall", startWall); vpnOnMs = p.getLong("vpn_on", 0); vpnOffMs = p.getLong("vpn_off", 0);
            mins.clear();
            try {
                JSONArray ma = new JSONArray(p.getString("mins", "[]"));
                for (int i = 0; i < ma.length(); i++) {
                    JSONArray r = ma.getJSONArray(i);
                    if (r.length() != 8) continue;
                    double[] m = new double[8];
                    for (int k = 0; k < 8; k++) { m[k] = r.getDouble(k); if (m[k] == -1 && (k == 3 || k >= 6)) m[k] = Double.NaN; }
                    mins.add(m);
                }
            } catch (Throwable ignored) { }
            if (lastScreen != null) ev(System.currentTimeMillis(), "служба слежения перезапущена", Double.NaN);
        } catch (Throwable ignored) { }
    }

    /** Тесты. */
    static synchronized void reset() {
        begin(null, 0, 0, 0, Double.NaN);
        startWall = 0; lastScreen = null; lastPlugged = null; lastAudio = null; lastVpn = null; lastHot = null; loaded = true;
        lastEvWall = 0; failSince = 0; failErr = null;
    }
}
