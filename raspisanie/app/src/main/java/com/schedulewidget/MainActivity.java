package com.schedulewidget;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import com.schedulewidget.Schedule;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.IntConsumer;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    LinearLayout chips;
    ProgressBar hBar;
    TextView hCap;
    TextView hLabel;
    TextView hMain;
    TextView hSub;
    TextView hTimer;
    LinearLayout head;
    ObjectAnimator headPulse;
    boolean lastLunch;
    LinearLayout list;
    ObjectAnimator pulse;
    FrameLayout pvBox;
    View pvView;
    int sel;
    int tab;
    TextView tabSched;
    TextView tabSet;
    String pvSig = "";
    final Handler handler = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() { // from class: com.schedulewidget.MainActivity.1
        @Override // java.lang.Runnable
        public void run() {
            MainActivity.this.updateHeader();
            MainActivity.this.handler.postDelayed(this, 1000L);
        }
    };

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        Ui.init(this);
        super.onCreate(bundle);
        Schedule.prune(this);
        this.sel = Math.min(5, Schedule.dowOf(Calendar.getInstance()));
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(Ui.BG);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.head = linearLayout2;
        linearLayout2.setOrientation(1);
        this.head.setBackgroundResource(R.drawable.bg_head);
        this.head.setPadding(Ui.dp(this, 20.0f), Ui.dp(this, 40.0f), Ui.dp(this, 20.0f), Ui.dp(this, 20.0f));
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setGravity(16);
        linearLayout3.addView(Ui.text(this, "Перемена", 24.0f, -1, true), new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView pill = Ui.pill(this, "＋ Виджет", 872415231, -1);
        pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m16lambda$onCreate$0$comschedulewidgetMainActivity(view);
            }
        });
        linearLayout3.addView(pill);
        TextView pill2 = Ui.pill(this, Ui.dark ? "🌙" : "☀", 872415231, -1);
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m17lambda$onCreate$1$comschedulewidgetMainActivity(view);
            }
        });
        linearLayout3.addView(pill2, Ui.margins(this, Ui.lp(-2, -2), 8.0f, 0.0f, 0.0f, 0.0f));
        this.head.addView(linearLayout3);
        TextView text = Ui.text(this, "", 11.0f, -1275068417, true);
        this.hLabel = text;
        this.head.addView(text, Ui.margins(this, Ui.lp(-2, -2), 0.0f, 18.0f, 0.0f, 0.0f));
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setGravity(16);
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(1);
        this.hMain = Ui.text(this, "", 20.0f, -1, true);
        this.hSub = Ui.text(this, "", 13.0f, -637534209, false);
        linearLayout5.addView(this.hMain);
        linearLayout5.addView(this.hSub);
        linearLayout4.addView(linearLayout5, new LinearLayout.LayoutParams(0, -2, 1.0f));
        LinearLayout linearLayout6 = new LinearLayout(this);
        linearLayout6.setOrientation(1);
        linearLayout6.setGravity(1);
        this.hTimer = Ui.text(this, "", 30.0f, -1, true);
        this.hCap = Ui.text(this, "", 11.0f, -1275068417, false);
        linearLayout6.addView(this.hTimer);
        linearLayout6.addView(this.hCap);
        linearLayout4.addView(linearLayout6);
        this.head.addView(linearLayout4, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 4.0f, 0.0f, 0.0f));
        ProgressBar progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        this.hBar = progressBar;
        progressBar.setMax(100);
        this.hBar.setProgressDrawable(getDrawable(R.drawable.bar));
        this.head.addView(this.hBar, Ui.margins(this, Ui.lp(-1, Ui.dp(this, 4.0f)), 0.0f, 12.0f, 0.0f, 0.0f));
        linearLayout.addView(this.head);
        LinearLayout linearLayout7 = new LinearLayout(this);
        linearLayout7.setPadding(Ui.dp(this, 14.0f), Ui.dp(this, 12.0f), Ui.dp(this, 14.0f), 0);
        this.tabSched = Ui.pill(this, "📅 Расписание", Ui.ACCENT, -1);
        this.tabSet = Ui.pill(this, "⚙ Настройки", Ui.CARD, Ui.MUTED);
        this.tabSched.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda6
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m18lambda$onCreate$2$comschedulewidgetMainActivity(view);
            }
        });
        this.tabSet.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m19lambda$onCreate$3$comschedulewidgetMainActivity(view);
            }
        });
        linearLayout7.addView(this.tabSched, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 0.0f, 0.0f, 4.0f, 0.0f));
        linearLayout7.addView(this.tabSet, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 4.0f, 0.0f, 0.0f, 0.0f));
        linearLayout.addView(linearLayout7);
        LinearLayout linearLayout8 = new LinearLayout(this);
        this.chips = linearLayout8;
        linearLayout8.setPadding(Ui.dp(this, 10.0f), Ui.dp(this, 10.0f), Ui.dp(this, 10.0f), Ui.dp(this, 4.0f));
        linearLayout.addView(this.chips);
        LinearLayout linearLayout9 = new LinearLayout(this);
        this.list = linearLayout9;
        linearLayout9.setOrientation(1);
        this.list.setPadding(Ui.dp(this, 14.0f), Ui.dp(this, 4.0f), Ui.dp(this, 14.0f), Ui.dp(this, 24.0f));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(this.list);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        setContentView(linearLayout);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$0$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m16lambda$onCreate$0$comschedulewidgetMainActivity(View view) {
        addWidget();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$1$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m17lambda$onCreate$1$comschedulewidgetMainActivity(View view) {
        int mode = (Ui.mode(this) + 1) % 3;
        Ui.setMode(this, mode);
        Toast.makeText(this, "Тема: " + (mode == 0 ? "как в системе" : mode == 1 ? "светлая" : "тёмная"), 0).show();
        recreate();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$2$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m18lambda$onCreate$2$comschedulewidgetMainActivity(View view) {
        this.tab = 0;
        render();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$onCreate$3$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m19lambda$onCreate$3$comschedulewidgetMainActivity(View view) {
        this.tab = 1;
        render();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        render();
        this.handler.post(this.tick);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        this.handler.removeCallbacks(this.tick);
        stopPulse();
    }

    void stopPulse() {
        ObjectAnimator objectAnimator = this.pulse;
        if (objectAnimator != null) {
            objectAnimator.cancel();
            this.pulse = null;
        }
    }

    void addWidget() {
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(this);
        if (appWidgetManager.isRequestPinAppWidgetSupported()) {
            appWidgetManager.requestPinAppWidget(new ComponentName(this, (Class<?>) ScheduleWidget.class), null, null);
        } else {
            Toast.makeText(this, "Удерживайте пустое место на рабочем столе → Виджеты → Расписание уроков", 1).show();
        }
    }

    static String fmt(long j) {
        long j2 = j / 3600;
        long j3 = (j % 3600) / 60;
        long j4 = j % 60;
        if (j2 >= 24) {
            return (j2 / 24) + " д " + (j2 % 24) + " ч";
        }
        return j2 > 0 ? String.format("%d:%02d:%02d", Long.valueOf(j2), Long.valueOf(j3), Long.valueOf(j4)) : String.format("%02d:%02d", Long.valueOf(j3), Long.valueOf(j4));
    }

    void updateHeader() {
        long currentTimeMillis = System.currentTimeMillis();
        Schedule.State compute = Schedule.compute(this, currentTimeMillis);
        this.hLabel.setText(compute.label);
        this.hMain.setText(compute.main);
        this.hSub.setText(compute.sub);
        this.hCap.setText(compute.cap);
        this.hTimer.setText(compute.empty ? "" : fmt(Math.max(0L, ((compute.target - currentTimeMillis) + 999) / 1000)));
        if (compute.lunch != this.lastLunch) {
            this.lastLunch = compute.lunch;
            this.head.setBackgroundResource(compute.lunch ? R.drawable.bg_fire_head : R.drawable.bg_head);
            this.hMain.setTextSize(compute.lunch ? 38.0f : 20.0f);
            ObjectAnimator objectAnimator = this.headPulse;
            if (objectAnimator != null) {
                objectAnimator.cancel();
                this.headPulse = null;
                this.hMain.setScaleX(1.0f);
                this.hMain.setScaleY(1.0f);
            }
            if (compute.lunch) {
                this.hMain.setPivotX(0.0f);
                ObjectAnimator ofPropertyValuesHolder = ObjectAnimator.ofPropertyValuesHolder(this.hMain, PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.08f), PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.08f));
                this.headPulse = ofPropertyValuesHolder;
                ofPropertyValuesHolder.setDuration(450L);
                this.headPulse.setRepeatCount(-1);
                this.headPulse.setRepeatMode(2);
                this.headPulse.start();
            }
        }
        if (this.pvBox != null) {
            WStyle wStyle = WStyle.get(this);
            String str = compute.label + "|" + compute.main + "|" + compute.sub + "|" + compute.cap + "|" + wStyle.c1 + "," + wStyle.c2 + "," + wStyle.alpha + "," + wStyle.scale;
            if (!str.equals(this.pvSig)) {
                this.pvSig = str;
                RemoteViews build = ScheduleWidget.build(this, 0, currentTimeMillis, compute);
                View view = this.pvView;
                if (view == null) {
                    View apply = build.apply(this, this.pvBox);
                    this.pvView = apply;
                    this.pvBox.addView(apply, new FrameLayout.LayoutParams(-1, -1));
                } else {
                    build.reapply(this, view);
                }
            }
        }
        this.hBar.setVisibility(compute.progress >= 0 ? 0 : 4);
        this.hBar.setProgress(Math.max(0, compute.progress));
    }

    void render() {
        stopPulse();
        this.tabSched.setBackground(Ui.round(this, this.tab == 0 ? Ui.ACCENT : Ui.CARD, 18.0f));
        this.tabSched.setTextColor(this.tab == 0 ? -1 : Ui.MUTED);
        this.tabSet.setBackground(Ui.round(this, this.tab == 1 ? Ui.ACCENT : Ui.CARD, 18.0f));
        this.tabSet.setTextColor(this.tab != 1 ? Ui.MUTED : -1);
        this.chips.setVisibility(this.tab == 0 ? 0 : 8);
        this.list.removeAllViews();
        this.pvBox = null;
        this.pvView = null;
        this.pvSig = "";
        if (this.tab == 0) {
            renderDay();
        } else {
            renderSettings();
        }
        updateHeader();
    }

    void buildChips() {
        int dowOf = Schedule.dowOf(Calendar.getInstance());
        this.chips.removeAllViews();
        final int i = 0;
        while (i < 6) {
            boolean z = true;
            boolean z2 = i == this.sel;
            LinearLayout linearLayout = new LinearLayout(this);
            linearLayout.setOrientation(1);
            linearLayout.setGravity(17);
            linearLayout.setPadding(0, Ui.dp(this, 8.0f), 0, Ui.dp(this, 8.0f));
            linearLayout.setBackground(Ui.round(this, z2 ? Ui.ACCENT : Ui.CARD, 14.0f));
            TextView text = Ui.text(this, Schedule.DAY_SHORT[i], 13.0f, z2 ? -1 : Ui.TEXT, true);
            String str = "" + Schedule.nextDate(i).get(5);
            int i2 = z2 ? -855638017 : Ui.MUTED;
            if (i != dowOf) {
                z = false;
            }
            TextView text2 = Ui.text(this, str, 11.0f, i2, z);
            text.setGravity(17);
            text2.setGravity(17);
            linearLayout.addView(text);
            linearLayout.addView(text2);
            linearLayout.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda23
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m8lambda$buildChips$4$comschedulewidgetMainActivity(i, view);
                }
            });
            this.chips.addView(linearLayout, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 3.0f, 0.0f, 3.0f, 0.0f));
            i++;
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$buildChips$4$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m8lambda$buildChips$4$comschedulewidgetMainActivity(int i, View view) {
        this.sel = i;
        render();
    }

    /* JADX WARN: Removed duplicated region for block: B:37:0x0190  */
    /* JADX WARN: Removed duplicated region for block: B:49:0x01c7 A[ADDED_TO_REGION] */
    /* JADX WARN: Removed duplicated region for block: B:52:0x022f  */
    /* JADX WARN: Removed duplicated region for block: B:55:0x0262  */
    /* JADX WARN: Removed duplicated region for block: B:58:0x028a  */
    /* JADX WARN: Removed duplicated region for block: B:61:0x02a3  */
    /* JADX WARN: Removed duplicated region for block: B:64:0x02b6  */
    /* JADX WARN: Removed duplicated region for block: B:67:0x02f6  */
    /* JADX WARN: Removed duplicated region for block: B:70:0x0308  */
    /* JADX WARN: Removed duplicated region for block: B:73:0x032d  */
    /* JADX WARN: Removed duplicated region for block: B:76:0x0359  */
    /* JADX WARN: Removed duplicated region for block: B:79:0x0364  */
    /* JADX WARN: Removed duplicated region for block: B:81:0x0330  */
    /* JADX WARN: Removed duplicated region for block: B:82:0x030d  */
    /* JADX WARN: Removed duplicated region for block: B:83:0x0301  */
    /* JADX WARN: Removed duplicated region for block: B:84:0x02ba  */
    /* JADX WARN: Removed duplicated region for block: B:85:0x02a5  */
    /* JADX WARN: Removed duplicated region for block: B:86:0x028d  */
    /* JADX WARN: Removed duplicated region for block: B:87:0x0265  */
    /* JADX WARN: Removed duplicated region for block: B:89:0x01eb  */
    /* JADX WARN: Removed duplicated region for block: B:94:0x0228  */
    /* JADX WARN: Removed duplicated region for block: B:96:0x01ba  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    void renderDay() {
        /*
            Method dump skipped, instructions count: 1048
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.schedulewidget.MainActivity.renderDay():void");
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$renderDay$5$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m20lambda$renderDay$5$comschedulewidgetMainActivity(View view) {
        specialDay();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ int lambda$renderDay$6(int[][] iArr, Integer num, Integer num2) {
        return iArr[num.intValue()][0] != iArr[num2.intValue()][0] ? Integer.compare(iArr[num.intValue()][0], iArr[num2.intValue()][0]) : Integer.compare(num.intValue(), num2.intValue());
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$renderDay$7$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m21lambda$renderDay$7$comschedulewidgetMainActivity(int i, View view) {
        editLesson(this.sel, i);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$renderDay$8$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m22lambda$renderDay$8$comschedulewidgetMainActivity(View view) {
        editLesson(this.sel, -1);
    }

    void addLunchBanner(int i, int i2, boolean z) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        linearLayout.setBackgroundResource(R.drawable.bg_fire);
        linearLayout.setPadding(Ui.dp(this, 12.0f), Ui.dp(this, 16.0f), Ui.dp(this, 12.0f), Ui.dp(this, 16.0f));
        linearLayout.setElevation(Ui.dp(this, 4.0f));
        TextView text = Ui.text(this, "🍽 ОБЕД!!! 🍽", 34.0f, -1, true);
        text.setGravity(17);
        text.setShadowLayer(8.0f, 0.0f, 3.0f, -2013265920);
        TextView text2 = Ui.text(this, (z ? "СЕЙЧАС! " : "") + Schedule.hm(i) + " – " + Schedule.hm(i2) + " · " + (i2 - i) + " МИНУТ ПРАЗДНИКА", 13.0f, -1, true);
        text2.setGravity(17);
        linearLayout.addView(text);
        linearLayout.addView(text2);
        this.list.addView(linearLayout, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 2.0f, 0.0f, 10.0f));
        if (z) {
            ObjectAnimator ofPropertyValuesHolder = ObjectAnimator.ofPropertyValuesHolder(linearLayout, PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.04f), PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.06f));
            this.pulse = ofPropertyValuesHolder;
            ofPropertyValuesHolder.setDuration(500L);
            this.pulse.setRepeatCount(-1);
            this.pulse.setRepeatMode(2);
            this.pulse.start();
        }
    }

    void renderSettings() {
        addPreview();
        addNotifySettings();
        addTools();
    }

    void addSection(String str) {
        this.list.addView(Ui.text(this, str, 14.0f, Ui.MUTED, true), Ui.margins(this, Ui.lp(-2, -2), 6.0f, 14.0f, 0.0f, 8.0f));
    }

    LinearLayout card() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 14.0f), Ui.dp(this, 12.0f), Ui.dp(this, 14.0f), Ui.dp(this, 12.0f));
        linearLayout.setBackground(Ui.round(this, Ui.CARD, 16.0f));
        return linearLayout;
    }

    void addPreview() {
        String str;
        int i;
        int i2;
        addSection("Виджет 3×1 — так он выглядит");
        FrameLayout frameLayout = new FrameLayout(this);
        this.pvBox = frameLayout;
        this.list.addView(frameLayout, Ui.margins(this, Ui.lp(-1, Ui.dp(this, 78.0f)), 0.0f, 0.0f, 0.0f, 10.0f));
        WStyle wStyle = WStyle.get(this);
        LinearLayout linearLayout = new LinearLayout(this);
        final int i3 = 0;
        while (i3 < WStyle.NAMES.length) {
            boolean z = wStyle.theme == i3;
            if (z) {
                str = "✓";
            } else {
                str = i3 == 5 ? "🎨" : "";
            }
            TextView text = Ui.text(this, str, 16.0f, -1, true);
            text.setGravity(17);
            if (i3 != 5) {
                i = WStyle.PRESETS[i3][0];
            } else {
                i = wStyle.theme == 5 ? wStyle.c1 : WStyle.sp(this).getInt("c1", -10061944);
            }
            if (i3 == 5) {
                i2 = wStyle.theme == 5 ? wStyle.c2 : WStyle.sp(this).getInt("c2", -13417387);
            } else {
                i2 = WStyle.PRESETS[i3][1];
            }
            GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{i, i2});
            gradientDrawable.setCornerRadius(Ui.dp(this, 12.0f));
            text.setBackground(gradientDrawable);
            text.setAlpha(z ? 1.0f : 0.6f);
            text.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda17
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.m5lambda$addPreview$9$comschedulewidgetMainActivity(i3, view);
                }
            });
            linearLayout.addView(text, Ui.margins(this, new LinearLayout.LayoutParams(0, Ui.dp(this, 40.0f), 1.0f), 0.0f, 0.0f, 6.0f, 0.0f));
            i3++;
        }
        this.list.addView(linearLayout, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 0.0f, 0.0f, 6.0f));
        slider("Прозрачность фона", 30, 100, wStyle.alpha, "%", new IntConsumer() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda18
            @Override // java.util.function.IntConsumer
            public final void accept(int i4) {
                MainActivity.this.m3lambda$addPreview$10$comschedulewidgetMainActivity(i4);
            }
        });
        slider("Размер текста", 80, 130, wStyle.scale, "%", new IntConsumer() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda19
            @Override // java.util.function.IntConsumer
            public final void accept(int i4) {
                MainActivity.this.m4lambda$addPreview$11$comschedulewidgetMainActivity(i4);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addPreview$9$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m5lambda$addPreview$9$comschedulewidgetMainActivity(int i, View view) {
        if (i == 5) {
            customColors();
            return;
        }
        WStyle.putTheme(this, i);
        ScheduleWidget.updateAll(this);
        render();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addPreview$10$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m3lambda$addPreview$10$comschedulewidgetMainActivity(int i) {
        WStyle.putAlpha(this, i);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addPreview$11$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m4lambda$addPreview$11$comschedulewidgetMainActivity(int i) {
        WStyle.putScale(this, i);
    }

    void slider(final String str, final int i, int i2, int i3, final String str2, final IntConsumer intConsumer) {
        final TextView text = Ui.text(this, str + " · " + i3 + str2, 13.0f, Ui.MUTED, true);
        this.list.addView(text, Ui.margins(this, Ui.lp(-2, -2), 6.0f, 6.0f, 0.0f, 0.0f));
        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(i2 - i);
        seekBar.setProgress(i3 - i);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { // from class: com.schedulewidget.MainActivity.2
            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onProgressChanged(SeekBar seekBar2, int i4, boolean z) {
                text.setText(str + " · " + (i4 + i) + str2);
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override // android.widget.SeekBar.OnSeekBarChangeListener
            public void onStopTrackingTouch(SeekBar seekBar2) {
                intConsumer.accept(seekBar2.getProgress() + i);
                ScheduleWidget.updateAll(MainActivity.this);
                MainActivity.this.pvSig = "";
                MainActivity.this.updateHeader();
            }
        });
        this.list.addView(seekBar, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 0.0f, 0.0f, 4.0f));
    }

    void customColors() {
        WStyle wStyle = WStyle.get(this);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 24.0f), Ui.dp(this, 8.0f), Ui.dp(this, 24.0f), 0);
        final EditText editText = new EditText(this);
        final EditText editText2 = new EditText(this);
        editText.setHint("Цвет сверху-слева, например #1E3C72");
        editText2.setHint("Цвет снизу-справа, например #2A5298");
        editText.setText(String.format("#%06X", Integer.valueOf(wStyle.c1 & 16777215)));
        editText2.setText(String.format("#%06X", Integer.valueOf(wStyle.c2 & 16777215)));
        editText.setSingleLine();
        editText2.setSingleLine();
        linearLayout.addView(editText);
        linearLayout.addView(editText2);
        new AlertDialog.Builder(this, Ui.dialogTheme()).setTitle("Свои цвета виджета").setView(linearLayout).setPositiveButton("Применить", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda22
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.m9lambda$customColors$12$comschedulewidgetMainActivity(editText, editText2, dialogInterface, i);
            }
        }).setNegativeButton("Отмена", (DialogInterface.OnClickListener) null).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$customColors$12$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m9lambda$customColors$12$comschedulewidgetMainActivity(EditText editText, EditText editText2, DialogInterface dialogInterface, int i) {
        WStyle.putCustom(this, WStyle.parseHex(editText.getText().toString(), -14795662), WStyle.parseHex(editText2.getText().toString(), -14003560));
        ScheduleWidget.updateAll(this);
        render();
    }

    void addNotifySettings() {
        addSection("Напоминания");
        LinearLayout card = card();
        card.addView(Ui.text(this, "Напомнить перед уроком", 15.0f, Ui.TEXT, true));
        LinearLayout linearLayout = new LinearLayout(this);
        int remindMin = Notifier.remindMin(this);
        int[] iArr = {0, 3, 5, 10};
        int i = 0;
        while (true) {
            int i2 = -1;
            if (i < 4) {
                final int i3 = iArr[i];
                String str = i3 == 0 ? "Выкл" : i3 + " мин";
                int i4 = i3 == remindMin ? Ui.ACCENT : Ui.CARD_RUN;
                if (i3 != remindMin) {
                    i2 = Ui.ACCENT_TEXT;
                }
                TextView pill = Ui.pill(this, str, i4, i2);
                pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda30
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        MainActivity.this.m0lambda$addNotifySettings$13$comschedulewidgetMainActivity(i3, view);
                    }
                });
                linearLayout.addView(pill, Ui.margins(this, Ui.lp(-2, -2), 0.0f, 0.0f, 8.0f, 0.0f));
                i++;
            } else {
                card.addView(linearLayout, Ui.margins(this, Ui.lp(-2, -2), 0.0f, 8.0f, 0.0f, 8.0f));
                Switch r7 = new Switch(this);
                r7.setText("🍽 Объявлять ОБЕД уведомлением");
                r7.setTextColor(Ui.TEXT);
                r7.setChecked(Notifier.lunchOn(this));
                r7.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda31
                    @Override // android.widget.CompoundButton.OnCheckedChangeListener
                    public final void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                        MainActivity.this.m1lambda$addNotifySettings$14$comschedulewidgetMainActivity(compoundButton, z);
                    }
                });
                card.addView(r7, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 4.0f, 0.0f, 8.0f));
                Switch r0 = new Switch(this);
                r0.setText("Не беспокоить на уроках");
                r0.setTextColor(Ui.TEXT);
                r0.setChecked(Notifier.dndOn(this));
                r0.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda32
                    @Override // android.widget.CompoundButton.OnCheckedChangeListener
                    public final void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                        MainActivity.this.m2lambda$addNotifySettings$15$comschedulewidgetMainActivity(compoundButton, z);
                    }
                });
                card.addView(r0);
                card.addView(Ui.text(this, "На время урока включается режим «Только важные», после урока возвращается прежний.", 11.0f, Ui.MUTED, false));
                this.list.addView(card);
                return;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addNotifySettings$13$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m0lambda$addNotifySettings$13$comschedulewidgetMainActivity(int i, View view) {
        Notifier.ui(this).edit().putInt("remind", i).apply();
        askNotifyPermission();
        ScheduleWidget.updateAll(this);
        render();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addNotifySettings$14$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m1lambda$addNotifySettings$14$comschedulewidgetMainActivity(CompoundButton compoundButton, boolean z) {
        Notifier.ui(this).edit().putBoolean("lunch_on", z).apply();
        if (z) {
            askNotifyPermission();
        }
        ScheduleWidget.updateAll(this);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addNotifySettings$15$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m2lambda$addNotifySettings$15$comschedulewidgetMainActivity(CompoundButton compoundButton, boolean z) {
        Notifier.ui(this).edit().putBoolean("dnd", z).apply();
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        if (z && !notificationManager.isNotificationPolicyAccessGranted()) {
            Toast.makeText(this, "Найдите в списке «Перемена» и разрешите доступ, затем вернитесь", 1).show();
            startActivity(new Intent("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS"));
        }
        ScheduleWidget.updateAll(this);
    }

    void askNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    void addTools() {
        addSection("Расписание");
        LinearLayout card = card();
        TextView pill = Ui.pill(this, "🔔 Звонки: длительность всех уроков", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda20
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m6lambda$addTools$16$comschedulewidgetMainActivity(view);
            }
        });
        card.addView(pill, Ui.lp(-1, -2));
        TextView pill2 = Ui.pill(this, "🏖 Выходные и каникулы", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda21
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m7lambda$addTools$17$comschedulewidgetMainActivity(view);
            }
        });
        card.addView(pill2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 8.0f, 0.0f, 0.0f));
        card.addView(Ui.text(this, "Время конкретного урока меняется на вкладке «Расписание»: нажмите на урок и задайте начало и конец.", 11.0f, Ui.MUTED, false), Ui.margins(this, Ui.lp(-2, -2), 0.0f, 10.0f, 0.0f, 0.0f));
        this.list.addView(card);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addTools$16$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m6lambda$addTools$16$comschedulewidgetMainActivity(View view) {
        startActivity(new Intent(this, (Class<?>) TimesActivity.class).putExtra("dow", this.sel));
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$addTools$17$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m7lambda$addTools$17$comschedulewidgetMainActivity(View view) {
        vacationList();
    }

    void specialDay() {
        final Calendar nextDate = Schedule.nextDate(this.sel);
        String dateLabel = Schedule.dateLabel(nextDate);
        new AlertDialog.Builder(this, Ui.dialogTheme()).setTitle(Schedule.DAY_FULL[this.sel] + ", " + dateLabel).setItems(new String[]{"Сокращённый день (" + dateLabel + ")", "Выходной или каникулы (период)…", "Мои выходные и каникулы…", "Сбросить все замены на " + dateLabel}, new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda33
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.m24lambda$specialDay$18$comschedulewidgetMainActivity(nextDate, dialogInterface, i);
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$specialDay$18$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m24lambda$specialDay$18$comschedulewidgetMainActivity(Calendar calendar, DialogInterface dialogInterface, int i) {
        if (i != 0) {
            if (i != 1) {
                if (i != 2) {
                    Schedule.clearDay(this, calendar);
                    changed();
                    return;
                } else {
                    vacationList();
                    return;
                }
            }
            vacationDialog(calendar);
            return;
        }
        shortDay(calendar);
    }

    void shortDay(final Calendar calendar) {
        final List<Schedule.Lesson> forDate = Schedule.forDate(this, calendar);
        if (forDate.isEmpty()) {
            Toast.makeText(this, "В этот день нет уроков", 0).show();
            return;
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 24.0f), Ui.dp(this, 8.0f), Ui.dp(this, 24.0f), 0);
        final EditText num = num("Сколько уроков оставить (из " + forDate.size() + ")", "" + forDate.size());
        final EditText num2 = num("Длительность урока, мин", "30");
        final EditText num3 = num("Перемена, мин", "10");
        linearLayout.addView(num);
        linearLayout.addView(num2);
        linearLayout.addView(num3);
        new AlertDialog.Builder(this, Ui.dialogTheme()).setTitle("Сокращённый день · " + Schedule.dateLabel(calendar)).setMessage("Только на эту дату. Начало — как у первого урока, лишние уроки отменятся.").setView(linearLayout).setPositiveButton("Применить", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda8
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.m23lambda$shortDay$19$comschedulewidgetMainActivity(forDate, num, num2, num3, calendar, dialogInterface, i);
            }
        }).setNegativeButton("Отмена", (DialogInterface.OnClickListener) null).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$shortDay$19$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m23lambda$shortDay$19$comschedulewidgetMainActivity(List list, EditText editText, EditText editText2, EditText editText3, Calendar calendar, DialogInterface dialogInterface, int i) {
        try {
            int max = Math.max(1, Math.min(list.size(), Integer.parseInt(editText.getText().toString().trim())));
            int parseInt = Integer.parseInt(editText2.getText().toString().trim());
            int parseInt2 = Integer.parseInt(editText3.getText().toString().trim());
            if (parseInt < 5 || parseInt > 120 || parseInt2 < 0) {
                throw new Exception();
            }
            int[][] timesFor = Schedule.timesFor(this, calendar);
            int i2 = ((Schedule.Lesson) list.get(0)).start;
            for (int i3 = 0; i3 < list.size(); i3++) {
                Schedule.Lesson lesson = (Schedule.Lesson) list.get(i3);
                if (i3 < max) {
                    timesFor[lesson.num][0] = i2;
                    timesFor[lesson.num][1] = i2 + parseInt;
                    i2 += parseInt + parseInt2;
                } else {
                    Schedule.setOverride(this, calendar, lesson.num, "");
                }
            }
            Schedule.setTimesOverride(this, calendar, timesFor);
            changed();
        } catch (Exception e) {
            Toast.makeText(this, "Проверьте числа", 0).show();
        }
    }

    EditText num(String str, String str2) {
        EditText editText = new EditText(this);
        editText.setHint(str);
        editText.setText(str2);
        editText.setSingleLine();
        editText.setInputType(2);
        return editText;
    }

    void vacationDialog(Calendar calendar) {
        final Calendar[] calendarArr = {(Calendar) calendar.clone(), (Calendar) calendar.clone()};
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 24.0f), Ui.dp(this, 8.0f), Ui.dp(this, 24.0f), 0);
        final EditText editText = new EditText(this);
        editText.setHint("Название (Каникулы, Выходной…)");
        editText.setText("Каникулы");
        editText.setSingleLine();
        linearLayout.addView(editText);
        final TextView pill = Ui.pill(this, "", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        final TextView pill2 = Ui.pill(this, "", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        final Runnable runnable = new Runnable() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda26
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$vacationDialog$20(pill, calendarArr, pill2);
            }
        };
        runnable.run();
        pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda27
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m25lambda$vacationDialog$22$comschedulewidgetMainActivity(calendarArr, runnable, view);
            }
        });
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda28
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m26lambda$vacationDialog$24$comschedulewidgetMainActivity(calendarArr, runnable, view);
            }
        });
        linearLayout.addView(pill, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 12.0f, 0.0f, 0.0f));
        linearLayout.addView(pill2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 8.0f, 0.0f, 0.0f));
        new AlertDialog.Builder(this, Ui.dialogTheme()).setTitle("Дни без уроков").setView(linearLayout).setPositiveButton("Сохранить", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda29
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.m27lambda$vacationDialog$25$comschedulewidgetMainActivity(calendarArr, editText, dialogInterface, i);
            }
        }).setNegativeButton("Отмена", (DialogInterface.OnClickListener) null).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$vacationDialog$20(TextView textView, Calendar[] calendarArr, TextView textView2) {
        textView.setText("С: " + Schedule.dateLabel(calendarArr[0]));
        textView2.setText("По: " + Schedule.dateLabel(calendarArr[1]));
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$vacationDialog$22$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m25lambda$vacationDialog$22$comschedulewidgetMainActivity(final Calendar[] calendarArr, final Runnable runnable, View view) {
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda35
            @Override // android.app.DatePickerDialog.OnDateSetListener
            public final void onDateSet(DatePicker datePicker, int i, int i2, int i3) {
                MainActivity.lambda$vacationDialog$21(calendarArr, runnable, datePicker, i, i2, i3);
            }
        }, calendarArr[0].get(1), calendarArr[0].get(2), calendarArr[0].get(5)).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$vacationDialog$21(Calendar[] calendarArr, Runnable runnable, DatePicker datePicker, int i, int i2, int i3) {
        calendarArr[0].set(i, i2, i3);
        if (calendarArr[1].before(calendarArr[0])) {
            calendarArr[1] = (Calendar) calendarArr[0].clone();
        }
        runnable.run();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$vacationDialog$24$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m26lambda$vacationDialog$24$comschedulewidgetMainActivity(final Calendar[] calendarArr, final Runnable runnable, View view) {
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda36
            @Override // android.app.DatePickerDialog.OnDateSetListener
            public final void onDateSet(DatePicker datePicker, int i, int i2, int i3) {
                MainActivity.lambda$vacationDialog$23(calendarArr, runnable, datePicker, i, i2, i3);
            }
        }, calendarArr[1].get(1), calendarArr[1].get(2), calendarArr[1].get(5)).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$vacationDialog$23(Calendar[] calendarArr, Runnable runnable, DatePicker datePicker, int i, int i2, int i3) {
        calendarArr[1].set(i, i2, i3);
        runnable.run();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$vacationDialog$25$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m27lambda$vacationDialog$25$comschedulewidgetMainActivity(Calendar[] calendarArr, EditText editText, DialogInterface dialogInterface, int i) {
        Schedule.addVacation(this, calendarArr[0], calendarArr[1], editText.getText().toString().trim());
        changed();
    }

    void vacationList() {
        List<Schedule.Vac> vacations = Schedule.vacations(this);
        AlertDialog.Builder negativeButton = new AlertDialog.Builder(this, Ui.dialogTheme()).setPositiveButton("＋ Добавить", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda24
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.m28lambda$vacationList$26$comschedulewidgetMainActivity(dialogInterface, i);
            }
        }).setNegativeButton("Закрыть", (DialogInterface.OnClickListener) null);
        if (vacations.isEmpty()) {
            negativeButton.setTitle("Выходные и каникулы").setMessage("Пока ничего нет.");
        } else {
            int size = vacations.size();
            String[] strArr = new String[size];
            for (int i = 0; i < size; i++) {
                Schedule.Vac vac = vacations.get(i);
                strArr[i] = vac.name + " · " + Schedule.dkeyLabel(vac.start) + (vac.end != vac.start ? " – " + Schedule.dkeyLabel(vac.end) : "");
            }
            negativeButton.setTitle("Нажмите, чтобы удалить").setItems(strArr, new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda25
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    MainActivity.this.m29lambda$vacationList$27$comschedulewidgetMainActivity(dialogInterface, i2);
                }
            });
        }
        negativeButton.show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$vacationList$26$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m28lambda$vacationList$26$comschedulewidgetMainActivity(DialogInterface dialogInterface, int i) {
        vacationDialog(Calendar.getInstance());
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$vacationList$27$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m29lambda$vacationList$27$comschedulewidgetMainActivity(DialogInterface dialogInterface, int i) {
        Schedule.removeVacation(this, i);
        changed();
    }

    void editLesson(final int i, int i2) {
        int i3;
        int i4;
        final Calendar nextDate = Schedule.nextDate(i);
        int[][] timesFor = Schedule.timesFor(this, nextDate);
        if (i2 >= 0) {
            i3 = i2;
        } else {
            int i5 = 0;
            while (true) {
                if (i5 >= 8) {
                    i5 = i2;
                    break;
                } else if (Schedule.effective(this, nextDate, i5).isEmpty() && !Schedule.hasOverride(this, nextDate, i5)) {
                    break;
                } else {
                    i5++;
                }
            }
            if (i5 < 0) {
                Toast.makeText(this, "Больше 8 уроков в день не помещается", 0).show();
                return;
            }
            i3 = i5;
        }
        boolean z = i2 < 0;
        final String baseName = Schedule.baseName(this, i, i3);
        String effective = Schedule.effective(this, nextDate, i3);
        final boolean hasOverride = Schedule.hasOverride(this, nextDate, i3);
        String dateLabel = Schedule.dateLabel(nextDate);
        int[] iArr = timesFor[i3];
        final int[] iArr2 = {iArr[0], iArr[1]};
        if (z) {
            int i6 = 0;
            int i7 = -1;
            for (int i8 = 8; i6 < i8; i8 = 8) {
                if (!Schedule.effective(this, nextDate, i6).isEmpty()) {
                    i7 = Math.max(i7, timesFor[i6][1]);
                }
                i6++;
            }
            if (i7 >= 0 && (i4 = i7 + 10) < 1380) {
                iArr2[0] = i4;
                iArr2[1] = i4 + 40;
            }
        }
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        String[][] base = Schedule.base(this);
        int length = base.length;
        int i9 = 0;
        while (i9 < length) {
            String[] strArr = base[i9];
            int length2 = strArr.length;
            String[][] strArr2 = base;
            int i10 = 0;
            while (i10 < length2) {
                int i11 = length2;
                String str = strArr[i10];
                if (!str.isEmpty()) {
                    linkedHashSet.add(str);
                }
                i10++;
                length2 = i11;
            }
            i9++;
            base = strArr2;
        }
        String[] strArr3 = {"Математика", "Русский язык", "Литература", "Английский язык", "История", "Физкультура", "Биология", "География", "Физика", "Химия", "Информатика", "Обществознание", "Труд", "ИЗО", "Музыка", "РОВ", "Классный час"};
        for (int i12 = 0; i12 < 17; i12++) {
            linkedHashSet.add(strArr3[i12]);
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(Ui.dp(this, 24.0f), Ui.dp(this, 8.0f), Ui.dp(this, 24.0f), 0);
        final AutoCompleteTextView autoCompleteTextView = new AutoCompleteTextView(this);
        autoCompleteTextView.setHint("Название урока");
        autoCompleteTextView.setText(effective);
        autoCompleteTextView.setSingleLine();
        autoCompleteTextView.setInputType(16385);
        autoCompleteTextView.setThreshold(1);
        autoCompleteTextView.setAdapter(new ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, new ArrayList(linkedHashSet)));
        autoCompleteTextView.setSelection(autoCompleteTextView.getText().length());
        linearLayout.addView(autoCompleteTextView);
        final EditText editText = new EditText(this);
        editText.setHint("Кабинет (для этого предмета)");
        editText.setSingleLine();
        editText.setText(Schedule.room(this, effective));
        linearLayout.addView(editText);
        autoCompleteTextView.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda10
            @Override // android.widget.AdapterView.OnItemClickListener
            public final void onItemClick(AdapterView adapterView, View view, int i13, long j) {
                MainActivity.this.m10lambda$editLesson$28$comschedulewidgetMainActivity(editText, autoCompleteTextView, adapterView, view, i13, j);
            }
        });
        final TextView pill = Ui.pill(this, "", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        final TextView pill2 = Ui.pill(this, "", Ui.CARD_RUN, Ui.ACCENT_TEXT);
        final Runnable runnable = new Runnable() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda11
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.lambda$editLesson$29(pill, iArr2, pill2);
            }
        };
        runnable.run();
        pill.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda12
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m11lambda$editLesson$31$comschedulewidgetMainActivity(iArr2, runnable, view);
            }
        });
        pill2.setOnClickListener(new View.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda13
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.m12lambda$editLesson$33$comschedulewidgetMainActivity(iArr2, runnable, view);
            }
        });
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.addView(pill, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 0.0f, 0.0f, 4.0f, 0.0f));
        linearLayout2.addView(pill2, Ui.margins(this, new LinearLayout.LayoutParams(0, -2, 1.0f), 4.0f, 0.0f, 0.0f, 0.0f));
        final int i13 = i3;
        linearLayout.addView(linearLayout2, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 12.0f, 0.0f, 0.0f));
        RadioGroup radioGroup = new RadioGroup(this);
        RadioButton radioButton = new RadioButton(this);
        radioButton.setText("Навсегда (каждый " + Schedule.DAY_ACC[i] + ")");
        final RadioButton radioButton2 = new RadioButton(this);
        radioButton2.setText("Только " + dateLabel + " (на один день)");
        radioButton.setId(View.generateViewId());
        radioButton2.setId(View.generateViewId());
        radioGroup.addView(radioButton);
        radioGroup.addView(radioButton2);
        radioGroup.check(hasOverride ? radioButton2.getId() : radioButton.getId());
        linearLayout.addView(radioGroup, Ui.margins(this, Ui.lp(-1, -2), 0.0f, 10.0f, 0.0f, 0.0f));
        final boolean z2 = z;
        AlertDialog.Builder positiveButton = new AlertDialog.Builder(this, Ui.dialogTheme()).setTitle(z ? "Новый урок · " + Schedule.DAY_FULL[i] : "Изменить урок").setView(linearLayout).setPositiveButton("Сохранить", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda14
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i14) {
                MainActivity.this.m13lambda$editLesson$34$comschedulewidgetMainActivity(autoCompleteTextView, z2, iArr2, editText, radioButton2, baseName, nextDate, i13, i, dialogInterface, i14);
            }
        });
        if (!effective.isEmpty()) {
            positiveButton.setNeutralButton("Убрать урок", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda15
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i14) {
                    MainActivity.this.m14lambda$editLesson$35$comschedulewidgetMainActivity(radioButton2, nextDate, i13, i, dialogInterface, i14);
                }
            });
        }
        positiveButton.setNegativeButton(hasOverride ? "Как в расписании" : "Отмена", new DialogInterface.OnClickListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda16
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i14) {
                MainActivity.this.m15lambda$editLesson$36$comschedulewidgetMainActivity(hasOverride, nextDate, i13, dialogInterface, i14);
            }
        });
        positiveButton.show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$28$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m10lambda$editLesson$28$comschedulewidgetMainActivity(EditText editText, AutoCompleteTextView autoCompleteTextView, AdapterView adapterView, View view, int i, long j) {
        editText.setText(Schedule.room(this, autoCompleteTextView.getText().toString()));
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$editLesson$29(TextView textView, int[] iArr, TextView textView2) {
        textView.setText("Начало  " + Schedule.hm(iArr[0]));
        textView2.setText("Конец  " + Schedule.hm(iArr[1]));
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$31$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m11lambda$editLesson$31$comschedulewidgetMainActivity(final int[] iArr, final Runnable runnable, View view) {
        TimePickerDialog.OnTimeSetListener onTimeSetListener = new TimePickerDialog.OnTimeSetListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda9
            @Override // android.app.TimePickerDialog.OnTimeSetListener
            public final void onTimeSet(TimePicker timePicker, int i, int i2) {
                MainActivity.lambda$editLesson$30(iArr, runnable, timePicker, i, i2);
            }
        };
        int i = iArr[0];
        new TimePickerDialog(this, onTimeSetListener, i / 60, i % 60, true).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$editLesson$30(int[] iArr, Runnable runnable, TimePicker timePicker, int i, int i2) {
        int max = Math.max(5, iArr[1] - iArr[0]);
        int i3 = (i * 60) + i2;
        iArr[0] = i3;
        iArr[1] = Math.min(1439, i3 + max);
        runnable.run();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$33$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m12lambda$editLesson$33$comschedulewidgetMainActivity(final int[] iArr, final Runnable runnable, View view) {
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() { // from class: com.schedulewidget.MainActivity$$ExternalSyntheticLambda34
            @Override // android.app.TimePickerDialog.OnTimeSetListener
            public final void onTimeSet(TimePicker timePicker, int i, int i2) {
                MainActivity.lambda$editLesson$32(iArr, runnable, timePicker, i, i2);
            }
        }, Math.min(23, iArr[1] / 60), iArr[1] % 60, true).show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$editLesson$32(int[] iArr, Runnable runnable, TimePicker timePicker, int i, int i2) {
        iArr[1] = (i * 60) + i2;
        runnable.run();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$34$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m13lambda$editLesson$34$comschedulewidgetMainActivity(AutoCompleteTextView autoCompleteTextView, boolean z, int[] iArr, EditText editText, RadioButton radioButton, String str, Calendar calendar, int i, int i2, DialogInterface dialogInterface, int i3) {
        String trim = autoCompleteTextView.getText().toString().trim();
        if (trim.isEmpty() && z) {
            Toast.makeText(this, "Введите название урока", 0).show();
            return;
        }
        if (iArr[1] <= iArr[0]) {
            Toast.makeText(this, "Конец должен быть позже начала", 0).show();
            return;
        }
        Schedule.setRoom(this, trim, editText.getText().toString().trim());
        if (radioButton.isChecked()) {
            if (trim.equals(str)) {
                Schedule.clearOverride(this, calendar, i);
            } else {
                Schedule.setOverride(this, calendar, i, trim);
            }
            int[][] timesFor = Schedule.timesFor(this, calendar);
            int[] iArr2 = timesFor[i];
            int i4 = iArr2[0];
            int i5 = iArr[0];
            if (i4 != i5 || iArr2[1] != iArr[1]) {
                iArr2[0] = i5;
                iArr2[1] = iArr[1];
                Schedule.setTimesOverride(this, calendar, timesFor);
            }
        } else {
            Schedule.setBase(this, i2, i, trim);
            Schedule.clearOverride(this, calendar, i);
            Schedule.setDayTime(this, i2, i, iArr[0], iArr[1]);
        }
        changed();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$35$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m14lambda$editLesson$35$comschedulewidgetMainActivity(RadioButton radioButton, Calendar calendar, int i, int i2, DialogInterface dialogInterface, int i3) {
        if (radioButton.isChecked()) {
            Schedule.setOverride(this, calendar, i, "");
        } else {
            Schedule.setBase(this, i2, i, "");
            Schedule.clearOverride(this, calendar, i);
        }
        changed();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: lambda$editLesson$36$com-schedulewidget-MainActivity, reason: not valid java name */
    public /* synthetic */ void m15lambda$editLesson$36$comschedulewidgetMainActivity(boolean z, Calendar calendar, int i, DialogInterface dialogInterface, int i2) {
        if (z) {
            Schedule.clearOverride(this, calendar, i);
            changed();
        }
    }

    void changed() {
        ScheduleWidget.updateAll(this);
        render();
    }
}
