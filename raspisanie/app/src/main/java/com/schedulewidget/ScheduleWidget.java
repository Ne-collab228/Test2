package com.schedulewidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import com.schedulewidget.Schedule;
import java.util.Calendar;

/* loaded from: classes.dex */
public class ScheduleWidget extends AppWidgetProvider {
    static final String TICK = "com.schedulewidget.TICK";

    @Override // android.appwidget.AppWidgetProvider, android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (action == null || action.startsWith("android.appwidget.action.")) {
            return;
        }
        updateAll(context);
    }

    @Override // android.appwidget.AppWidgetProvider
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] iArr) {
        updateAll(context);
    }

    @Override // android.appwidget.AppWidgetProvider
    public void onEnabled(Context context) {
        updateAll(context);
    }

    @Override // android.appwidget.AppWidgetProvider
    public void onDisabled(Context context) {
        cancelAlarm(context);
    }

    static PendingIntent tickIntent(Context context) {
        return PendingIntent.getBroadcast(context, 1, new Intent(context, (Class<?>) ScheduleWidget.class).setAction(TICK), 201326592);
    }

    static void cancelAlarm(Context context) {
        ((AlarmManager) context.getSystemService("alarm")).cancel(tickIntent(context));
    }

    static void schedule(Context context, long j) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        PendingIntent tickIntent = tickIntent(context);
        if (Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(0, j, tickIntent);
        } else {
            alarmManager.setAndAllowWhileIdle(0, j, tickIntent);
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void updateAll(Context context) {
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
        int[] appWidgetIds = appWidgetManager.getAppWidgetIds(new ComponentName(context, (Class<?>) ScheduleWidget.class));
        long currentTimeMillis = System.currentTimeMillis();
        Schedule.State compute = Schedule.compute(context, currentTimeMillis);
        for (int i : appWidgetIds) {
            appWidgetManager.updateAppWidget(i, build(context, i, currentTimeMillis, compute));
        }
        Notifier.run(context, compute, currentTimeMillis);
        if (appWidgetIds.length != 0 || Notifier.wanted(context)) {
            schedule(context, Math.min(compute.nextEvent, Notifier.nextNotify(context, currentTimeMillis)) + 500);
        } else {
            cancelAlarm(context);
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static RemoteViews build(Context context, int i, long j, Schedule.State state) {
        WStyle wStyle = WStyle.get(context);
        RemoteViews remoteViews = new RemoteViews(context.getPackageName(), R.layout.widget);
        if (state.lunch) {
            remoteViews.setImageViewBitmap(R.id.bg, WStyle.gradient(-54016, -19712));
            remoteViews.setInt(R.id.bg, "setImageAlpha", 255);
        } else {
            remoteViews.setImageViewBitmap(R.id.bg, wStyle.bitmap());
            remoteViews.setInt(R.id.bg, "setImageAlpha", (wStyle.alpha * 255) / 100);
        }
        float f = wStyle.scale / 100.0f;
        float f2 = 20.0f * f;
        remoteViews.setTextViewTextSize(R.id.day, 2, f2);
        remoteViews.setTextViewTextSize(R.id.date, 2, 10.0f * f);
        float f3 = 9.0f * f;
        remoteViews.setTextViewTextSize(R.id.label, 2, f3);
        remoteViews.setTextViewTextSize(R.id.main, 2, (state.lunch ? 24 : 15) * f);
        remoteViews.setTextViewTextSize(R.id.sub, 2, f * 11.0f);
        remoteViews.setTextViewTextSize(R.id.timer, 2, f2);
        remoteViews.setTextViewTextSize(R.id.cap, 2, f3);
        Calendar calendar = state.cal;
        remoteViews.setTextViewText(R.id.day, Schedule.DAY_SHORT[Schedule.dowOf(calendar)]);
        remoteViews.setTextViewText(R.id.date, Schedule.dateLabel(calendar));
        remoteViews.setTextViewText(R.id.label, state.label);
        remoteViews.setTextViewText(R.id.main, state.main);
        remoteViews.setTextViewText(R.id.sub, state.sub);
        remoteViews.setTextViewText(R.id.cap, state.cap);
        if (state.progress >= 0) {
            remoteViews.setViewVisibility(R.id.bar, 0);
            remoteViews.setProgressBar(R.id.bar, 100, Math.max(0, Math.min(100, state.progress)), false);
        } else {
            remoteViews.setViewVisibility(R.id.bar, 4);
        }
        boolean z = state.empty || state.noTimer;
        remoteViews.setViewVisibility(R.id.timer, z ? 8 : 0);
        long elapsedRealtime = SystemClock.elapsedRealtime() + (state.target - j);
        remoteViews.setChronometerCountDown(R.id.timer, true);
        remoteViews.setChronometer(R.id.timer, elapsedRealtime, null, !z);
        remoteViews.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0, new Intent(context, (Class<?>) MainActivity.class), 201326592));
        return remoteViews;
    }
}
