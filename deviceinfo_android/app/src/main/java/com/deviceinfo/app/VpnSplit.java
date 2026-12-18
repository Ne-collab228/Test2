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
 * VPN, раздача интернета и расход энергии: когда они были включены и выключены, и сравнение расхода
 * в трёх режимах.
 *
 * Режимы (каждый момент — ровно один): «раздача» (включена раздача интернета — она сильно держит телефон
 * бодрым, поэтому её время не смешивается с остальными), «с VPN» (раздачи нет, VPN включён) и
 * «без VPN» (ни раздачи, ни VPN — обычный режим). Для каждого ведётся отдельная статистика
 * {@link EnergyStats} (те же правила: отрезки без зарядки, порог 2 ч / 2 % для простоя, сон по отрезкам
 * от 10 мин): событие службы попадает в статистику текущего режима, а при смене режима отрезок
 * закрывается — время разных режимов не смешивается. Основная статистика не меняется.
 *
 * Кроме того, ведутся журналы переключений VPN и раздачи (когда включили/выключили и какой был заряд) —
 * по ним строятся таблицы последних переключений и время по дням. В журнале VPN время считается
 * независимо от раздачи (VPN — факт сам по себе).
 *
 * Состояние VPN приходит от системы (обратный вызов сети с транспортом VPN), раздача — см. {@link Hotspot}.
 */
final class VpnSplit {
    private VpnSplit() {}

    static final String PREFS = "vpn_split";
    static final String PREFS_ON = "energy_vpn_on", PREFS_OFF = "energy_vpn_off", PREFS_HOT = "energy_hotspot";
    /** Версия формата сохранённого: до 2 в «с VPN» / «без VPN» попадало и время с раздачей интернета. */
    static final int FORMAT = 2;
    /** Сколько записей журнала хранить. */
    static final int KEEP = 400;
    /** Индексы записи журнала: начало (wall), включено (1), заряд в начале, конец (wall; 0 — идёт), заряд в конце. */
    static final int START = 0, ON = 1, LVL0 = 2, END = 3, LVL1 = 4;
    /** Режимы: 0 — без VPN и раздачи, 1 — с VPN, 2 — с раздачей. */
    static final int PLAIN = 0, VPN = 1, HOT = 2;

    static EnergyStats withVpn = fresh(PREFS_ON), noVpn = fresh(PREFS_OFF), hot = fresh(PREFS_HOT);
    /** Журнал VPN и журнал раздачи. */
    static final Journal vpnJ = new Journal(), hotJ = new Journal();
    /** Журнал VPN, от старых к новым (тот же список, что в vpnJ). */
    static final List<double[]> log = vpnJ.list;
    /** Когда и с каким зарядом служба видела состояние в последний раз (для закрытия записей после остановки службы). */
    static long seenWall;
    static double seenLevel = Double.NaN;
    /** Сети с транспортом VPN, которые сейчас есть. */
    private static final Set<Long> nets = new HashSet<>();

    private static EnergyStats fresh(String prefs) {
        EnergyStats e = new EnergyStats();
        e.prefs = prefs;
        return e;
    }

    // ---------- журнал переключений ----------

    /** Журнал переключений одного признака (VPN или раздача интернета). */
    static final class Journal {
        final List<double[]> list = new ArrayList<>();
        /** Текущее состояние (null — ещё не известно). */
        Boolean state;

        /** Записать состояние на момент wall; запись добавляется только при смене. */
        synchronized void record(long wall, boolean on, double level) {
            if (state != null && state == on) return;
            if (!list.isEmpty()) {
                double[] last = list.get(list.size() - 1);
                if (last[END] == 0) { last[END] = Math.max(wall, last[START]); last[LVL1] = level; }
            }
            list.add(new double[]{wall, on ? 1 : 0, level, 0, Double.NaN});
            while (list.size() > KEEP) list.remove(0);
            state = on;
        }

        /** Сколько мс из записей приходится на [from, to) при состоянии on. */
        synchronized long msBetween(long from, long to, boolean on, long wall) {
            long sum = 0;
            for (double[] e : list) {
                if ((e[ON] == 1) != on) continue;
                long a = Math.max(from, (long) e[START]), b = Math.min(to, e[END] > 0 ? (long) e[END] : wall);
                if (b > a) sum += b - a;
            }
            return sum;
        }

        /** Время {включено, выключено} по всему журналу, мс. */
        synchronized long[] totals(long wall) {
            long a = 0, b = 0;
            for (double[] e : list) { if (e[ON] == 1) a += length(e, wall); else b += length(e, wall); }
            return new long[]{a, b};
        }

        /** Таблица последних переключений: {начало, состояние, длительность, заряд}, новые сверху. */
        synchronized List<String[]> switches(int max, long wall, double levelNow, String onText, String offText) {
            List<String[]> rows = new ArrayList<>();
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.US);
            for (int i = list.size() - 1; i >= 0 && rows.size() < max; i--) {
                double[] e = list.get(i);
                boolean open = e[END] == 0;
                double end = open ? levelNow : e[LVL1];
                String lv = Double.isNaN(e[LVL0]) ? "—" : Util.f("%.0f", e[LVL0]);
                if (!Double.isNaN(end) && !Double.isNaN(e[LVL0])) lv += Util.f(" » %.0f %%", end);
                else lv += " %";
                rows.add(new String[]{f.format(new java.util.Date((long) e[START])),
                        (e[ON] == 1 ? onText : offText) + (open ? " (сейчас)" : ""),
                        ScreenTime.hm(length(e, wall)), lv});
            }
            return rows;
        }

        /** Время по дням: {день, «<on> 14 ч · <off> 9 ч»}, сегодня сверху; не больше days дней. */
        synchronized List<String[]> days(int days, long wall, String onText, String offText) {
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
                        onText + " " + ScreenTime.hm(on) + " · " + offText + " " + ScreenTime.hm(off)});
            }
            return rows;
        }

        synchronized String ser() {
            StringBuilder b = new StringBuilder();
            for (double[] e : list)
                b.append((long) e[START]).append(',').append((int) e[ON]).append(',').append(e[LVL0]).append(',')
                        .append((long) e[END]).append(',').append(e[LVL1]).append(';');
            return b.toString();
        }

        /** Загрузить сохранённое; открытая запись заканчивается там, где служба видела её в последний раз. */
        synchronized void parse(String s, long seenWall, double seenLevel) {
            list.clear();
            state = null;
            for (String rec : (s == null ? "" : s).split(";")) {
                String[] f = rec.split(",");
                if (f.length != 5) continue;
                try {
                    list.add(new double[]{Long.parseLong(f[0]), Integer.parseInt(f[1]), Double.parseDouble(f[2]),
                            Long.parseLong(f[3]), Double.parseDouble(f[4])});
                } catch (NumberFormatException ignored) { }
            }
            if (!list.isEmpty()) {
                double[] last = list.get(list.size() - 1);
                if (last[END] == 0) {
                    last[END] = Math.max(seenWall, last[START] + 1);
                    last[LVL1] = seenLevel;
                }
            }
        }
    }

    /** Длительность записи журнала до момента wall, мс (идущая запись — до wall). */
    static long length(double[] e, long wall) {
        long end = e[END] > 0 ? (long) e[END] : wall;
        return Math.max(0, end - (long) e[START]);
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

    /** Текущий режим: раздача, VPN или обычный. */
    static int mode() { return Hotspot.on ? HOT : isOn() ? VPN : PLAIN; }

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

    /** Событие службы без раздачи интернета (как раньше). */
    static void event(long elapsed, long uptime, long wall, double level, boolean screenOn, boolean plugged,
                      boolean busy, boolean audio, boolean vpnNow) {
        event(elapsed, uptime, wall, level, screenOn, plugged, busy, audio, vpnNow, false);
    }

    /** Событие службы (то же, что получает EnergyStats): есть ли сейчас VPN и включена ли раздача интернета. */
    static synchronized void event(long elapsed, long uptime, long wall, double level, boolean screenOn, boolean plugged,
                                   boolean busy, boolean audio, boolean vpnNow, boolean hotNow) {
        int m = hotNow ? HOT : vpnNow ? VPN : PLAIN;
        EnergyStats[] all = {noVpn, withVpn, hot};
        for (int i = 0; i < 3; i++) if (i != m) all[i].close(elapsed, uptime, level);
        all[m].event(elapsed, uptime, wall, level, screenOn, plugged, busy, audio);
        vpnJ.record(wall, vpnNow, level);
        hotJ.record(wall, hotNow, level);
        seenWall = wall;
        if (!Double.isNaN(level)) seenLevel = level;
    }

    /** Остановка слежения: закрыть открытые отрезки. */
    static synchronized void close(long elapsed, long uptime, double level) {
        withVpn.close(elapsed, uptime, level);
        noVpn.close(elapsed, uptime, level);
        hot.close(elapsed, uptime, level);
    }

    // ---------- нагрузка CPU и ток с включённым экраном ----------

    /** Период между замерами службы при включённом экране, мс. */
    static final long TICK_MS = 10_000L;
    /** Меньше стольких замеров (≈ 1 мин) — среднее не показывается. */
    static final int MIN_SAMPLES = 6;

    /**
     * Средняя загрузка CPU и ток разряда при включённом экране отдельно: обычный режим (индекс 0),
     * с VPN (1) и с раздачей интернета (2). Замеры раз в 10 с делает служба слежения (HourlyReport.sample).
     */
    static final class Load {
        final int[] nCpu = new int[3], nMa = new int[3];
        final double[] sumCpu = new double[3], sumMa = new double[3], maxCpu = {Double.NaN, Double.NaN, Double.NaN};

        void add(boolean vpn, double ma, double cpu) { add(vpn ? VPN : PLAIN, ma, cpu); }

        void add(int i, double ma, double cpu) {
            if (!Double.isNaN(cpu)) {
                nCpu[i]++; sumCpu[i] += cpu;
                maxCpu[i] = Double.isNaN(maxCpu[i]) ? cpu : Math.max(maxCpu[i], cpu);
            }
            if (!Double.isNaN(ma) && ma > 0 && ma < 8000) { nMa[i]++; sumMa[i] += ma; }
        }

        double cpu(boolean vpn) { return cpu(vpn ? VPN : PLAIN); }

        double cpu(int i) { return nCpu[i] < MIN_SAMPLES ? Double.NaN : sumCpu[i] / nCpu[i]; }

        double ma(boolean vpn) { return ma(vpn ? VPN : PLAIN); }

        double ma(int i) { return nMa[i] < MIN_SAMPLES ? Double.NaN : sumMa[i] / nMa[i]; }

        boolean any() { return nCpu[0] + nCpu[1] + nCpu[2] + nMa[0] + nMa[1] + nMa[2] > 0; }

        boolean has(int i) { return nCpu[i] + nMa[i] > 0; }

        String line(boolean vpn) { return line(vpn ? VPN : PLAIN); }

        /** «CPU 40 % (макс 96 %) · ток 518 мА · замеров ≈ 6 мин» — один режим. */
        String line(int i) {
            int n = Math.max(nCpu[i], nMa[i]);
            if (n == 0) return "нет данных";
            if (n < MIN_SAMPLES) return Util.f("мало замеров (%d, нужно ≥ %d)", n, MIN_SAMPLES);
            StringBuilder b = new StringBuilder();
            double c = cpu(i), m = ma(i);
            b.append(Double.isNaN(c) ? "CPU —" : Util.f("CPU %.0f %% (макс %.0f %%)", c, maxCpu[i]));
            b.append(Double.isNaN(m) ? " · ток —" : Util.f(" · ток %.0f мА", m));
            b.append(" · замеров ≈ ").append(ScreenTime.hm(n * TICK_MS));
            return b.toString();
        }

        /** Разница «с VPN − без»; null — с какой-то стороны мало замеров. */
        String diff() { return diff(VPN, PLAIN); }

        /** Разница режима a и режима b; null — мало замеров. */
        String diff(int a, int b) {
            StringBuilder s = new StringBuilder();
            if (!Double.isNaN(cpu(a)) && !Double.isNaN(cpu(b))) s.append(Util.f("CPU %+.1f п.п.", cpu(a) - cpu(b)));
            if (!Double.isNaN(ma(a)) && !Double.isNaN(ma(b))) {
                if (s.length() > 0) s.append(" · ");
                s.append(Util.f("ток %+.0f мА", ma(a) - ma(b)));
            }
            return s.length() == 0 ? null : s.toString();
        }

        String ser() {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 3; i++) b.append(nCpu[i]).append(',').append(nMa[i]).append(',')
                    .append(sumCpu[i]).append(',').append(sumMa[i]).append(',').append(Double.isNaN(maxCpu[i]) ? -1 : maxCpu[i]).append(';');
            return b.toString();
        }

        static Load parse(String s) {
            Load l = new Load();
            if (s == null) return l;
            String[] p = s.split(";");
            for (int i = 0; i < 3 && i < p.length; i++) {
                String[] f = p[i].split(",");
                if (f.length != 5) continue;
                try {
                    l.nCpu[i] = Integer.parseInt(f[0]); l.nMa[i] = Integer.parseInt(f[1]);
                    l.sumCpu[i] = Double.parseDouble(f[2]); l.sumMa[i] = Double.parseDouble(f[3]);
                    double m = Double.parseDouble(f[4]); l.maxCpu[i] = m < 0 ? Double.NaN : m;
                } catch (NumberFormatException ignored) { }
            }
            return l;
        }
    }

    /** Накоплено за всё время слежения. */
    static Load load = new Load();

    static synchronized void sample(boolean vpnNow, double ma, double cpu) { load.add(vpnNow, ma, cpu); }

    /** Замер в режиме mode (PLAIN, VPN или HOT). */
    static synchronized void sample(int mode, double ma, double cpu) { load.add(mode, ma, cpu); }

    /** Строки для отчёта: нагрузка в каждом режиме и разницы. Пусто, если замеров не было. */
    static String loadLines(Load l, String title) {
        if (l == null || !l.any()) return "";
        StringBuilder b = new StringBuilder();
        b.append(title).append(" с VPN: ").append(l.line(VPN)).append('\n');
        b.append(title).append(" без VPN: ").append(l.line(PLAIN)).append('\n');
        String d = l.diff();
        if (d != null) b.append("Разница (с VPN − без): ").append(d).append('\n');
        if (l.has(HOT)) {
            b.append(title).append(" с раздачей: ").append(l.line(HOT)).append('\n');
            String h = l.diff(HOT, PLAIN);
            if (h != null) b.append("Разница (раздача − обычный режим): ").append(h).append('\n');
        }
        return b.toString();
    }

    // ---------- сравнение ----------

    /** Итоги одного режима на момент el. */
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

    static synchronized Side hot(long el, long upt, double lvl) { return side(hot, el, upt, lvl); }

    /** Есть ли вообще данные для показа. */
    static synchronized boolean hasData() {
        return withVpn.off.ms > 0 || withVpn.on.ms > 0 || noVpn.off.ms > 0 || noVpn.on.ms > 0 || load.any()
                || withVpn.open != null || noVpn.open != null || !log.isEmpty() || hasHotData();
    }

    /** Есть ли данные про раздачу интернета (расход, нагрузка или записи журнала). */
    static synchronized boolean hasHotData() {
        return hot.off.ms > 0 || hot.on.ms > 0 || hot.open != null || load.has(HOT)
                || hotJ.totals(System.currentTimeMillis())[0] > 0;
    }

    /** «простой 1.6 %/ч (9 ч 10 мин) · сон 74 % · экран 11 %/ч (3 ч 5 мин)» — один режим. */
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
     * Разница a минус b словами; null — для вывода мало данных в одной из сторон.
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

    // ---------- журнал (обёртки для журнала VPN) ----------

    /** Время с VPN и без него по всему журналу: {с VPN, без VPN}, мс. */
    static long[] totals(long wall) { return vpnJ.totals(wall); }

    static long msBetween(long from, long to, boolean on, long wall) { return vpnJ.msBetween(from, to, on, wall); }

    /** Таблица последних переключений VPN. */
    static List<String[]> switches(int max, long wall, double levelNow) {
        return vpnJ.switches(max, wall, levelNow, "VPN вкл", "VPN выкл");
    }

    /** Время с VPN по дням. */
    static List<String[]> days(int days, long wall) { return vpnJ.days(days, wall, "VPN", "без VPN"); }

    // ---------- вкладка «Энергия» ----------

    /** Раздел «VPN и расход» и раздел «Раздача интернета» вкладки «Энергия». */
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
        synchronized (VpnSplit.class) {
            if (load.any()) {
                out.row("Нагрузка с VPN (экран вкл)", load.line(VPN), Section.NORMAL);
                out.row("Нагрузка без VPN (экран вкл)", load.line(PLAIN), Section.NORMAL);
                String ld = load.diff();
                if (ld != null) out.row("Разница нагрузки (с VPN − без)", ld, Section.INFO);
            }
        }
        out.note("«Без VPN» здесь — обычный режим: без VPN и без раздачи интернета (время с раздачей считается отдельно ниже). "
                + "Зарядка в сравнение не входит. На результат влияют и другие причины — сеть (мобильная тратит больше Wi-Fi), музыка, "
                + "кто будил телефон, — поэтому по одной-двум ночам выводов лучше не делать. Положительная разница простоя и отрицательная "
                + "разница сна — признак того, что с VPN телефон спит хуже.");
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
        hotPage(out, running, el, upt, lvl, capMah, wall, b);
    }

    /** Раздел «Раздача интернета». */
    private static void hotPage(Section out, boolean running, long el, long upt, double lvl, double capMah, long wall, Side plain) {
        boolean onNow = running && Hotspot.on;
        out.header("Раздача интернета", running ? (onNow ? "включена" : "выключена") : null, onNow ? Section.WARN : Section.NORMAL);
        long[] t = hotJ.totals(wall);
        synchronized (VpnSplit.class) {
            if (running && !hotJ.list.isEmpty()) {
                double[] last = hotJ.list.get(hotJ.list.size() - 1);
                out.row("Сейчас", (last[ON] == 1 ? "раздача включена" : "раздача выключена") + " с "
                        + new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.US).format(new java.util.Date((long) last[START]))
                        + " (" + ScreenTime.hm(length(last, wall)) + ")", onNow ? Section.WARN : Section.INFO);
            }
        }
        if (t[0] + t[1] >= 60_000)
            out.row("Время с раздачей", Util.f("%.0f %%", 100.0 * t[0] / (t[0] + t[1])) + " · раздача " + ScreenTime.hm(t[0])
                    + " · без раздачи " + ScreenTime.hm(t[1]));
        Side h = hot(el, upt, lvl);
        out.row("С раздачей", line(h), Section.NORMAL);
        out.row("Обычный режим (без VPN и раздачи)", line(plain), Section.NORMAL);
        String d = diff(h, plain, capMah);
        out.row("Разница (раздача − обычный режим)", d != null ? d : "пока мало данных: нужно ≥ 2 ч простоя и ≥ 30 мин экрана в каждом режиме",
                d != null ? Section.INFO : Section.MUTED);
        synchronized (VpnSplit.class) {
            if (load.has(HOT)) {
                out.row("Нагрузка с раздачей (экран вкл)", load.line(HOT), Section.NORMAL);
                String ld = load.diff(HOT, PLAIN);
                if (ld != null) out.row("Разница нагрузки (раздача − обычный режим)", ld, Section.INFO);
            }
        }
        List<String[]> days = hotJ.days(7, wall, "раздача", "без раздачи");
        if (!days.isEmpty()) {
            out.header("Раздача по дням");
            out.table(new String[]{"День", "Время"}, days, new float[]{0.3f, 0.7f});
        }
        List<String[]> sw = hotJ.switches(12, wall, lvl, "раздача вкл", "раздача выкл");
        if (!sw.isEmpty()) {
            out.header("Когда раздачу включали и выключали");
            out.table(new String[]{"Начало", "Состояние", "Длительность", "Заряд"}, sw, new float[]{0.27f, 0.27f, 0.23f, 0.23f});
        }
        out.row("Как определяется", Hotspot.on ? "по: " + Hotspot.how : "раздача не обнаружена", Section.MUTED);
        out.note("Раздача интернета (точка доступа, USB- или Bluetooth-модем) не даёт телефону уснуть — расход в простое с ней "
                + "обычно в 2–4 раза выше. Публичного способа узнать об этом у приложений нет, поэтому состояние определяется "
                + "несколькими способами сразу. Диагностика: " + Hotspot.diag);
    }

    // ---------- хранение ----------

    static synchronized void save(Context ctx) {
        try {
            withVpn.save(ctx); noVpn.save(ctx); hot.save(ctx);
            SharedPreferences.Editor ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
            ed.putString("log", vpnJ.ser()).putString("hlog", hotJ.ser()).putLong("seen", seenWall)
                    .putFloat("seen_lvl", (float) seenLevel).putString("load", load.ser()).putInt("fmt", FORMAT);
            ed.apply();
        } catch (Throwable ignored) { }
    }

    /**
     * Загрузить сохранённое. Что было, пока служба не работала, неизвестно: открытые отрезки не продолжаются.
     * Данные формата до 2 (в них время с раздачей интернета было смешано с «с VPN» / «без VPN») сбрасываются,
     * журналы переключений остаются.
     */
    static synchronized void load(Context ctx) {
        try {
            withVpn = EnergyStats.load(ctx, PREFS_ON); noVpn = EnergyStats.load(ctx, PREFS_OFF); hot = EnergyStats.load(ctx, PREFS_HOT);
            withVpn.open = null; noVpn.open = null; hot.open = null;
            SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            seenWall = p.getLong("seen", 0); seenLevel = p.getFloat("seen_lvl", Float.NaN);
            load = Load.parse(p.getString("load", ""));
            vpnJ.parse(p.getString("log", ""), seenWall, seenLevel);
            hotJ.parse(p.getString("hlog", ""), seenWall, seenLevel);
            if (p.contains("log") && p.getInt("fmt", 1) < FORMAT) {
                resetStats(ctx);
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("fmt", FORMAT).apply();
            }
        } catch (Throwable ignored) { }
    }

    /** Сброс сравнения по режимам (журналы переключений остаются). */
    static synchronized void resetStats(Context ctx) {
        withVpn = fresh(PREFS_ON); noVpn = fresh(PREFS_OFF); hot = fresh(PREFS_HOT); load = new Load();
        if (ctx != null) {
            EnergyStats.reset(ctx, PREFS_ON); EnergyStats.reset(ctx, PREFS_OFF); EnergyStats.reset(ctx, PREFS_HOT);
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("load").apply();
        }
    }

    /** Полный сброс (тесты). */
    static synchronized void reset(Context ctx) {
        resetStats(ctx);
        vpnJ.list.clear(); vpnJ.state = null; hotJ.list.clear(); hotJ.state = null;
        seenWall = 0; seenLevel = Double.NaN; nets.clear();
        Hotspot.reset();
        if (ctx != null) ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }
}
