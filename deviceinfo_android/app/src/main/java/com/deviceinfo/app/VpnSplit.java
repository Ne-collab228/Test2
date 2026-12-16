package com.deviceinfo.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * VPN и расход энергии: когда VPN был включён и выключен, и сравнение расхода «с VPN» и «без VPN».
 *
 * Для сравнения ведутся две отдельные статистики {@link EnergyStats} (с теми же правилами: отрезки без
 * зарядки, порог 2 ч / 2 % для простоя, сон по отрезкам от 10 мин): каждое событие службы слежения
 * попадает в ту, что соответствует текущему состоянию VPN, а при его смене отрезок закрывается — поэтому
 * время с VPN и без него не смешивается. Основная статистика не меняется.
 *
 * Кроме того, ведётся журнал переключений (когда включили/выключили и какой был заряд) — по нему строятся
 * таблица последних переключений и время с VPN по дням.
 *
 * Состояние VPN приходит от системы (обратный вызов сети с транспортом VPN), опрос не нужен.
 */
final class VpnSplit {
    private VpnSplit() {}

    static final String PREFS = "vpn_split";
    static final String PREFS_ON = "energy_vpn_on", PREFS_OFF = "energy_vpn_off";
    /** Сколько записей журнала хранить. */
    static final int KEEP = 400;
    /** Индексы записи журнала: начало (wall), VPN (1 — включён), заряд в начале, конец (wall; 0 — идёт), заряд в конце. */
    static final int START = 0, ON = 1, LVL0 = 2, END = 3, LVL1 = 4;

    static EnergyStats withVpn = fresh(PREFS_ON), noVpn = fresh(PREFS_OFF);
    /** Журнал, от старых к новым. */
    static final List<double[]> log = new ArrayList<>();
    /** Текущее состояние (null — ещё не известно). */
    static Boolean vpn;
    /** Когда и с каким зарядом служба видела состояние в последний раз (для закрытия записи после остановки службы). */
    static long seenWall;
    static double seenLevel = Double.NaN;
    /** Сети с транспортом VPN, которые сейчас есть. */
    private static final Set<Long> nets = new HashSet<>();

    private static EnergyStats fresh(String prefs) {
        EnergyStats e = new EnergyStats();
        e.prefs = prefs;
        return e;
    }

    // ---------- состояние VPN ----------

    /** Сеть с VPN появилась (up) или пропала. true — состояние «есть VPN» изменилось. */
    static synchronized boolean net(long handle, boolean up) {
        boolean before = !nets.isEmpty();
        if (up) nets.add(handle); else nets.remove(handle);
        return before != !nets.isEmpty();
    }

    static synchronized boolean isOn() { return !nets.isEmpty(); }

    static synchronized void clearNets() { nets.clear(); }

    /** VPN у сети с такими свойствами: есть транспорт VPN и нет признака «не VPN». */
    static boolean isVpn(NetworkCapabilities c) {
        return c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                && !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
    }

    /** Узнать у системы, есть ли сейчас VPN (при старте службы, до первых обратных вызовов). */
    @SuppressWarnings("deprecation")
    static void poll(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network[] all = cm.getAllNetworks();
            if (all == null) return;
            for (Network n : all) {
                if (isVpn(cm.getNetworkCapabilities(n))) net(n.getNetworkHandle(), true);
            }
        } catch (Throwable ignored) { }
    }

    // ---------- события ----------

    /** Событие службы (то же, что получает EnergyStats): vpnNow — есть ли сейчас VPN. */
    static synchronized void event(long elapsed, long uptime, long wall, double level, boolean screenOn, boolean plugged,
                                   boolean busy, boolean audio, boolean vpnNow) {
        EnergyStats act = vpnNow ? withVpn : noVpn, other = vpnNow ? noVpn : withVpn;
        other.close(elapsed, uptime, level);
        act.event(elapsed, uptime, wall, level, screenOn, plugged, busy, audio);
        if (vpn == null || vpn != vpnNow) {
            if (!log.isEmpty()) {
                double[] last = log.get(log.size() - 1);
                if (last[END] == 0) { last[END] = Math.max(wall, last[START]); last[LVL1] = level; }
            }
            log.add(new double[]{wall, vpnNow ? 1 : 0, level, 0, Double.NaN});
            while (log.size() > KEEP) log.remove(0);
            vpn = vpnNow;
        }
        seenWall = wall;
        if (!Double.isNaN(level)) seenLevel = level;
    }

    /** Остановка слежения: закрыть открытые отрезки. */
    static synchronized void close(long elapsed, long uptime, double level) {
        withVpn.close(elapsed, uptime, level);
        noVpn.close(elapsed, uptime, level);
    }

    // ---------- сравнение ----------

    /** Итоги одной стороны сравнения (с VPN или без него) на момент el. */
    static final class Side {
        EnergyStats.Totals off, on;
        double offRate = Double.NaN, onRate = Double.NaN, sleep = Double.NaN;
        long longMs;
    }

    static Side side(EnergyStats s, long el, long upt, double lvl) {
        Side x = new Side();
        x.off = s.withOpen(false, el, upt, lvl);
        x.on = s.withOpen(true, el, upt, lvl);
        x.offRate = EnergyStats.offRate(x.off);
        x.onRate = EnergyStats.onRate(x.on);
        long longMs = s.longOffMs, longAwake = s.longOffAwakeMs;
        long open = s.openMs(false, el);
        if (open >= EnergyStats.LONG_MS) { longMs += open; longAwake += Math.max(0, x.off.awakeMs - s.off.awakeMs); }
        x.longMs = longMs;
        if (longMs >= EnergyStats.MIN_LONG_MS) x.sleep = Math.min(1, Math.max(0, 1 - longAwake / (double) longMs));
        return x;
    }

    static synchronized Side withVpn(long el, long upt, double lvl) { return side(withVpn, el, upt, lvl); }

    static synchronized Side noVpn(long el, long upt, double lvl) { return side(noVpn, el, upt, lvl); }

    /** Есть ли вообще данные для показа. */
    static synchronized boolean hasData() {
        return withVpn.off.ms > 0 || withVpn.on.ms > 0 || noVpn.off.ms > 0 || noVpn.on.ms > 0
                || withVpn.open != null || noVpn.open != null || !log.isEmpty();
    }

    /** «простой 1.6 %/ч (9 ч 10 мин) · сон 74 % · экран 11 %/ч (3 ч 5 мин)» — одна сторона сравнения. */
    static String line(Side x) {
        StringBuilder b = new StringBuilder("простой ");
        if (Double.isNaN(x.offRate)) b.append(x.off.ms <= 0 ? "нет данных" : Util.f("сбор данных (%.1f из 2 ч)", x.off.ms / 3600_000.0));
        else b.append(Util.f("%.2f %%/ч (%s)", x.offRate, ScreenTime.hm(x.off.ms)));
        b.append(" · сон ");
        if (Double.isNaN(x.sleep)) b.append("сбор данных");
        else b.append(Util.f("%.0f %%", x.sleep * 100));
        b.append(" · экран ");
        if (Double.isNaN(x.onRate)) b.append(x.on.ms <= 0 ? "нет данных" : Util.f("сбор данных (%.0f из 30 мин)", x.on.ms / 60_000.0));
        else b.append(Util.f("%.1f %%/ч (%s)", x.onRate, ScreenTime.hm(x.on.ms)));
        return b.toString();
    }

    /**
     * Разница «с VPN» минус «без VPN» словами; null — для вывода мало данных в одной из сторон.
     * capMah > 0 — добавить миллиамперы.
     */
    static String diff(Side a, Side b, double capMah) {
        StringBuilder s = new StringBuilder();
        if (!Double.isNaN(a.offRate) && !Double.isNaN(b.offRate)) {
            double d = a.offRate - b.offRate;
            s.append(Util.f("простой %+.2f %%/ч", d));
            double ma = capMah > 0 ? d * capMah / 100.0 : Double.NaN;
            if (!Double.isNaN(ma)) s.append(Util.f(" (≈ %+.0f мА)", ma));
        }
        if (!Double.isNaN(a.sleep) && !Double.isNaN(b.sleep)) {
            if (s.length() > 0) s.append(" · ");
            s.append(Util.f("сон %+.0f п.п.", (a.sleep - b.sleep) * 100));
        }
        if (!Double.isNaN(a.onRate) && !Double.isNaN(b.onRate)) {
            if (s.length() > 0) s.append(" · ");
            s.append(Util.f("экран %+.1f %%/ч", a.onRate - b.onRate));
        }
        return s.length() == 0 ? null : s.toString();
    }

    // ---------- журнал ----------

    /** Длительность записи журнала до момента wall, мс (идущая запись — до wall). */
    static long length(double[] e, long wall) {
        long end = e[END] > 0 ? (long) e[END] : wall;
        return Math.max(0, end - (long) e[START]);
    }

    /** Сколько мс из записей журнала приходится на [from, to) при состоянии on. */
    static synchronized long msBetween(long from, long to, boolean on, long wall) {
        long sum = 0;
        for (double[] e : log) {
            if ((e[ON] == 1) != on) continue;
            long a = Math.max(from, (long) e[START]), b = Math.min(to, e[END] > 0 ? (long) e[END] : wall);
            if (b > a) sum += b - a;
        }
        return sum;
    }

    /** Время с VPN и без него по всему журналу: {с VPN, без VPN}, мс. */
    static synchronized long[] totals(long wall) {
        long a = 0, b = 0;
        for (double[] e : log) { if (e[ON] == 1) a += length(e, wall); else b += length(e, wall); }
        return new long[]{a, b};
    }

    /** Таблица последних переключений: {начало, состояние, длительность, заряд}, новые сверху. */
    static synchronized List<String[]> switches(int max, long wall, double levelNow) {
        List<String[]> rows = new ArrayList<>();
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.US);
        for (int i = log.size() - 1; i >= 0 && rows.size() < max; i--) {
            double[] e = log.get(i);
            boolean open = e[END] == 0;
            double end = open ? levelNow : e[LVL1];
            String lv = Double.isNaN(e[LVL0]) ? "—" : Util.f("%.0f", e[LVL0]);
            if (!Double.isNaN(end) && !Double.isNaN(e[LVL0])) lv += Util.f(" » %.0f %%", end);
            else lv += " %";
            rows.add(new String[]{f.format(new java.util.Date((long) e[START])),
                    (e[ON] == 1 ? "VPN вкл" : "VPN выкл") + (open ? " (сейчас)" : ""),
                    ScreenTime.hm(length(e, wall)), lv});
        }
        return rows;
    }

    /** Время с VPN по дням: {день, «VPN 14 ч 20 мин · без VPN 9 ч»}, сегодня сверху; не больше days дней. */
    static synchronized List<String[]> days(int days, long wall) {
        List<String[]> rows = new ArrayList<>();
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(wall);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0);
        for (int d = 0; d < days; d++) {
            long from = c.getTimeInMillis();
            c.add(java.util.Calendar.DAY_OF_MONTH, 1);
            long to = c.getTimeInMillis();
            c.add(java.util.Calendar.DAY_OF_MONTH, -2); // к началу предыдущего дня
            long on = msBetween(from, to, true, wall), off = msBetween(from, to, false, wall);
            if (on + off < 60_000) continue;
            rows.add(new String[]{ScreenTime.dayName(ScreenTime.dayKey(from), wall),
                    "VPN " + ScreenTime.hm(on) + " · без VPN " + ScreenTime.hm(off)});
        }
        return rows;
    }

    // ---------- вкладка «Энергия» ----------

    /** Раздел «VPN и расход» вкладки «Энергия». */
    static void page(Section out, boolean running, long el, long upt, double lvl, double capMah) {
        long wall = System.currentTimeMillis();
        boolean now = running && isOn();
        out.header("VPN и расход", running ? (now ? "VPN включён" : "VPN выключен") : null, now ? Section.WARN : Section.NORMAL);
        if (!running && !hasData()) {
            out.row("Слежение", "выключено — включите слежение, чтобы сравнить расход с VPN и без", Section.MUTED);
            return;
        }
        synchronized (VpnSplit.class) {
            if (running && !log.isEmpty()) {
                double[] last = log.get(log.size() - 1);
                out.row("Сейчас", (last[ON] == 1 ? "VPN включён" : "VPN выключен") + " с "
                        + new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.US).format(new java.util.Date((long) last[START]))
                        + " (" + ScreenTime.hm(length(last, wall)) + ")", now ? Section.WARN : Section.INFO);
            }
        }
        long[] t = totals(wall);
        if (t[0] + t[1] >= 60_000)
            out.row("Время с VPN", Util.f("%.0f %%", 100.0 * t[0] / (t[0] + t[1])) + " · VPN " + ScreenTime.hm(t[0])
                    + " · без VPN " + ScreenTime.hm(t[1]));
        Side a = withVpn(el, upt, lvl), b = noVpn(el, upt, lvl);
        out.row("С VPN", line(a), Section.NORMAL);
        out.row("Без VPN", line(b), Section.NORMAL);
        String d = diff(a, b, capMah);
        out.row("Разница (с VPN − без)", d != null ? d : "пока мало данных: нужно ≥ 2 ч простоя и ≥ 30 мин экрана в каждом режиме",
                d != null ? Section.INFO : Section.MUTED);
        out.note("Сравнение честное только по накопленному: время с VPN и без него считается отдельно, зарядка не входит. "
                + "На результат влияют и другие причины — сеть (мобильная тратит больше Wi-Fi), музыка, кто будил телефон, — "
                + "поэтому по одной-двум ночам выводов лучше не делать. Положительная разница простоя и отрицательная разница сна — "
                + "признак того, что с VPN телефон спит хуже.");
        List<String[]> days = days(7, wall);
        if (!days.isEmpty()) {
            out.header("VPN по дням");
            out.table(new String[]{"День", "Время"}, days, new float[]{0.3f, 0.7f});
        }
        List<String[]> sw = switches(12, wall, lvl);
        if (!sw.isEmpty()) {
            out.header("Когда VPN включали и выключали");
            out.table(new String[]{"Начало", "Состояние", "Длительность", "Заряд"}, sw, new float[]{0.27f, 0.27f, 0.23f, 0.23f});
        }
    }

    // ---------- хранение ----------

    static synchronized void save(Context ctx) {
        try {
            withVpn.save(ctx); noVpn.save(ctx);
            StringBuilder b = new StringBuilder();
            for (double[] e : log)
                b.append((long) e[START]).append(',').append((int) e[ON]).append(',').append(e[LVL0]).append(',')
                        .append((long) e[END]).append(',').append(e[LVL1]).append(';');
            SharedPreferences.Editor ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
            ed.putString("log", b.toString()).putLong("seen", seenWall).putFloat("seen_lvl", (float) seenLevel);
            ed.apply();
        } catch (Throwable ignored) { }
    }

    /** Загрузить сохранённое. Что было, пока служба не работала, неизвестно: открытые отрезки не продолжаются. */
    static synchronized void load(Context ctx) {
        try {
            withVpn = EnergyStats.load(ctx, PREFS_ON); noVpn = EnergyStats.load(ctx, PREFS_OFF);
            withVpn.open = null; noVpn.open = null;
            SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            seenWall = p.getLong("seen", 0); seenLevel = p.getFloat("seen_lvl", Float.NaN);
            log.clear();
            for (String rec : p.getString("log", "").split(";")) {
                String[] f = rec.split(",");
                if (f.length != 5) continue;
                try {
                    log.add(new double[]{Long.parseLong(f[0]), Integer.parseInt(f[1]), Double.parseDouble(f[2]),
                            Long.parseLong(f[3]), Double.parseDouble(f[4])});
                } catch (NumberFormatException ignored) { }
            }
            // запись, которая была открыта при остановке, заканчивается там, где служба видела её в последний раз
            if (!log.isEmpty()) {
                double[] last = log.get(log.size() - 1);
                if (last[END] == 0) {
                    last[END] = Math.max(seenWall, last[START] + 1);
                    last[LVL1] = seenLevel;
                }
            }
        } catch (Throwable ignored) { }
        vpn = null;
    }

    /** Сброс сравнения «с VPN / без VPN» (журнал переключений остаётся). */
    static synchronized void resetStats(Context ctx) {
        withVpn = fresh(PREFS_ON); noVpn = fresh(PREFS_OFF);
        if (ctx != null) { EnergyStats.reset(ctx, PREFS_ON); EnergyStats.reset(ctx, PREFS_OFF); }
    }

    /** Полный сброс (тесты). */
    static synchronized void reset(Context ctx) {
        resetStats(ctx);
        log.clear(); vpn = null; seenWall = 0; seenLevel = Double.NaN; nets.clear();
        if (ctx != null) ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }
}
