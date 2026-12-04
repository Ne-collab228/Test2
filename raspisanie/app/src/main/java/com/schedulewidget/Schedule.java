package com.schedulewidget;

import android.content.Context;
import android.content.SharedPreferences;
import com.schedulewidget.Schedule;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class Schedule {
    public static final int LUNCH_MIN = 20;
    public static final String[] DAY_SHORT = {"ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС"};
    public static final String[] DAY_FULL = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"};
    public static final String[] DAY_ACC = {"понедельник", "вторник", "среду", "четверг", "пятницу", "субботу", "воскресенье"};
    public static final String[] MONTHS = {"янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек"};
    static final int[] DEF_START = {680, 740, 790, 840, 900, 950, 1000, 1050};
    static final int[] DEF_END = {730, 780, 830, 880, 940, 990, 1040, 1090};
    static final String[][] DEF_LESSONS = {new String[]{"", "", "РОВ", "История", "Русский язык", "Музыка", "Литература", ""}, new String[]{"Физкультура", "Математика", "Русский язык", "Английский язык", "Труд", "Труд", "Русский язык", ""}, new String[]{"", "Математика", "Русский язык", "Литература", "ИЗО", "Биология", "", ""}, new String[]{"", "Литература", "Русский язык", "Английский язык", "Математика", "Математика", "История", "География"}, new String[]{"Математика", "История", "Русский язык", "Математика", "Английский язык", "Физкультура", "", ""}, new String[]{"", "", "", "", "", "", "", ""}, new String[]{"", "", "", "", "", "", "", ""}};
    static final String[][] DEF_ROOMS = {new String[]{"Математика", "308"}, new String[]{"Русский язык", "401"}, new String[]{"Литература", "401"}, new String[]{"География", "404"}, new String[]{"Английский язык", "202"}, new String[]{"Труд", "205"}, new String[]{"ИЗО", "208"}, new String[]{"Музыка", "208"}, new String[]{"Биология", "402"}, new String[]{"История", "405"}};
    static final Object[][] DEF_VACS = {new Object[]{20261005, 20261011, "Каникулы"}, new Object[]{20261116, 20261122, "Каникулы"}, new Object[]{20261229, 20270110, "Каникулы"}, new Object[]{20270222, 20270228, "Каникулы"}, new Object[]{20270412, 20270418, "Каникулы"}, new Object[]{20270531, 20270831, "Летние каникулы"}};

    /* loaded from: classes.dex */
    public static class State {
        public Calendar cal;
        public boolean empty;
        public boolean lunch;
        public long nextEvent;
        public boolean noTimer;
        public long target;
        public String label = "";
        public String main = "";
        public String sub = "";
        public String cap = "";
        public int progress = -1;
    }

    /* loaded from: classes.dex */
    public static class Lesson {
        public final int end;
        public final String name;
        public final int num;
        public final String room;
        public final int start;

        Lesson(int i, String str, int i2, int i3, String str2) {
            this.num = i;
            this.name = str;
            this.start = i2;
            this.end = i3;
            this.room = str2;
        }
    }

    static JSONObject rooms(Context context) {
        JSONObject jSONObject = new JSONObject();
        try {
            for (String[] strArr : DEF_ROOMS) {
                jSONObject.put(strArr[0], strArr[1]);
            }
            String string = sp(context).getString("rooms", null);
            if (string != null) {
                JSONObject jSONObject2 = new JSONObject(string);
                Iterator<String> keys = jSONObject2.keys();
                while (keys.hasNext()) {
                    String next = keys.next();
                    jSONObject.put(next, jSONObject2.getString(next));
                }
            }
        } catch (Exception e) {
        }
        return jSONObject;
    }

    public static String room(Context context, String str) {
        return rooms(context).optString(str, "");
    }

    public static void setRoom(Context context, String str, String str2) {
        if (str.isEmpty()) {
            return;
        }
        JSONObject rooms = rooms(context);
        try {
            rooms.put(str, str2);
        } catch (Exception e) {
        }
        sp(context).edit().putString("rooms", rooms.toString()).apply();
    }

    static String roomTag(Lesson lesson) {
        return lesson.room.isEmpty() ? "" : " · каб. " + lesson.room;
    }

    static SharedPreferences sp(Context context) {
        return context.getSharedPreferences("sched", 0);
    }

    public static int dowOf(Calendar calendar) {
        return (calendar.get(7) + 5) % 7;
    }

    public static int minOf(Calendar calendar) {
        return (calendar.get(11) * 60) + calendar.get(12);
    }

    public static int dkey(Calendar calendar) {
        return (calendar.get(1) * 10000) + ((calendar.get(2) + 1) * 100) + calendar.get(5);
    }

    static String okey(Calendar calendar, int i) {
        return dkey(calendar) + "#" + i;
    }

    public static String dateLabel(Calendar calendar) {
        return calendar.get(5) + " " + MONTHS[calendar.get(2)];
    }

    public static String hm(int i) {
        StringBuilder append = new StringBuilder().append(i / 60).append(":");
        int i2 = i % 60;
        return append.append(i2 < 10 ? "0" : "").append(i2).toString();
    }

    public static Calendar nextDate(int i) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(6, ((i - dowOf(calendar)) + 7) % 7);
        return calendar;
    }

    public static long atMinute(Calendar calendar, int i, int i2) {
        Calendar calendar2 = (Calendar) calendar.clone();
        calendar2.add(6, i);
        calendar2.set(11, i2 / 60);
        calendar2.set(12, i2 % 60);
        calendar2.set(13, 0);
        calendar2.set(14, 0);
        return calendar2.getTimeInMillis();
    }

    public static String[][] base(Context context) {
        String[][] strArr = (String[][]) Array.newInstance((Class<?>) String.class, 7, 8);
        for (int i = 0; i < 7; i++) {
            strArr[i] = (String[]) DEF_LESSONS[i].clone();
        }
        String string = sp(context).getString("base", null);
        if (string != null) {
            try {
                JSONArray jSONArray = new JSONArray(string);
                for (int i2 = 0; i2 < 7; i2++) {
                    if (i2 >= jSONArray.length()) {
                        break;
                    }
                    JSONArray jSONArray2 = jSONArray.getJSONArray(i2);
                    for (int i3 = 0; i3 < 8 && i3 < jSONArray2.length(); i3++) {
                        strArr[i2][i3] = jSONArray2.getString(i3);
                    }
                }
            } catch (Exception e) {
            }
        }
        return strArr;
    }

    public static String baseName(Context context, int i, int i2) {
        return base(context)[i][i2];
    }

    public static void setBase(Context context, int i, int i2, String str) {
        String[][] base = base(context);
        base[i][i2] = str;
        JSONArray jSONArray = new JSONArray();
        for (String[] strArr : base) {
            JSONArray jSONArray2 = new JSONArray();
            for (String str2 : strArr) {
                jSONArray2.put(str2);
            }
            jSONArray.put(jSONArray2);
        }
        sp(context).edit().putString("base", jSONArray.toString()).apply();
    }

    static JSONObject ov(Context context) {
        try {
            return new JSONObject(sp(context).getString("ov", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static boolean hasOverride(Context context, Calendar calendar, int i) {
        return ov(context).has(okey(calendar, i));
    }

    public static String effective(Context context, Calendar calendar, int i) {
        JSONObject ov = ov(context);
        String okey = okey(calendar, i);
        return ov.has(okey) ? ov.optString(okey, "") : base(context)[dowOf(calendar)][i];
    }

    public static void setOverride(Context context, Calendar calendar, int i, String str) {
        JSONObject ov = ov(context);
        try {
            ov.put(okey(calendar, i), str);
        } catch (Exception e) {
        }
        sp(context).edit().putString("ov", ov.toString()).apply();
    }

    public static void clearOverride(Context context, Calendar calendar, int i) {
        JSONObject ov = ov(context);
        ov.remove(okey(calendar, i));
        sp(context).edit().putString("ov", ov.toString()).apply();
    }

    public static void prune(Context context) {
        JSONObject ov = ov(context);
        int dkey = dkey(Calendar.getInstance());
        ArrayList arrayList = new ArrayList();
        Iterator<String> keys = ov.keys();
        while (keys.hasNext()) {
            String next = keys.next();
            try {
                if (Integer.parseInt(next.substring(0, next.indexOf(35))) < dkey) {
                    arrayList.add(next);
                }
            } catch (Exception e) {
                arrayList.add(next);
            }
        }
        if (!arrayList.isEmpty()) {
            Iterator it = arrayList.iterator();
            while (it.hasNext()) {
                ov.remove((String) it.next());
            }
            sp(context).edit().putString("ov", ov.toString()).apply();
        }
        pruneVacs(context);
        JSONObject vVar = tov(context);
        ArrayList arrayList2 = new ArrayList();
        Iterator<String> keys2 = vVar.keys();
        while (keys2.hasNext()) {
            String next2 = keys2.next();
            try {
                if (Integer.parseInt(next2) < dkey) {
                    arrayList2.add(next2);
                }
            } catch (Exception e2) {
                arrayList2.add(next2);
            }
        }
        if (!arrayList2.isEmpty()) {
            Iterator it2 = arrayList2.iterator();
            while (it2.hasNext()) {
                vVar.remove((String) it2.next());
            }
            sp(context).edit().putString("tov", vVar.toString()).apply();
        }
    }

    public static int[][] times(Context context) {
        int[][] iArr = (int[][]) Array.newInstance((Class<?>) Integer.TYPE, 8, 2);
        for (int i = 0; i < 8; i++) {
            int[] iArr2 = iArr[i];
            iArr2[0] = DEF_START[i];
            iArr2[1] = DEF_END[i];
        }
        String string = sp(context).getString("times", null);
        if (string != null) {
            try {
                JSONArray jSONArray = new JSONArray(string);
                for (int i2 = 0; i2 < 8; i2++) {
                    if (i2 >= jSONArray.length()) {
                        break;
                    }
                    JSONArray jSONArray2 = jSONArray.getJSONArray(i2);
                    iArr[i2][0] = jSONArray2.getInt(0);
                    iArr[i2][1] = jSONArray2.getInt(1);
                }
            } catch (Exception e) {
            }
        }
        return iArr;
    }

    public static void saveTimes(Context context, int[][] iArr) {
        JSONArray jSONArray = new JSONArray();
        for (int[] iArr2 : iArr) {
            jSONArray.put(new JSONArray().put(iArr2[0]).put(iArr2[1]));
        }
        sp(context).edit().putString("times", jSONArray.toString()).apply();
    }

    public static void resetTimes(Context context) {
        sp(context).edit().remove("times").apply();
    }

    static JSONObject tov(Context context) {
        try {
            return new JSONObject(sp(context).getString("tov", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static boolean hasTimesOverride(Context context, Calendar calendar) {
        return tov(context).has("" + dkey(calendar));
    }

    static JSONObject dtv(Context context) {
        try {
            return new JSONObject(sp(context).getString("dtimes", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void setDayTime(Context context, int i, int i2, int i3, int i4) {
        JSONObject dtv = dtv(context);
        try {
            int[] iArr = times(context)[i2];
            if (iArr[0] == i3 && iArr[1] == i4) {
                dtv.remove(i + "#" + i2);
            } else {
                dtv.put(i + "#" + i2, new JSONArray().put(i3).put(i4));
            }
        } catch (Exception e) {
        }
        sp(context).edit().putString("dtimes", dtv.toString()).apply();
    }

    public static int[][] timesFor(Context context, Calendar calendar) {
        int[][] times = times(context);
        try {
            JSONObject dtv = dtv(context);
            int dowOf = dowOf(calendar);
            for (int i = 0; i < 8; i++) {
                JSONArray optJSONArray = dtv.optJSONArray(dowOf + "#" + i);
                if (optJSONArray != null) {
                    times[i][0] = optJSONArray.getInt(0);
                    times[i][1] = optJSONArray.getInt(1);
                }
            }
        } catch (Exception e) {
        }
        try {
            JSONArray optJSONArray2 = tov(context).optJSONArray("" + dkey(calendar));
            if (optJSONArray2 != null) {
                for (int i2 = 0; i2 < 8; i2++) {
                    if (i2 >= optJSONArray2.length()) {
                        break;
                    }
                    JSONArray jSONArray = optJSONArray2.getJSONArray(i2);
                    times[i2][0] = jSONArray.getInt(0);
                    times[i2][1] = jSONArray.getInt(1);
                }
            }
        } catch (Exception e2) {
        }
        return times;
    }

    public static void setTimesOverride(Context context, Calendar calendar, int[][] iArr) {
        JSONArray jSONArray = new JSONArray();
        for (int[] iArr2 : iArr) {
            jSONArray.put(new JSONArray().put(iArr2[0]).put(iArr2[1]));
        }
        JSONObject vVar = tov(context);
        try {
            vVar.put("" + dkey(calendar), jSONArray);
        } catch (Exception e) {
        }
        sp(context).edit().putString("tov", vVar.toString()).apply();
    }

    public static void clearTimesOverride(Context context, Calendar calendar) {
        JSONObject vVar = tov(context);
        vVar.remove("" + dkey(calendar));
        sp(context).edit().putString("tov", vVar.toString()).apply();
    }

    /* loaded from: classes.dex */
    public static class Vac {
        public final int end;
        public final String name;
        public final int start;

        Vac(int i, int i2, String str) {
            this.start = i;
            this.end = i2;
            this.name = str;
        }
    }

    static void seedVacs(Context context) {
        if (sp(context).getBoolean("vac_seed1", false)) {
            return;
        }
        sp(context).edit().putBoolean("vac_seed1", true).apply();
        ArrayList arrayList = new ArrayList();
        try {
            JSONArray jSONArray = new JSONArray(sp(context).getString("vac", "[]"));
            for (int i = 0; i < jSONArray.length(); i++) {
                JSONArray jSONArray2 = jSONArray.getJSONArray(i);
                arrayList.add(new Vac(jSONArray2.getInt(0), jSONArray2.getInt(1), jSONArray2.getString(2)));
            }
        } catch (Exception e) {
        }
        for (Object[] objArr : DEF_VACS) {
            arrayList.add(new Vac(((Integer) objArr[0]).intValue(), ((Integer) objArr[1]).intValue(), (String) objArr[2]));
        }
        saveVacs(context, arrayList);
    }

    public static List<Vac> vacations(Context context) {
        seedVacs(context);
        ArrayList arrayList = new ArrayList();
        try {
            JSONArray jSONArray = new JSONArray(sp(context).getString("vac", "[]"));
            for (int i = 0; i < jSONArray.length(); i++) {
                JSONArray jSONArray2 = jSONArray.getJSONArray(i);
                arrayList.add(new Vac(jSONArray2.getInt(0), jSONArray2.getInt(1), jSONArray2.getString(2)));
            }
        } catch (Exception e) {
        }
        return arrayList;
    }

    static void saveVacs(Context context, List<Vac> list) {
        JSONArray jSONArray = new JSONArray();
        for (Vac vac : list) {
            jSONArray.put(new JSONArray().put(vac.start).put(vac.end).put(vac.name));
        }
        sp(context).edit().putString("vac", jSONArray.toString()).apply();
    }

    public static void addVacation(Context context, Calendar calendar, Calendar calendar2, String str) {
        List<Vac> vacations = vacations(context);
        int dkey = dkey(calendar);
        int dkey2 = dkey(calendar2);
        if (dkey2 < dkey) {
            dkey2 = dkey;
            dkey = dkey2;
        }
        if (str.isEmpty()) {
            str = "Выходной";
        }
        vacations.add(new Vac(dkey, dkey2, str));
        saveVacs(context, vacations);
    }

    public static void removeVacation(Context context, int i) {
        List<Vac> vacations = vacations(context);
        if (i < 0 || i >= vacations.size()) {
            return;
        }
        vacations.remove(i);
        saveVacs(context, vacations);
    }

    public static String vacationAt(Context context, Calendar calendar) {
        int dkey = dkey(calendar);
        for (Vac vac : vacations(context)) {
            if (dkey >= vac.start && dkey <= vac.end) {
                return vac.name;
            }
        }
        return null;
    }

    static void pruneVacs(Context context) {
        int dkey = dkey(Calendar.getInstance());
        List<Vac> vacations = vacations(context);
        ArrayList arrayList = new ArrayList();
        for (Vac vac : vacations) {
            if (vac.end >= dkey) {
                arrayList.add(vac);
            }
        }
        if (arrayList.size() != vacations.size()) {
            saveVacs(context, arrayList);
        }
    }

    public static String dkeyLabel(int i) {
        return (i % 100) + " " + MONTHS[((i / 100) % 100) - 1];
    }

    public static void clearDay(Context context, Calendar calendar) {
        for (int i = 0; i < 8; i++) {
            clearOverride(context, calendar, i);
        }
        clearTimesOverride(context, calendar);
    }

    public static List<Lesson> forDate(Context context, Calendar calendar) {
        ArrayList arrayList = new ArrayList();
        if (vacationAt(context, calendar) != null) {
            return arrayList;
        }
        int[][] timesFor = timesFor(context, calendar);
        JSONObject rooms = rooms(context);
        for (int i = 0; i < 8; i++) {
            String effective = effective(context, calendar, i);
            if (!effective.isEmpty()) {
                int[] iArr = timesFor[i];
                arrayList.add(new Lesson(i, effective, iArr[0], iArr[1], rooms.optString(effective, "")));
            }
        }
        Collections.sort(arrayList, new Comparator() { // from class: com.schedulewidget.Schedule$$ExternalSyntheticLambda0
            @Override // java.util.Comparator
            public final int compare(Object obj, Object obj2) {
                return Schedule.lambda$forDate$0((Schedule.Lesson) obj, (Schedule.Lesson) obj2);
            }
        });
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ int lambda$forDate$0(Lesson lesson, Lesson lesson2) {
        int i;
        int i2;
        if (lesson.start != lesson2.start) {
            i = lesson.start;
            i2 = lesson2.start;
        } else {
            i = lesson.num;
            i2 = lesson2.num;
        }
        return Integer.compare(i, i2);
    }

    public static State compute(Context context, long j) {
        Lesson lesson;
        Lesson lesson2;
        String sb;
        State state = new State();
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(j);
        state.cal = calendar;
        int minOf = minOf(calendar);
        List<Lesson> forDate = forDate(context, calendar);
        Lesson lesson3 = null;
        Lesson lesson4 = null;
        int i = 0;
        while (true) {
            if (i >= forDate.size()) {
                lesson = null;
                lesson2 = null;
                break;
            }
            lesson2 = forDate.get(i);
            if (minOf >= lesson2.start && minOf < lesson2.end) {
                int i2 = i + 1;
                if (i2 < forDate.size()) {
                    lesson2 = forDate.get(i2);
                    lesson = null;
                    lesson3 = lesson2;
                } else {
                    lesson = null;
                    lesson3 = lesson2;
                    lesson2 = null;
                }
            } else if (lesson2.start <= minOf) {
                i++;
                lesson4 = lesson2;
            } else {
                int i3 = i + 1;
                lesson = i3 < forDate.size() ? forDate.get(i3) : null;
            }
        }
        if (lesson3 != null) {
            long atMinute = atMinute(calendar, 0, lesson3.start);
            long atMinute2 = atMinute(calendar, 0, lesson3.end);
            state.target = atMinute2;
            state.nextEvent = atMinute2;
            state.progress = (int) (((j - atMinute) * 100) / Math.max(1L, atMinute2 - atMinute));
            state.label = "ИДЁТ УРОК · " + hm(lesson3.start) + "–" + hm(lesson3.end) + roomTag(lesson3);
            state.main = lesson3.name;
            if (lesson2 == null) {
                state.sub = "Это последний урок";
                state.cap = "до конца";
            } else {
                int i4 = lesson2.start - lesson3.end;
                if (i4 >= 20) {
                    state.sub = "Потом: 🍽 ОБЕД в " + hm(lesson3.end) + " (" + i4 + " мин)";
                    state.cap = "до ОБЕДА";
                } else {
                    state.sub = "Далее: " + lesson2.name + (lesson2.room.isEmpty() ? "" : " (" + lesson2.room + ")") + ", " + hm(lesson2.start);
                    state.cap = "до перемены";
                }
            }
        } else if (lesson2 != null) {
            state.target = atMinute(calendar, 0, lesson2.start);
            state.nextEvent = state.target;
            if (lesson4 != null && lesson2.start - lesson4.end >= 20) {
                state.lunch = true;
                int i5 = lesson2.start - lesson4.end;
                long atMinute3 = atMinute(calendar, 0, lesson4.end);
                state.progress = (int) (((j - atMinute3) * 100) / Math.max(1L, state.target - atMinute3));
                state.label = "🍽 ОБЕД · " + i5 + " МИН ПРАЗДНИКА 🍽";
                state.main = "ОБЕД!!!";
                state.sub = "Потом: " + lesson2.name + (lesson2.room.isEmpty() ? "" : " (" + lesson2.room + ")") + ", " + hm(lesson2.start);
                state.cap = "до конца обеда";
            } else {
                state.label = (forDate.get(0) == lesson2 ? "СКОРО УРОКИ · в " : "ПЕРЕМЕНА · урок в ") + hm(lesson2.start) + roomTag(lesson2);
                state.main = lesson2.name;
                state.sub = lesson == null ? "Это последний урок" : "Потом: " + lesson.name;
                state.cap = "до урока";
            }
        } else {
            List<Lesson> arrayList = new ArrayList<>();
            int i6 = 1;
            while (i6 <= 130) {
                Calendar calendar2 = (Calendar) calendar.clone();
                calendar2.add(6, i6);
                arrayList = forDate(context, calendar2);
                if (!arrayList.isEmpty()) {
                    break;
                }
                i6++;
            }
            long atMinute4 = atMinute(calendar, 1, 0);
            if (arrayList.isEmpty()) {
                state.empty = true;
                state.target = j;
                state.nextEvent = atMinute4;
                state.label = "РАСПИСАНИЕ ПУСТО";
                state.main = "Добавьте уроки";
                state.sub = "Откройте приложение «Перемена»";
            } else {
                Lesson lesson5 = arrayList.get(0);
                int dowOf = (dowOf(calendar) + i6) % 7;
                state.target = atMinute(calendar, i6, lesson5.start);
                state.nextEvent = Math.min(atMinute4, state.target);
                String vacationAt = vacationAt(context, calendar);
                Calendar calendar3 = (Calendar) calendar.clone();
                calendar3.add(6, i6);
                if (i6 == 1) {
                    sb = "ЗАВТРА";
                } else {
                    sb = (vacationAt != null ? new StringBuilder().append("С ").append(dateLabel(calendar3).toUpperCase()) : new StringBuilder().append("В ").append(DAY_ACC[dowOf].toUpperCase())).toString();
                }
                state.label = (vacationAt != null ? vacationAt.toUpperCase() + " · УРОКИ " : forDate.isEmpty() ? "СЕГОДНЯ БЕЗ УРОКОВ · " : "УРОКИ ОКОНЧЕНЫ · ") + sb + roomTag(lesson5);
                state.main = lesson5.name + ", " + hm(lesson5.start);
                state.sub = arrayList.size() > 1 ? "Далее: " + arrayList.get(1).name : "Один урок";
                state.cap = "до уроков";
                long j2 = state.target - j;
                if (j2 > 129600000) {
                    state.noTimer = true;
                    state.cap = "через " + (j2 / 86400000) + " дн.";
                }
            }
        }
        return state;
    }
}
