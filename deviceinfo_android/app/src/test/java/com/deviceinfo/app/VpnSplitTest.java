package com.deviceinfo.app;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** VPN и расход: разделение статистики «с VPN / без VPN», журнал переключений, отчёты. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class VpnSplitTest {
    static final long M = 60_000L, H = 60 * M;
    static final long W0 = 1_700_000_000_000L; // wall начала

    Context ctx;

    @Before public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        VpnSplit.reset(ctx);
        HourlyReport.reset();
    }

    /** Событие на моменте t (мс от начала): экран выкл, не на зарядке; uptime — сколько процессор не спал. */
    private void ev(long t, long awake, double lvl, boolean screen, boolean vpn) {
        VpnSplit.event(t, awake, W0 + t, lvl, screen, false, false, false, vpn);
    }

    /** 8 ч простоя без VPN (−6 %, сон 90 %), затем 8 ч с VPN (−12 %, сон 60 %: бодрствовал 192 мин из 480): статистики не смешиваются. */
    @Test public void nightsAreSplitByVpn() {
        ev(0, 0, 90, false, false);
        ev(4 * H, 12 * M, 87, false, false);
        ev(8 * H, 48 * M, 84, false, true);         // VPN включили: отрезок «без VPN» закрыт (−6 % за 8 ч)
        ev(12 * H, 48 * M + 96 * M, 78, false, true);
        ev(16 * H, 48 * M + 192 * M, 72, true, true);  // экран включили: отрезок «с VPN» закрыт (−12 % за 8 ч)

        VpnSplit.Side off = VpnSplit.noVpn(16 * H, 0, 72), on = VpnSplit.withVpn(16 * H, 0, 72);
        assertEquals(8 * H, off.off.ms);
        assertEquals(0.75, off.offRate, 1e-9);
        assertEquals(1 - 48 / 480.0, off.sleep, 1e-9);
        assertEquals(8 * H, on.off.ms);
        assertEquals(1.5, on.offRate, 1e-9);
        assertEquals(1 - 192 / 480.0, on.sleep, 1e-9);

        String d = VpnSplit.diff(on, off, 4000);
        assertTrue(d, d.contains("простой +0.75 %/ч (≈ +30 мА)"));
        assertTrue(d, d.contains("сон -30 п.п."));
        String l = VpnSplit.line(on);
        assertTrue(l, l.contains("простой 1.50 %/ч (8 ч 0 мин)") && l.contains("сон 60 %"));
    }

    /** Основная статистика EnergyStats от VpnSplit не зависит; зарядка закрывает отрезки обеих. */
    @Test public void chargingClosesSegments() {
        ev(0, 0, 80, false, true);
        VpnSplit.event(3 * H, 3 * H, W0 + 3 * H, 79, false, true, false, false, true); // зарядка
        assertNull(VpnSplit.withVpn.open);
        assertEquals(3 * H, VpnSplit.withVpn.off.ms);
        assertEquals(0, VpnSplit.noVpn.off.ms);
        assertTrue(VpnSplit.hasData());
    }

    /** Журнал: переключения, время, таблица и «по дням». */
    @Test public void logSwitchesAndDays() {
        ev(0, 0, 90, false, false);            // без VPN
        ev(2 * H, 0, 88, false, true);         // VPN вкл через 2 ч
        ev(5 * H, 0, 80, false, false);        // VPN выкл через 3 ч
        ev(6 * H, 0, 78, false, false);        // без изменений — записи не прибавляется
        assertEquals(3, VpnSplit.log.size());
        long now = W0 + 6 * H;
        long[] t = VpnSplit.totals(now);
        assertEquals(3 * H, t[0]);
        assertEquals(2 * H + 1 * H, t[1]);

        List<String[]> sw = VpnSplit.switches(10, now, 78);
        assertEquals(3, sw.size());
        assertEquals("VPN выкл (сейчас)", sw.get(0)[1]);          // новые сверху
        assertEquals("1 ч 0 мин", sw.get(0)[2]);
        assertEquals("80 » 78 %", sw.get(0)[3]);
        assertEquals("VPN вкл", sw.get(1)[1]);
        assertEquals("3 ч 0 мин", sw.get(1)[2]);
        assertEquals("88 » 80 %", sw.get(1)[3]);

        List<String[]> days = VpnSplit.days(7, now);
        assertFalse(days.isEmpty());
        assertTrue(days.get(0)[1], days.get(0)[1].contains("VPN"));
        // в сумме по дням — те же 3 ч с VPN и 3 ч без
        long on = 0, off = 0;
        for (long d = 0; d < 3; d++) {
            long from = W0 - 24 * H + d * 24 * H, to = from + 24 * H;
            on += VpnSplit.msBetween(from, to, true, now); off += VpnSplit.msBetween(from, to, false, now);
        }
        assertEquals(3 * H, on);
        assertEquals(3 * H, off);
    }

    /** Сохранение и загрузка: открытая запись журнала заканчивается там, где служба видела её в последний раз. */
    @Test public void persistence() {
        ev(0, 0, 90, false, true);
        ev(2 * H, 20 * M, 88, false, true);
        VpnSplit.save(ctx);
        VpnSplit.log.clear(); VpnSplit.vpnJ.state = null;
        VpnSplit.resetStats(null);
        VpnSplit.load(ctx);
        assertEquals(1, VpnSplit.log.size());
        double[] e = VpnSplit.log.get(0);
        assertEquals(W0 + 2 * H, (long) e[VpnSplit.END]);       // закрыта на последнем событии
        assertEquals(88, e[VpnSplit.LVL1], 1e-3);
        assertNull(VpnSplit.vpnJ.state);                         // состояние после загрузки неизвестно
        assertNull(VpnSplit.withVpn.open);
        assertEquals(0, VpnSplit.withVpn.off.ms);                // отрезок ещё не закрывался (на 2 ч — открытый)
        VpnSplit.save(ctx);
    }

    /** Закрытый отрезок попадает в итоги и переживает перезагрузку. */
    @Test public void closedSegmentPersists() {
        ev(0, 0, 90, false, true);
        ev(3 * H, 30 * M, 87, true, true); // экран вкл — отрезок «с VPN» закрыт
        VpnSplit.save(ctx);
        VpnSplit.resetStats(null);
        VpnSplit.load(ctx);
        assertEquals(3 * H, VpnSplit.withVpn.off.ms);
        assertEquals(3, VpnSplit.withVpn.off.pct, 1e-6);
        assertEquals(0, VpnSplit.noVpn.off.ms);
    }

    /** Сброс статистики сравнения не трогает журнал. */
    @Test public void resetKeepsLog() {
        ev(0, 0, 90, false, true);
        ev(3 * H, 0, 87, true, true);
        VpnSplit.resetStats(ctx);
        assertEquals(0, VpnSplit.withVpn.off.ms);
        assertEquals(1, VpnSplit.log.size());
    }

    /** Состояние VPN по обратным вызовам сети: несколько сетей, выключение — когда пропала последняя. */
    @Test public void networkTracking() {
        assertFalse(VpnSplit.isOn());
        assertTrue(VpnSplit.net(1, true));
        assertFalse(VpnSplit.net(1, true));    // повтор — не изменение
        assertFalse(VpnSplit.net(2, true));
        assertTrue(VpnSplit.isOn());
        assertFalse(VpnSplit.net(1, false));   // ещё есть вторая
        assertTrue(VpnSplit.isOn());
        assertTrue(VpnSplit.net(2, false));
        assertFalse(VpnSplit.isOn());
        assertFalse(VpnSplit.net(9, false));   // пропажа неизвестной сети — ничего
    }

    /** Часовой отчёт: время с VPN, переключения в событиях, сравнение в итогах с начала слежения. */
    @Test public void hourlyReportShowsVpn() {
        EnergyStats s = new EnergyStats();
        HourlyReport.begin(s, W0, 0, 0, 80);
        HourlyReport.vpn(W0, 80, false);                       // первое состояние — без записи в события
        HourlyReport.vpn(W0 + 20 * M, 79, true);               // VPN включили
        HourlyReport.vpn(W0 + 50 * M, 76, false);              // выключили
        long[] sp = HourlyReport.vpnSpans(W0 + 60 * M);
        assertEquals(30 * M, sp[0]);
        assertEquals(30 * M, sp[1]);
        ev(0, 0, 80, false, true);
        ev(3 * H, 30 * M, 77, true, true);
        ev(3 * H, 30 * M, 77, true, false);
        String t = HourlyReport.text(s, "9.9", W0 + H, 60 * M, 12 * M, 76);
        assertTrue(t, t.contains("[VPN]"));
        assertTrue(t, t.contains("VPN включён 30 мин 0 с из 1 ч 0 мин (50 %)"));
        assertTrue(t, t.contains("VPN вкл · 79 %"));
        assertTrue(t, t.contains("VPN выкл · 76 %"));
        assertTrue(t, t.contains("VPN вкл: простой"));
        assertTrue(t, t.contains("VPN выкл: простой"));
    }

    /** Вкладка «Энергия» строится без ошибок и показывает раздел VPN. */
    @Test public void pageRenders() {
        ev(0, 0, 90, false, false);
        ev(2 * H, 0, 88, false, true);
        Section out = new Section();
        VpnSplit.page(out, true, 3 * H, 3 * H, 85, 4692);
        String t = out.toText();
        assertTrue(t, t.contains("VPN и расход"));
        assertTrue(t, t.contains("С VPN"));
        assertTrue(t, t.contains("Без VPN"));
        assertTrue(t, t.contains("Когда VPN включали и выключали"));
    }

    /** Нагрузка CPU и ток: средние отдельно с VPN и без, минимум замеров, разница, сериализация. */
    @Test public void loadSplit() {
        VpnSplit.Load l = new VpnSplit.Load();
        for (int i = 0; i < 12; i++) l.add(false, 500, 40);      // без VPN: 12 замеров
        for (int i = 0; i < 6; i++) l.add(true, 600, 30);        // с VPN: 6 замеров
        l.add(true, 600, 90);
        assertEquals(40, l.cpu(false), 1e-9);
        assertEquals(500, l.ma(false), 1e-9);
        assertEquals((6 * 30 + 90) / 7.0, l.cpu(true), 1e-9);
        assertEquals(90, l.maxCpu[1], 1e-9);
        String d = l.diff();
        assertTrue(d, d.contains("CPU -") && d.contains("ток +100 мА"));
        assertTrue(l.line(false), l.line(false).contains("CPU 40 % (макс 40 %) · ток 500 мА · замеров ≈ 2 мин"));

        VpnSplit.Load few = new VpnSplit.Load();
        few.add(true, 500, 20);
        assertTrue(Double.isNaN(few.cpu(true)));
        assertNull(few.diff());
        assertEquals("мало замеров (1, нужно ≥ 6)", few.line(true));
        assertEquals("нет данных", few.line(false));

        VpnSplit.Load back = VpnSplit.Load.parse(l.ser());
        assertEquals(l.cpu(false), back.cpu(false), 1e-9);
        assertEquals(l.cpu(true), back.cpu(true), 1e-9);
        assertEquals(l.ma(true), back.ma(true), 1e-9);
        assertEquals(l.maxCpu[1], back.maxCpu[1], 1e-9);
        assertTrue(Double.isNaN(few.maxCpu[0]) && Double.isNaN(VpnSplit.Load.parse(few.ser()).maxCpu[0]));
        assertFalse(VpnSplit.Load.parse("мусор").any());
        // некорректный ток не считается
        VpnSplit.Load bad = new VpnSplit.Load();
        bad.add(false, 99999, Double.NaN);
        bad.add(false, Double.NaN, 10);
        assertEquals(0, bad.nMa[0]);
        assertEquals(1, bad.nCpu[0]);
    }

    /** Часовой отчёт: блок нагрузки с VPN и без, строки в сводке; в «С начала слежения» — накопленное. */
    @Test public void hourlyReportHasLoadSplit() {
        EnergyStats s = new EnergyStats();
        HourlyReport.begin(s, W0, 0, 0, 80);
        for (int i = 0; i < 20; i++) HourlyReport.sample(500, 40, 30, false);
        for (int i = 0; i < 10; i++) HourlyReport.sample(700, 60, 31, true);
        String t = HourlyReport.text(s, "9.9", W0 + H, 60 * M, 12 * M, 76);
        assertTrue(t, t.contains("[Нагрузка с VPN, без VPN и с раздачей (экран включён)]"));
        assertTrue(t, t.contains("Нагрузка с VPN: CPU 60 % (макс 60 %) · ток 700 мА"));
        assertTrue(t, t.contains("Нагрузка без VPN: CPU 40 % (макс 40 %) · ток 500 мА"));
        assertTrue(t, t.contains("Разница (с VPN − без): CPU +20.0 п.п. · ток +200 мА"));
        assertTrue(t, t.contains("Нагрузка (экран вкл) с VPN: CPU 60 %"));    // накопленное с начала слежения
        // следующий период начинается с нуля
        HourlyReport.begin(s, W0 + H, 60 * M, 12 * M, 76);
        String t2 = HourlyReport.text(s, "9.9", W0 + 2 * H, 120 * M, 24 * M, 75);
        assertFalse(t2, t2.contains("[Нагрузка с VPN, без VPN"));
    }

    /** Нагрузка за период переживает перезапуск службы (сохранение и загрузка). */
    @Test public void loadSurvivesRestart() {
        EnergyStats s = new EnergyStats();
        HourlyReport.begin(s, System.currentTimeMillis(), 0, 0, 80);
        for (int i = 0; i < 8; i++) HourlyReport.sample(500, 40, 30, true);
        HourlyReport.save(ctx);
        VpnSplit.save(ctx);
        HourlyReport.vpnLoad = new VpnSplit.Load();
        VpnSplit.load = new VpnSplit.Load();
        HourlyReport.reset();
        try { // reset() помечает «уже загружено» — для проверки загрузки флаг снимаем
            java.lang.reflect.Field f = HourlyReport.class.getDeclaredField("loaded");
            f.setAccessible(true); f.setBoolean(null, false);
        } catch (ReflectiveOperationException e) { fail(e.toString()); }
        HourlyReport.load(ctx, s);
        assertEquals(8, HourlyReport.vpnLoad.nCpu[1]);
        VpnSplit.load(ctx);
        assertEquals(8, VpnSplit.load.nCpu[1]);
        VpnSplit.resetStats(ctx);
        assertFalse(VpnSplit.load.any());
    }

    /** Вкладка «Энергия» показывает нагрузку с VPN и без. */
    @Test public void pageShowsLoad() {
        ev(0, 0, 90, false, false);
        for (int i = 0; i < 10; i++) { VpnSplit.sample(false, 500, 40); VpnSplit.sample(true, 600, 50); }
        Section out = new Section();
        VpnSplit.page(out, true, 3 * H, 3 * H, 85, 4692);
        String t = out.toText();
        assertTrue(t, t.contains("Нагрузка с VPN (экран вкл)"));
        assertTrue(t, t.contains("Нагрузка без VPN (экран вкл)"));
        assertTrue(t, t.contains("Разница нагрузки (с VPN − без): CPU +10.0 п.п. · ток +100 мА"));
    }

    // ---------- раздача интернета ----------

    /** Событие с раздачей интернета (hot) — 10 аргументов. */
    private void ev(long t, long awake, double lvl, boolean screen, boolean vpn, boolean hot) {
        VpnSplit.event(t, awake, W0 + t, lvl, screen, false, false, false, vpn, hot);
    }

    /** Имена интерфейсов раздачи распознаются, обычные сети — нет. */
    @Test public void tetherInterfaceNames() {
        for (String n : new String[]{"ap0", "ap1", "swlan0", "softap0", "wlan1", "rndis0", "ncm0", "usb0", "bt-pan", "bnep0"})
            assertTrue(n, Hotspot.isTetherIface(n));
        for (String n : new String[]{"wlan0", "lo", "rmnet_data0", "ccmni1", "p2p0", "dummy0", "tun0", "", null})
            assertFalse(String.valueOf(n), Hotspot.isTetherIface(n));
    }

    /** Системные рассылки о раздаче учитываются. */
    @Test public void tetherBroadcasts() {
        Hotspot.reset();
        assertFalse(Hotspot.fromIntent(new android.content.Intent("com.example.other")));
        assertTrue(Hotspot.fromIntent(new android.content.Intent(Hotspot.ACTION_AP).putExtra("wifi_state", Hotspot.AP_ENABLED)));
        assertTrue(Hotspot.detect(ctx));
        assertEquals("рассылка WIFI_AP_STATE", Hotspot.how);
        assertTrue(Hotspot.diag, Hotspot.diag.contains("WIFI_AP_STATE=13"));
        Hotspot.fromIntent(new android.content.Intent(Hotspot.ACTION_AP).putExtra("wifi_state", 11));   // выключена
        assertFalse(Hotspot.detect(ctx));
        assertEquals("", Hotspot.how);
        android.content.Intent te = new android.content.Intent(Hotspot.ACTION_TETHER);
        te.putStringArrayListExtra("tetherArray", new java.util.ArrayList<>(java.util.Arrays.asList("ap0")));
        Hotspot.fromIntent(te);
        assertTrue(Hotspot.detect(ctx));
        assertEquals("рассылка TETHER_STATE", Hotspot.how);
        Hotspot.reset();
    }

    /** Три режима не смешиваются: время с раздачей не попадает ни в «с VPN», ни в «без VPN». */
    @Test public void threeModesAreSeparate() {
        ev(0, 0, 90, false, false, false);                    // обычный режим 4 ч (−2 %)
        ev(4 * H, 10 * M, 88, false, false, true);            // включили раздачу: отрезок «без VPN» закрыт
        ev(8 * H, 10 * M + 200 * M, 78, false, true, true);   // VPN включили при раздаче — всё ещё раздача (−10 % за 4 ч)
        ev(12 * H, 10 * M + 400 * M, 68, false, true, false); // раздачу выключили, VPN остался: отрезок раздачи закрыт (4 ч, −10 %)
        ev(16 * H, 10 * M + 410 * M, 66, true, true, false);  // экран: отрезок «с VPN» закрыт (4 ч, −2 %)

        VpnSplit.Side plain = VpnSplit.noVpn(16 * H, 0, 66), vpn = VpnSplit.withVpn(16 * H, 0, 66), hot = VpnSplit.hot(16 * H, 0, 66);
        assertEquals(4 * H, plain.off.ms);
        assertEquals(2, plain.off.pct, 1e-9);
        assertEquals(8 * H, hot.off.ms);                       // 4 ч с раздачей без VPN + 4 ч с раздачей и VPN
        assertEquals(20, hot.off.pct, 1e-9);
        assertEquals(4 * H, vpn.off.ms);
        assertEquals(2, vpn.off.pct, 1e-9);
        assertEquals(0.5, plain.offRate, 1e-9);
        assertEquals(2.5, hot.offRate, 1e-9);
        String d = VpnSplit.diff(hot, plain, 4000);
        assertTrue(d, d.contains("простой +2.00 %/ч (≈ +80 мА)"));
        assertTrue(VpnSplit.hasHotData());
    }

    /** Журнал раздачи ведётся отдельно от журнала VPN. */
    @Test public void hotspotJournal() {
        ev(0, 0, 90, false, false, false);
        ev(2 * H, 0, 88, false, false, true);
        ev(3 * H, 0, 80, false, true, true);     // VPN включили, раздача идёт
        ev(5 * H, 0, 70, false, true, false);    // раздачу выключили
        assertEquals(3, VpnSplit.hotJ.list.size());
        assertEquals(2, VpnSplit.vpnJ.list.size());
        long now = W0 + 6 * H;
        long[] ht = VpnSplit.hotJ.totals(now);
        assertEquals(3 * H, ht[0]);
        assertEquals(2 * H + 1 * H, ht[1]);
        List<String[]> sw = VpnSplit.hotJ.switches(10, now, 70, "раздача вкл", "раздача выкл");
        assertEquals("раздача выкл (сейчас)", sw.get(0)[1]);
        assertEquals("раздача вкл", sw.get(1)[1]);
        assertEquals("3 ч 0 мин", sw.get(1)[2]);
        List<String[]> days = VpnSplit.hotJ.days(7, now, "раздача", "без раздачи");
        assertFalse(days.isEmpty());
        assertTrue(days.get(0)[1], days.get(0)[1].contains("раздача"));
    }

    /** Нагрузка в трёх режимах: средние, разницы, сериализация (старый формат из 2 режимов читается). */
    @Test public void loadThreeModes() {
        VpnSplit.Load l = new VpnSplit.Load();
        for (int i = 0; i < 10; i++) { l.add(VpnSplit.PLAIN, 500, 40); l.add(VpnSplit.VPN, 520, 38); l.add(VpnSplit.HOT, 900, 60); }
        assertEquals(60, l.cpu(VpnSplit.HOT), 1e-9);
        assertEquals("CPU +20.0 п.п. · ток +400 мА", l.diff(VpnSplit.HOT, VpnSplit.PLAIN));
        assertEquals("CPU -2.0 п.п. · ток +20 мА", l.diff());
        String t = VpnSplit.loadLines(l, "Нагрузка");
        assertTrue(t, t.contains("Нагрузка с раздачей: CPU 60 %"));
        assertTrue(t, t.contains("Разница (раздача − обычный режим): CPU +20.0 п.п. · ток +400 мА"));
        VpnSplit.Load back = VpnSplit.Load.parse(l.ser());
        assertEquals(60, back.cpu(VpnSplit.HOT), 1e-9);
        VpnSplit.Load old = VpnSplit.Load.parse("12,12,480.0,6000.0,40.0;10,10,380.0,5200.0,60.0;"); // формат 1.0.27
        assertEquals(40, old.cpu(VpnSplit.PLAIN), 1e-9);
        assertFalse(old.has(VpnSplit.HOT));
        assertFalse(VpnSplit.loadLines(old, "Нагрузка").contains("с раздачей"));
    }

    /** Часовой отчёт: блок раздачи, события, сравнение; нагрузка с раздачей. */
    @Test public void hourlyReportShowsHotspot() {
        EnergyStats s = new EnergyStats();
        HourlyReport.begin(s, W0, 0, 0, 80);
        HourlyReport.hotspot(W0, 80, false);
        HourlyReport.hotspot(W0 + 20 * M, 78, true);
        HourlyReport.hotspot(W0 + 50 * M, 75, false);
        long[] hs = HourlyReport.hotSpans(W0 + 60 * M);
        assertEquals(30 * M, hs[0]);
        assertEquals(30 * M, hs[1]);
        for (int i = 0; i < 12; i++) HourlyReport.sample(900, 60, 30, VpnSplit.HOT);
        for (int i = 0; i < 12; i++) HourlyReport.sample(500, 40, 30, VpnSplit.PLAIN);
        ev(0, 0, 80, false, false, true);
        ev(3 * H, 30 * M, 70, true, false, true);
        String t = HourlyReport.text(s, "9.9", W0 + H, 60 * M, 12 * M, 76);
        assertTrue(t, t.contains("[Раздача интернета]"));
        assertTrue(t, t.contains("Раздача включена 30 мин 0 с из 1 ч 0 мин (50 %)"));
        assertTrue(t, t.contains("раздача интернета вкл · 78 %"));
        assertTrue(t, t.contains("раздача интернета выкл · 75 %"));
        assertTrue(t, t.contains("Раздача вкл: простой"));
        assertTrue(t, t.contains("Нагрузка с раздачей: CPU 60 %"));
        assertTrue(t, t.contains("раздача интернета включена 30 мин 0 с"));          // аномалия
    }

    /** Данные формата до 2 (раздача была смешана с VPN) при загрузке сбрасываются, журнал VPN остаётся. */
    @Test public void oldFormatIsReset() {
        ev(0, 0, 90, false, true);
        ev(3 * H, 30 * M, 87, true, true);
        VpnSplit.save(ctx);
        ctx.getSharedPreferences(VpnSplit.PREFS, Context.MODE_PRIVATE).edit().remove("fmt").commit();   // как было в 1.0.26–1.0.27
        VpnSplit.resetStats(null);
        VpnSplit.load(ctx);
        assertEquals(0, VpnSplit.withVpn.off.ms);                // накопленное сброшено
        assertEquals(1, VpnSplit.vpnJ.list.size());              // журнал остался
        ev(0, 0, 90, false, true);
        ev(3 * H, 30 * M, 87, true, true);
        VpnSplit.save(ctx);
        VpnSplit.resetStats(null);
        VpnSplit.load(ctx);                                       // формат уже 2 — данные сохраняются
        assertEquals(3 * H, VpnSplit.withVpn.off.ms);
    }

    /** Вкладка «Энергия» показывает раздел раздачи и диагностику. */
    @Test public void pageShowsHotspot() {
        Hotspot.reset();
        ev(0, 0, 90, false, false, false);
        ev(2 * H, 0, 88, false, false, true);
        Section out = new Section();
        VpnSplit.page(out, true, 3 * H, 3 * H, 85, 4692);
        String t = out.toText();
        assertTrue(t, t.contains("Раздача интернета"));
        assertTrue(t, t.contains("С раздачей"));
        assertTrue(t, t.contains("Обычный режим (без VPN и раздачи)"));
        assertTrue(t, t.contains("Диагностика:"));
        assertTrue(t, t.contains("Когда раздачу включали и выключали"));
    }
}
