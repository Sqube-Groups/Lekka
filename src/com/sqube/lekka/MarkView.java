package com.sqube.lekka;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** One mark: a tick, a half, a cross, a number of days or a holiday. Signs need no reading, and don't depend on colour alone. */
final class MarkView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;
    private Wages.Day mark;
    private boolean on, ring;
    private String number;

    MarkView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        setBackground(Ui.press(Ui.shape(0, Math.round(12 * dp))));
    }

    /** A button of a list: filled when it is the one that counts. */
    MarkView button(Wages.Day mark, boolean on) {
        this.mark = mark;
        this.on = on;
        setSelected(on);
        invalidate();
        return this;
    }

    /** A day of the calendar, with its number. */
    MarkView date(int number, Wages.Day mark, boolean today) {
        this.number = Integer.toString(number);
        this.mark = mark;
        on = mark != null;
        ring = today;
        invalidate();
        return this;
    }

    static int colour(Wages.Day d) {
        return d.holiday ? Look.now.holiday : d.units == 0 ? Look.now.absent : d.units < Wages.FULL ? Look.now.half : Look.now.present;
    }

    @Override protected void onDraw(Canvas canvas) {
        float gap = number == null ? 0 : 1.5f * dp, r = 12 * dp, w = getWidth(), h = getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? colour(mark) : number == null ? Look.now.field : Look.now.card);
        canvas.drawRoundRect(gap, gap, w - gap, h - gap, r, r, paint);
        if (ring) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * dp);
            paint.setColor(Look.now.accent);
            canvas.drawRoundRect(gap + dp, gap + dp, w - gap - dp, h - gap - dp, r, r, paint);
        }
        int sign = on ? Look.now.onMark : Look.now.soft;
        float x = w / 2, y = h / 2;
        if (number != null) {
            words(canvas, number, x, mark == null ? y : h * 0.29f, mark == null ? 15 : 11, sign, 500);
            y = h * 0.64f;
        }
        if (mark == null) return;
        float s = (number == null ? 7.5f : 5.5f) * dp;
        paint.setColor(sign);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((number == null ? 2.6f : 2.2f) * dp);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        path.rewind();
        if (mark.holiday) { // a sun
            canvas.drawCircle(x, y, s * 0.45f, paint);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                path.moveTo(x + (float) Math.cos(a) * s * 0.85f, y + (float) Math.sin(a) * s * 0.85f);
                path.lineTo(x + (float) Math.cos(a) * s * 1.1f, y + (float) Math.sin(a) * s * 1.1f);
            }
        } else if (mark.units == 0) {
            path.moveTo(x - s * 0.8f, y - s * 0.8f);
            path.lineTo(x + s * 0.8f, y + s * 0.8f);
            path.moveTo(x + s * 0.8f, y - s * 0.8f);
            path.lineTo(x - s * 0.8f, y + s * 0.8f);
        } else if (mark.units == Wages.FULL) {
            path.moveTo(x - s, y + s * 0.05f);
            path.lineTo(x - s * 0.3f, y + s * 0.75f);
            path.lineTo(x + s, y - s * 0.7f);
        } else if (mark.units == Wages.HALF) { // 1/2, drawn here because the font's own sign is hard to read
            words(canvas, "1", x - s * 0.72f, y - s * 0.42f, number == null ? 13 : 10, sign, 600);
            words(canvas, "2", x + s * 0.76f, y + s * 0.5f, number == null ? 13 : 10, sign, 600);
            paint.setStrokeWidth((number == null ? 1.8f : 1.5f) * dp);
            path.moveTo(x - s * 0.62f, y + s * 0.95f);
            path.lineTo(x + s * 0.62f, y - s * 0.95f);
        } else {
            words(canvas, Text.parts(mark.units), x, y, number == null ? 20 : 15, sign, 600);
        }
        canvas.drawPath(path, paint);
        if (number != null && mark.overtime > 0) { // a dot for overtime
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(w - 9 * dp, 9 * dp, 2.5f * dp, paint);
        }
    }

    private void words(Canvas canvas, String s, float x, float y, int sp, int colour, int weight) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        paint.setTypeface(Look.font(getContext(), weight));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(sp * dp);
        canvas.drawText(s, x, y - (paint.ascent() + paint.descent()) / 2, paint);
        paint.setStyle(Paint.Style.STROKE);
    }
}
