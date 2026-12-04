package com.schedulewidget;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import java.lang.reflect.Array;
import java.util.Calendar;

/* loaded from: classes.dex */
public class TimesActivity extends Activity {
    RadioButton alwaysRb;
    EditText brkEt;
    LinearLayout chips;
    EditText durEt;
    EditText firstEt;
    TextView note;
    RadioButton onceRb;
    TextView reset;
    LinearLayout rows;
    int sel;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        Ui.init(this);
        super.onCreate(bundle);
        int intExtra = getIntent().getIntExtra("dow", Schedule.dowOf(Calendar.getInstance()));
        this.sel = intExtra;
        if (intExtra > 5) {
            this.sel = 0;
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(Ui.BG);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setGravity(16);
        linearLayout2.setBackgroundResource(R.drawable.bg_head);
        linearLayout2.setPadding(Ui.dp(this, 20.0f), Ui.dp(this, 40.0f), Ui.dp(this, 20.0f), Ui.dp(this, 18.0f));
        TextView text = Ui.text(this, "←", 24.0f, -1, true);
        text.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TimesActivity.this.m34lambda$onCreate$0$comschedulewidgetTimesActivity(view);
            }
        });
        text.setPadding(0, 0, Ui.dp(this, 16.0f), 0);
        linearLayout2.addView(text);
        linearLayout2.addView(Ui.text(this, "Звонки и длительность", 20.0f, -1, true));
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        this.chips = linearLayout3;
        linearLayout3.setPadding(Ui.dp(this, 10.0f), Ui.dp(this, 12.0f), Ui.dp(this, 10.0f), Ui.dp(this, 4.0f));
        linearLayout.addView(this.chips);
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(1);
        linearLayout4.setPadding(Ui.dp(this, 14.0f), Ui.dp(this, 6.0f), Ui.dp(this, 14.0f), Ui.dp(this, 24.0f));
        LinearLayout card = card();
        RadioGroup radioGroup = new RadioGroup(this);
        this.onceRb = new RadioButton(this);
        this.alwaysRb = new RadioButton(this);
        this.onceRb.setId(View.generateViewId());
        this.alwaysRb.setId(View.generateViewId());
        radioGroup.addView(this.onceRb);
        radioGroup.addView(this.alwaysRb);
        radioGroup.check(this.onceRb.getId());
        radioGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda1
            @Override // android.widget.RadioGroup.OnCheckedChangeListener
            public final void onCheckedChanged(RadioGroup radioGroup2, int i) {
                TimesActivity.this.m35lambda$onCreate$1$comschedulewidgetTimesActivity(radioGroup2, i);
            }
        });
        card.addView(radioGroup);
        TextView text2 = Ui.text(this, "", 12.0f, Ui.MUTED, false);
        this.note = text2;
        card.addView(text2, Ui.margins(this, Ui.lp(-2, -2), 4.0f, 6.0f, 0.0f, 0.0f));
        linearLayout4.addView(card);
        LinearLayout card2 = card();
        card2.addView(Ui.text(this, "Быстрая настройка", 16.0f, Ui.TEXT, true));
        card2.addView(Ui.text(this, "Задайте длительность урока — все звонки пересчитаются.", 12.0f, Ui.MUTED, false), Ui.margins(this, Ui.lp(-2, -2), 0.0f, 2.0f, 0.0f, 10.0f));
        LinearLayout linearLayout5 = new LinearLayout(this);
        EditText field = field(linearLayout5, "Первый урок", "ЧЧ:ММ");
        this.firstEt = field;
        field.setInputType(0);
        this.firstEt.setFocusable(false);
        this.firstEt.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TimesActivity.this.m37lambda$onCreate$3$comschedulewidgetTimesActivity(view);
            }
        });
        this.durEt = field(linearLayout5, "Урок, мин", "40");
        this.brkEt = field(linearLayout5, "Перемена, мин", "10");
        card2.addView(linearLayout5);
        LinearLayout linearLayout6 = new LinearLayout(this);
        int[] iArr = {30, 35, 40, 45};
        for (int i = 0; i < 4; i++) {
            final int i2 = iArr[i];
            TextView pill = Ui.pill(this, i2 + " мин", Ui.CARD_RUN, Ui.ACCENT_TEXT);
            pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda3
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    TimesActivity.this.m38lambda$onCreate$4$comschedulewidgetTimesActivity(i2, view);
                }
            });
            linearLayout6.addView(pill, Ui.margins(this, Ui.lp(-2, -2), 0.0f, 0.0f, 8.0f, 0.0f));
        }
        card2.addView(linearLayout6, Ui.margins(this, Ui.lp(-2, -2), 0.0f, 8.0f, 0.0f, 0.0f));
        TextView pill2 = Ui.pill(this, "Применить", Ui.ACCENT, -1);
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TimesActivity.this.m39lambda$onCreate$5$comschedulewidgetTimesActivity(view);
            }
        });
        card2.addView(pill2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 14.0f, 0.0f, 0.0f));
        linearLayout4.addView(card2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 10.0f, 0.0f, 0.0f));
        linearLayout4.addView(Ui.text(this, "Время каждого урока — нажмите, чтобы изменить", 13.0f, Ui.MUTED, true), Ui.margins(this, Ui.lp(-2, -2), 6.0f, 16.0f, 0.0f, 8.0f));
        LinearLayout linearLayout7 = new LinearLayout(this);
        this.rows = linearLayout7;
        linearLayout7.setOrientation(1);
        linearLayout4.addView(this.rows);
        TextView pill3 = Ui.pill(this, "", Ui.CARD, -2734779);
        this.reset = pill3;
        pill3.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TimesActivity.this.m40lambda$onCreate$6$comschedulewidgetTimesActivity(view);
            }
        });
        linearLayout4.addView(this.reset, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 8.0f, 0.0f, 0.0f));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout4);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        setContentView(linearLayout);
        fill();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$0$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m34lambda$onCreate$0$comschedulewidgetTimesActivity(View view) {
        finish();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$1$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m35lambda$onCreate$1$comschedulewidgetTimesActivity(RadioGroup radioGroup, int i) {
        fill();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$3$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m37lambda$onCreate$3$comschedulewidgetTimesActivity(View view) {
        int i = Schedule.timesFor(this, date())[0][0];
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda10
            @Override // android.app.TimePickerDialog.OnTimeSetListener
            public final void onTimeSet(TimePicker timePicker, int i2, int i3) {
                TimesActivity.this.m36lambda$onCreate$2$comschedulewidgetTimesActivity(timePicker, i2, i3);
            }
        }, i / 60, i % 60, true).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$2$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m36lambda$onCreate$2$comschedulewidgetTimesActivity(TimePicker timePicker, int i, int i2) {
        this.firstEt.setText(Schedule.hm((i * 60) + i2));
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$4$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m38lambda$onCreate$4$comschedulewidgetTimesActivity(int i, View view) {
        this.durEt.setText("" + i);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$5$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m39lambda$onCreate$5$comschedulewidgetTimesActivity(View view) {
        applyQuick();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$6$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m40lambda$onCreate$6$comschedulewidgetTimesActivity(View view) {
        if (once()) {
            Schedule.clearTimesOverride(this, date());
        } else {
            Schedule.resetTimes(this);
        }
        changed();
    }

    boolean once() {
        return this.onceRb.isChecked();
    }

    Calendar date() {
        return Schedule.nextDate(this.sel);
    }

    int[][] current() {
        return once() ? Schedule.timesFor(this, date()) : Schedule.times(this);
    }

    void save(int[][] iArr) {
        if (once()) {
            int[][] times = Schedule.times(this);
            boolean z = true;
            for (int i = 0; i < 8; i++) {
                int[] iArr2 = times[i];
                int i2 = iArr2[0];
                int[] iArr3 = iArr[i];
                if (i2 != iArr3[0] || iArr2[1] != iArr3[1]) {
                    z = false;
                }
            }
            if (z) {
                Schedule.clearTimesOverride(this, date());
            } else {
                Schedule.setTimesOverride(this, date(), iArr);
            }
        } else {
            Schedule.saveTimes(this, iArr);
        }
        changed();
    }

    LinearLayout card() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 16.0f), Ui.dp(this, 14.0f), Ui.dp(this, 16.0f), Ui.dp(this, 14.0f));
        linearLayout.setBackground(Ui.round(this, Ui.CARD, 18.0f));
        return linearLayout;
    }

    EditText field(LinearLayout linearLayout, String str, String str2) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.addView(Ui.text(this, str, 11.0f, Ui.MUTED, true));
        EditText editText = new EditText(this);
        editText.setHint(str2);
        editText.setSingleLine();
        editText.setInputType(2);
        editText.setTextSize(16.0f);
        linearLayout2.addView(editText);
        linearLayout.addView(linearLayout2, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 0.0f, 0.0f, 8.0f, 0.0f));
        return editText;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v43 */
    /* JADX WARN: Type inference failed for: r0v44 */
    /* JADX WARN: Type inference failed for: r0v53 */
    /* JADX WARN: Type inference failed for: r11v2, types: [android.widget.LinearLayout, android.view.View] */
    /* JADX WARN: Type inference failed for: r12v1, types: [android.widget.LinearLayout] */
    /* JADX WARN: Type inference failed for: r12v13, types: [android.widget.LinearLayout] */
    /* JADX WARN: Type inference failed for: r14v1, types: [android.widget.LinearLayout, android.view.View] */
    /* JADX WARN: Type inference failed for: r21v0 */
    /* JADX WARN: Type inference failed for: r21v1 */
    /* JADX WARN: Type inference failed for: r21v2 */
    /* JADX WARN: Type inference failed for: r3v0 */
    /* JADX WARN: Type inference failed for: r3v1, types: [boolean] */
    /* JADX WARN: Type inference failed for: r3v4 */
    void fill() {
        int i;
        String str;
        ?? r3;
        String str2;
        Calendar date = date();
        String str3 = Schedule.DAY_ACC[this.sel] + ", " + Schedule.dateLabel(date);
        this.chips.removeAllViews();
        int dowOf = Schedule.dowOf(Calendar.getInstance());
        final int i2 = 0;
        while (true) {
            i = 17;
            str = "";
            r3 = 1;
            boolean z = true;
            if (i2 >= 6) {
                break;
            }
            ?? r0 = i2 == this.sel;
            Calendar nextDate = Schedule.nextDate(i2);
            boolean hasTimesOverride = Schedule.hasTimesOverride(this, nextDate);
            ?? linearLayout = new LinearLayout(this);
            linearLayout.setOrientation(1);
            linearLayout.setGravity(17);
            linearLayout.setPadding(0, Ui.dp(this, 8.0f), 0, Ui.dp(this, 8.0f));
            linearLayout.setBackground(Ui.round(this, r0 != false ? Ui.ACCENT : Ui.CARD, 14.0f));
            TextView text = Ui.text(this, Schedule.DAY_SHORT[i2] + (hasTimesOverride ? " •" : ""), 13.0f, r0 != false ? -1 : hasTimesOverride ? -2065664 : Ui.TEXT, true);
            String str4 = "" + nextDate.get(5);
            int i3 = r0 != false ? -855638017 : Ui.MUTED;
            if (i2 != dowOf) {
                z = false;
            }
            TextView text2 = Ui.text(this, str4, 11.0f, i3, z);
            text.setGravity(17);
            text2.setGravity(17);
            linearLayout.addView(text);
            linearLayout.addView(text2);
            linearLayout.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda8
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    TimesActivity.this.m32lambda$fill$7$comschedulewidgetTimesActivity(i2, view);
                }
            });
            this.chips.addView(linearLayout, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 3.0f, 0.0f, 3.0f, 0.0f));
            i2++;
        }
        this.onceRb.setText("Только на " + str3);
        this.alwaysRb.setText("Навсегда (для всех дней)");
        boolean hasTimesOverride2 = Schedule.hasTimesOverride(this, date);
        TextView textView = this.note;
        if (once()) {
            str2 = hasTimesOverride2 ? "Сейчас на эту дату действуют особые звонки. В следующий " + Schedule.DAY_ACC[this.sel] + " время вернётся как в расписании." : "В следующий " + Schedule.DAY_ACC[this.sel] + " время уроков вернётся как в основном расписании.";
        } else {
            str2 = "Изменит основные звонки: так будет в каждый день, пока не поменяете снова.";
        }
        textView.setText(str2);
        this.reset.setText(once() ? "Вернуть обычные звонки на " + Schedule.dateLabel(date) : "Вернуть исходные звонки (как на фото)");
        this.reset.setVisibility((!once() || hasTimesOverride2) ? 0 : 8);
        int[][] current = current();
        this.firstEt.setText(Schedule.hm(current[0][0]));
        EditText editText = this.durEt;
        StringBuilder append = new StringBuilder().append("");
        int[] iArr = current[1];
        editText.setText(append.append(iArr[1] - iArr[0]).toString());
        this.brkEt.setText("" + Math.max(0, current[2][0] - current[1][1]));
        this.rows.removeAllViews();
        final int i4 = 0;
        while (i4 < 8) {
            ?? linearLayout2 = new LinearLayout(this);
            linearLayout2.setGravity(16);
            linearLayout2.setPadding(Ui.dp(this, 14.0f), Ui.dp(this, 12.0f), Ui.dp(this, 14.0f), Ui.dp(this, 12.0f));
            linearLayout2.setBackground(Ui.round(this, Ui.CARD, 14.0f));
            TextView text3 = Ui.text(this, str + i4, 15.0f, -1, r3);
            text3.setGravity(i);
            text3.setBackground(Ui.round(this, Ui.ACCENT, 12.0f));
            linearLayout2.addView(text3, new LinearLayout.LayoutParams(Ui.dp(this, 32.0f), Ui.dp(this, 32.0f)));
            ?? r21 = r3;
            linearLayout2.addView(Ui.text(this, Schedule.hm(current[i4][0]) + " – " + Schedule.hm(current[i4][r3]), 17.0f, Ui.TEXT, r3), Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 14.0f, 0.0f, 0.0f, 0.0f));
            StringBuilder sb = new StringBuilder();
            int[] iArr2 = current[i4];
            linearLayout2.addView(Ui.text(this, sb.append(iArr2[r21 == true ? 1 : 0] - iArr2[0]).append(" мин").toString(), 12.0f, Ui.MUTED, false));
            linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda9
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    TimesActivity.this.m33lambda$fill$8$comschedulewidgetTimesActivity(i4, view);
                }
            });
            this.rows.addView(linearLayout2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 0.0f, 0.0f, 6.0f));
            i4++;
            str = str;
            i = i;
            r3 = r21 == true ? 1 : 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$fill$7$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m32lambda$fill$7$comschedulewidgetTimesActivity(int i, View view) {
        this.sel = i;
        fill();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$fill$8$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m33lambda$fill$8$comschedulewidgetTimesActivity(int i, View view) {
        editRow(i);
    }

    void editRow(final int i) {
        final int[][] current = current();
        Toast.makeText(this, "Выберите начало, затем конец урока " + i, 0).show();
        TimePickerDialog.OnTimeSetListener onTimeSetListener = new TimePickerDialog.OnTimeSetListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda6
            @Override // android.app.TimePickerDialog.OnTimeSetListener
            public final void onTimeSet(TimePicker timePicker, int i2, int i3) {
                TimesActivity.this.m30lambda$editRow$10$comschedulewidgetTimesActivity(current, i, timePicker, i2, i3);
            }
        };
        int i2 = current[i][0];
        new TimePickerDialog(this, onTimeSetListener, i2 / 60, i2 % 60, true).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editRow$10$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m30lambda$editRow$10$comschedulewidgetTimesActivity(final int[][] iArr, final int i, TimePicker timePicker, int i2, int i3) {
        final int i4 = (i2 * 60) + i3;
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() { // from class: com.schedulewidget.TimesActivity$$ExternalSyntheticLambda7
            @Override // android.app.TimePickerDialog.OnTimeSetListener
            public final void onTimeSet(TimePicker timePicker2, int i5, int i6) {
                TimesActivity.this.m31lambda$editRow$9$comschedulewidgetTimesActivity(i4, iArr, i, timePicker2, i5, i6);
            }
        }, Math.min(23, iArr[i][1] / 60), iArr[i][1] % 60, true).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editRow$9$com-schedulewidget-TimesActivity, reason: not valid java name */
    public /* synthetic */ void m31lambda$editRow$9$comschedulewidgetTimesActivity(int i, int[][] iArr, int i2, TimePicker timePicker, int i3, int i4) {
        int i5 = (i3 * 60) + i4;
        if (i5 <= i) {
            Toast.makeText(this, "Конец должен быть позже начала", 0).show();
            return;
        }
        int[] iArr2 = iArr[i2];
        iArr2[0] = i;
        iArr2[1] = i5;
        save(iArr);
    }

    void applyQuick() {
        try {
            String[] split = this.firstEt.getText().toString().split(":");
            int parseInt = (Integer.parseInt(split[0].trim()) * 60) + Integer.parseInt(split[1].trim());
            int parseInt2 = Integer.parseInt(this.durEt.getText().toString().trim());
            int parseInt3 = Integer.parseInt(this.brkEt.getText().toString().trim());
            if (parseInt2 < 5 || parseInt2 > 120 || parseInt3 < 0 || (parseInt2 * 8) + parseInt + (parseInt3 * 7) >= 1440) {
                throw new Exception();
            }
            int[][] iArr = (int[][]) Array.newInstance((Class<?>) Integer.TYPE, 8, 2);
            for (int i = 0; i < 8; i++) {
                int[] iArr2 = iArr[i];
                int i2 = ((parseInt2 + parseInt3) * i) + parseInt;
                iArr2[0] = i2;
                iArr2[1] = i2 + parseInt2;
            }
            save(iArr);
            Toast.makeText(this, once() ? "Звонки изменены на " + Schedule.dateLabel(date()) : "Звонки обновлены", 0).show();
        } catch (Exception e) {
            Toast.makeText(this, "Проверьте значения (урок 5–120 мин, всё в пределах суток)", 1).show();
        }
    }

    void changed() {
        ScheduleWidget.updateAll(this);
        fill();
    }
}
