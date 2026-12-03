package com.deviceinfo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Живой график: точечная сетка, подписи верхней и нижней границы, линия с заливкой. */
public class ChartView extends View {
    private final Theme th;
    private final float d;
    private double[] values = new double[0];
    private double lo = 0, hi = 1;
    private String loLabel = "", hiLabel = "";
    private int color;
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG),
            fill = new Paint(Paint.ANTI_ALIAS_FLAG), pill = new Paint(Paint.ANTI_ALIAS_FLAG),
            label = new Paint(Paint.ANTI_ALIAS_FLAG), end = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path(), area = new Path();
    private final RectF r = new RectF();

    // Анимация: точки не «телепортируются», а плавно едут на новое место.
    private static final long ANIM_MS = 600;
    private double[] from = new double[0];   // откуда едем (то, что было показано)
    private double fromLo = 0, fromHi = 1;
    private int shift = 0;                   // на сколько точек сдвинулось окно данных
    private float t = 1f;                    // прогресс 0..1
    private ValueAnimator anim;

    public ChartView(Context c, Theme th) {
        super(c);
        this.th = th;
        d = c.getResources().getDisplayMetrics().density;
        color = th.accent;
        dot.setColor(th.grid);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.2f * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        fill.setStyle(Paint.Style.FILL);
        pill.setColor(th.surface2);
        label.setColor(th.text);
        label.setTextSize(11 * d);
        label.setFakeBoldText(true);
        end.setStyle(Paint.Style.FILL);
    }

    public void set(double[] v, double lo, double hi, String loLabel, String hiLabel, int color) {
        double[] nv = v == null ? new double[0] : v;
        // что сейчас на экране — с этого и стартуем (в том числе посреди прошлой анимации)
        double[] shown = shownValues();
        double sLo = curLo(), sHi = curHi();
        this.loLabel = loLabel == null ? "" : loLabel;
        this.hiLabel = hiLabel == null ? "" : hiLabel;
        this.color = color;
        boolean same = java.util.Arrays.equals(nv, values) && lo == this.lo && hi == this.hi;
        if (anim != null) { anim.cancel(); anim = null; }
        this.values = nv;
        this.lo = lo; this.hi = hi;
        if (same || shown.length == 0 || nv.length == 0 || getWidth() == 0 || !isAttachedToWindow()) {
            t = 1f;
            invalidate();
            return;
        }
        from = shown; fromLo = sLo; fromHi = sHi;
        shift = bestShift(shown, nv);
        t = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(ANIM_MS);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(a -> { t = (Float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    /** Окно данных могло сдвинуться влево на 1–3 точки: подбираем сдвиг с лучшим совпадением. */
    private static int bestShift(double[] old, double[] nw) {
        if (nw.length > old.length) return 0; // график растёт слева направо
        int best = 0; double bestErr = Double.MAX_VALUE;
        for (int s = 0; s <= 3; s++) {
            int cnt = Math.min(old.length - s, nw.length);
            if (cnt < 2) break;
            double err = 0;
            for (int i = 0; i < cnt; i++) err += Math.abs(old[i + s] - nw[i]);
            err /= cnt;
            if (err < bestErr - 1e-9) { bestErr = err; best = s; }
        }
        return best;
    }

    private double curLo() { return t >= 1f ? lo : fromLo + (lo - fromLo) * t; }
    private double curHi() { return t >= 1f ? hi : fromHi + (hi - fromHi) * t; }

    /** Значения, нарисованные в текущий момент (с учётом анимации). */
    private double[] shownValues() {
        int n = values.length;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) out[i] = valueAt(i);
        return out;
    }

    private double valueAt(int i) {
        if (t >= 1f || from.length == 0) return values[i];
        int j = i + shift;
        double start = j < from.length ? from[j] : from[from.length - 1];
        return start + (values[i] - start) * t;
    }

    @Override protected void onDetachedFromWindow() {
        if (anim != null) { anim.cancel(); anim = null; }
        t = 1f;
        super.onDetachedFromWindow();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (120 * d));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float top = 12 * d, bottom = h - 12 * d, left = 4 * d, right = w - 4 * d;
        // точечная сетка
        float step = 9 * d;
        for (float y = top; y <= bottom + 0.5f; y += step)
            for (float x = left; x <= right + 0.5f; x += step)
                c.drawCircle(x, y, 1.1f * d, dot);

        int n = values.length;
        if (n == 0) {
            label.setColor(th.muted);
            String msg = "сбор данных…";
            c.drawText(msg, (w - label.measureText(msg)) / 2, (top + bottom) / 2, label);
            label.setColor(th.text);
            return;
        }
        double lo = curLo(), hi = curHi();
        if (n == 1 && hi > lo) {
            float y = (float) (bottom - (Math.max(lo, Math.min(hi, valueAt(0))) - lo) / (hi - lo) * (bottom - top));
            end.setColor(color);
            c.drawCircle(right - 4 * d, y, 3.5f * d, end);
        }
        if (n >= 2 && hi > lo) {
            float gx = left + 52 * d; // место под подписи слева
            float dxNew = (right - gx) / Math.max(1, n - 1);
            float dx = dxNew;
            float offset = 0;
            if (t < 1f && from.length > 0) {
                // растущий график: шаг между точками плавно сжимается; скользящее окно: всё едет влево
                float dxOld = (right - gx) / Math.max(1, from.length - 1);
                dx = dxOld + (dxNew - dxOld) * t;
                if (shift > 0) offset = (1f - t) * shift * dx;
            }
            c.save();
            c.clipRect(gx - 3 * d, 0, right + 6 * d, h);
            path.reset(); area.reset();
            float x0 = 0, y0 = 0, xl = 0, yl = 0;
            float dotX = Float.NaN, dotY = 0; // кружок едет по линии и не вылетает за правый край
            for (int i = 0; i < n; i++) {
                double v = Math.max(lo, Math.min(hi, valueAt(i)));
                float x = gx + i * dx + offset;
                float y = (float) (bottom - (v - lo) / (hi - lo) * (bottom - top));
                if (i == 0) { path.moveTo(x, y); area.moveTo(x, bottom); area.lineTo(x, y); x0 = x; y0 = y; }
                else {
                    // сглаживание: кривая через середины отрезков
                    float mx = (xl + x) / 2, my = (yl + y) / 2;
                    path.quadTo(xl, yl, mx, my);
                    area.quadTo(xl, yl, mx, my);
                }
                if (i > 0 && Float.isNaN(dotX) && x > right) {
                    float k = (right - xl) / (x - xl);
                    dotX = right; dotY = yl + (y - yl) * Math.max(0f, Math.min(1f, k));
                }
                xl = x; yl = y;
            }
            if (Float.isNaN(dotX)) { dotX = xl; dotY = yl; }
            path.lineTo(xl, yl);
            area.lineTo(xl, yl);
            area.lineTo(xl, bottom);
            area.close();
            fill.setShader(new LinearGradient(0, top, 0, bottom, Theme.alpha(color, 110), Theme.alpha(color, 8), Shader.TileMode.CLAMP));
            c.drawPath(area, fill);
            line.setColor(color);
            c.drawPath(path, line);
            end.setColor(color);
            c.drawCircle(dotX, dotY, 3.5f * d, end);
            c.restore();
        }
        drawPill(c, hiLabel, left, top);
        drawPill(c, loLabel, left, bottom);
    }

    private void drawPill(Canvas c, String s, float x, float cy) {
        if (s.isEmpty()) return;
        float tw = label.measureText(s), ph = 18 * d, pw = tw + 12 * d;
        r.set(x, cy - ph / 2, x + pw, cy + ph / 2);
        c.drawRoundRect(r, ph / 2, ph / 2, pill);
        Paint.FontMetrics fm = label.getFontMetrics();
        c.drawText(s, x + 6 * d, cy - (fm.ascent + fm.descent) / 2, label);
    }
}
