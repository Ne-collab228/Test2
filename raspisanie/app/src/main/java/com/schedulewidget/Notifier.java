package com.schedulewidget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.schedulewidget.Schedule;
import java.util.Calendar;
import java.util.Iterator;

/* JADX INFO: Access modifiers changed from: package-private */
/* loaded from: classes.dex */
public class Notifier {
    Notifier() {
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static SharedPreferences ui(Context context) {
        return context.getSharedPreferences("ui", 0);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static int remindMin(Context context) {
        return ui(context).getInt("remind", 0);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static boolean dndOn(Context context) {
        return ui(context).getBoolean("dnd", false);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static boolean lunchOn(Context context) {
        return ui(context).getBoolean("lunch_on", true);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static boolean wanted(Context context) {
        return remindMin(context) > 0 || dndOn(context) || lunchOn(context);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static long nextNotify(Context context, long j) {
        int remindMin = remindMin(context);
        long j2 = Long.MAX_VALUE;
        if (remindMin <= 0) {
            return Long.MAX_VALUE;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(j);
        for (int i = 0; i <= 1; i++) {
            Calendar calendar2 = (Calendar) calendar.clone();
            calendar2.add(6, i);
            Iterator<Schedule.Lesson> it = Schedule.forDate(context, calendar2).iterator();
            while (it.hasNext()) {
                long atMinute = Schedule.atMinute(calendar2, 0, it.next().start) - (remindMin * 60000);
                if (atMinute > j && atMinute < j2) {
                    j2 = atMinute;
                }
            }
        }
        return j2;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static void run(Context context, Schedule.State state, long j) {
        remind(context, j);
        dnd(context, state);
        lunch(context, state, j);
    }

    static void lunch(Context context, Schedule.State state, long j) {
        if (!state.lunch || !lunchOn(context)) {
            return;
        }
        String str = Schedule.dkey(state.cal) + "L";
        if (str.equals(ui(context).getString("last_lunch", ""))) {
            return;
        }
        ui(context).edit().putString("last_lunch", str).apply();
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        notificationManager.createNotificationChannel(new NotificationChannel("lunch", "Обед", 4));
        try {
            notificationManager.notify(1002, new Notification.Builder(context, "lunch").setSmallIcon(R.drawable.ic_notify).setContentTitle("🍽 ОБЕД!!! ПРАЗДНИК НАСТАЛ 🍽").setContentText(state.label.replace("🍽", "").trim() + " · " + state.sub).setContentIntent(PendingIntent.getActivity(context, 3, new Intent(context, (Class<?>) MainActivity.class), 201326592)).setAutoCancel(true).build());
        } catch (SecurityException e) {
        }
    }

    static void remind(Context context, long j) {
        int remindMin = remindMin(context);
        if (remindMin <= 0) {
            return;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(j);
        for (Schedule.Lesson lesson : Schedule.forDate(context, calendar)) {
            long atMinute = Schedule.atMinute(calendar, 0, lesson.start);
            long j2 = atMinute - (remindMin * 60000);
            String str = Schedule.dkey(calendar) + "#" + lesson.num;
            if (j >= j2 && j < atMinute && !str.equals(ui(context).getString("last_notified", ""))) {
                ui(context).edit().putString("last_notified", str).apply();
                post(context, lesson, (int) Math.max(1L, ((atMinute - j) + 30000) / 60000));
                return;
            }
        }
    }

    static void post(Context context, Schedule.Lesson lesson, int i) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        notificationManager.createNotificationChannel(new NotificationChannel("lessons", "Напоминания об уроках", 4));
        try {
            notificationManager.notify(1001, new Notification.Builder(context, "lessons").setSmallIcon(R.drawable.ic_notify).setContentTitle("Через " + i + " мин — " + lesson.name).setContentText("Начало в " + Schedule.hm(lesson.start) + (lesson.room.isEmpty() ? "" : " · каб. " + lesson.room)).setContentIntent(PendingIntent.getActivity(context, 2, new Intent(context, (Class<?>) MainActivity.class), 201326592)).setAutoCancel(true).build());
        } catch (SecurityException e) {
        }
    }

    static void dnd(Context context, Schedule.State state) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        SharedPreferences ui = ui(context);
        boolean z = ui.getBoolean("dnd_set", false);
        boolean isNotificationPolicyAccessGranted = notificationManager.isNotificationPolicyAccessGranted();
        boolean z2 = state.progress >= 0;
        if (dndOn(context) && isNotificationPolicyAccessGranted && z2) {
            if (!z) {
                ui.edit().putBoolean("dnd_set", true).putInt("dnd_prev", notificationManager.getCurrentInterruptionFilter()).apply();
                notificationManager.setInterruptionFilter(2);
                return;
            }
            return;
        }
        if (z) {
            if (isNotificationPolicyAccessGranted) {
                int i = ui.getInt("dnd_prev", 1);
                int i2 = i != 0 ? i : 1;
                if (notificationManager.getCurrentInterruptionFilter() == 2) {
                    notificationManager.setInterruptionFilter(i2);
                }
            }
            ui.edit().putBoolean("dnd_set", false).apply();
        }
    }
}
