package com.deviceinfo.app;

import static org.junit.Assert.*;

import android.app.AppOpsManager;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.os.Process;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowUsageStatsManager;

import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ForegroundAppsTest {
    private static final long S = 1000, M = 60 * S;
    /** Начало минуты. */
    private static final long W0 = 1_700_000_040_000L, MIN0 = W0 / M;
    private static final int RESUMED = 1, PAUSED = 2, SCREEN_ON = 15, SCREEN_OFF = 16, STOPPED = 23, SHUTDOWN = 26;

    private Context ctx;
    private ShadowUsageStatsManager shadow;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        shadow = Shadows.shadowOf((UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE));
        setMode(AppOpsManager.MODE_ALLOWED);
        install("app.scan", "Антивирус");
        install("app.chat", "Чат");
    }

    private void setMode(int mode) {
        AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        Shadows.shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName(), mode);
    }

    private void install(String pkg, String label) {
        PackageInfo p = new PackageInfo();
        p.packageName = pkg;
        p.applicationInfo = new ApplicationInfo();
        p.applicationInfo.packageName = pkg;
        p.applicationInfo.nonLocalizedLabel = label;
        Shadows.shadowOf(ctx.getPackageManager()).installPackage(p);
    }

    private void ev(String pkg, String cls, int type, long t) {
        shadow.addEvent(ShadowUsageStatsManager.EventBuilder.buildEvent()
                .setPackage(pkg).setClass(cls).setEventType(type).setTimeStamp(t).build());
    }

    @Test public void noAccess() {
        setMode(AppOpsManager.MODE_IGNORED);
        assertNull(ForegroundApps.byMinute(ctx, W0, W0 + M));
    }

    @Test public void appOpenedBeforePeriodAndSwitched() {
        ev("app.scan", "Main", RESUMED, W0 - 10 * M);            // открыто до начала периода
        ev("app.scan", "Main", PAUSED, W0 + M + 20 * S);
        ev("app.chat", "Main", RESUMED, W0 + M + 20 * S);        // во второй минуте: 20 с и 40 с
        ev("app.chat", "Main", PAUSED, W0 + 2 * M + 5 * S);
        ev("app.unknown", "Main", RESUMED, W0 + 2 * M + 5 * S);
        Map<Long, String> m = ForegroundApps.byMinute(ctx, W0, W0 + 3 * M);
        assertEquals("Антивирус", m.get(MIN0));
        assertEquals("Чат, Антивирус", m.get(MIN0 + 1));          // дольше бывшее — первым
        assertEquals("app.unknown", m.get(MIN0 + 2));             // 5 с «Чата» не называются; без названия — пакет
        assertNull(m.get(MIN0 + 3));
    }

    @Test public void screenOffAndShutdown() {
        ev("app.scan", "Main", RESUMED, W0);
        ev("android", null, SCREEN_OFF, W0 + M);
        ev("android", null, SCREEN_ON, W0 + 3 * M);
        ev("android", null, SHUTDOWN, W0 + 4 * M);
        Map<Long, String> m = ForegroundApps.byMinute(ctx, W0, W0 + 5 * M);
        assertEquals("Антивирус", m.get(MIN0));
        assertNull(m.get(MIN0 + 1));
        assertNull(m.get(MIN0 + 2));
        assertEquals("Антивирус", m.get(MIN0 + 3));
        assertNull(m.get(MIN0 + 4));
    }

    /** Новый экземпляр того же класса окна: запоздавший STOPPED старого не должен его стирать. */
    @Test public void sameClassReopenedKeepsApp() {
        ev("app.scan", "Sub", RESUMED, W0);
        ev("app.scan", "Sub", PAUSED, W0 + 10 * S);
        ev("app.scan", "Sub", RESUMED, W0 + 10 * S);
        ev("app.scan", "Sub", STOPPED, W0 + 11 * S);
        Map<Long, String> m = ForegroundApps.byMinute(ctx, W0, W0 + 2 * M);
        assertEquals("Антивирус", m.get(MIN0 + 1));
    }

    @Test public void nameInReportRow() {
        HourlyReport.reset();
        ChargeLog.reset();
        ev("app.scan", "Main", RESUMED, W0);
        ev("app.scan", "Main", PAUSED, W0 + 2 * M);
        HourlyReport.begin(null, W0, 0, 0, 80);
        HourlyReport.addMinute(W0 + M, 900, 70, 39.0);
        HourlyReport.addMinute(W0 + 3 * M, 300, 10, 35.0);       // приложение уже закрыто
        String extra = HourlyReport.extras(ctx, W0, W0 + 5 * M, 0, true);
        String t = HourlyReport.text(null, "9.9", W0 + 5 * M, 0, 0, 79, extra);
        assertTrue(t, t.contains("ток 900 (макс 900) мА · CPU 70 % (макс 70 %) · 39.0 °C · Антивирус\n"));
        assertTrue(t, t.contains("ток 300 (макс 300) мА · CPU 10 % (макс 10 %) · 35.0 °C\n"));
        HourlyReport.begin(null, W0 + 5 * M, 0, 0, 79);          // новый период — названия сброшены
        assertNull(HourlyReport.minApps);
    }
}
