package com.sqube.lekka;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The few parts all screens are made of. */
final class Ui {
    static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, CharSequence s, int sp, int colour, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(colour);
        t.setTypeface(Look.font(c, weight));
        t.setFontFeatureSettings("tnum");
        return t;
    }

    static TextView heading(Context c, CharSequence s, int sp) {
        TextView t = text(c, s, sp, Look.now.text, 600);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    static GradientDrawable shape(int colour, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(radius);
        return d;
    }

    /** The same shape, showing where it is touched. */
    static RippleDrawable press(GradientDrawable shape) {
        GradientDrawable mask = shape(0xFFFFFFFF, shape == null ? 24 : Math.round(shape.getCornerRadius()));
        return new RippleDrawable(ColorStateList.valueOf(Look.now.soft & 0x40FFFFFF), shape, mask);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout line(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams share() {
        return new LinearLayout.LayoutParams(0, WRAP, 1);
    }

    static LinearLayout.LayoutParams below(Context c, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(FILL, WRAP);
        p.topMargin = dp(c, top);
        return p;
    }

    static LinearLayout.LayoutParams size(Context c, float w, float h) {
        return new LinearLayout.LayoutParams(dp(c, w), dp(c, h));
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(shape(Look.now.card, dp(c, 18)));
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        return l;
    }

    static TextView button(Context c, CharSequence name, boolean strong, Runnable tap) {
        return button(c, name, strong ? Look.now.onAccent : Look.now.text, strong ? Look.now.accent : Look.now.field, tap);
    }

    static TextView button(Context c, CharSequence name, int colour, int back, Runnable tap) {
        TextView t = text(c, name, 16, colour, 600);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 50));
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(press(shape(back, dp(c, 14))));
        role(t);
        t.setOnClickListener(v -> tap.run());
        return t;
    }

    static ImageButton icon(Context c, int picture, CharSequence name, int colour, Runnable tap) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(picture);
        b.setContentDescription(name);
        b.setImageTintList(ColorStateList.valueOf(colour));
        b.setBackground(press(null));
        b.setOnClickListener(v -> tap.run());
        b.setLayoutParams(size(c, 48, 48));
        return b;
    }

    /** Tells a screen reader that a text can be pressed. */
    static void role(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }

    // ---- dates in the language of the app

    static Locale locale(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0);
    }

    static String date(Context c, int day, String pattern) {
        return LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern(pattern, locale(c)));
    }

    static String month(Context c, YearMonth m) {
        return m.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale(c)));
    }

    static int today() {
        return (int) LocalDate.now().toEpochDay();
    }

    static String pay(Context c, Wages.Rate r) {
        return c.getString(r.monthly ? R.string.a_month : R.string.a_day, Text.money(r.pay));
    }

    /** What is due, in a few words. */
    static String due(Context c, long due) {
        return due == 0 ? c.getString(R.string.nothing_due) : c.getString(due > 0 ? R.string.due_short : R.string.advance_short, Text.money(Math.abs(due)));
    }

    static int kind(int kind) {
        return new int[] {R.string.k_paid, R.string.k_advance, R.string.k_bonus, R.string.k_cut, R.string.k_old}[kind];
    }

    /** A marked day in words. */
    static String day(Context c, Wages.Day d) {
        if (d == null) return c.getString(R.string.not_marked);
        String s = d.holiday ? c.getString(R.string.holiday) : d.units == 0 ? c.getString(R.string.absent) : d.units == Wages.FULL ? c.getString(R.string.present)
            : d.units == Wages.HALF ? c.getString(R.string.half) : c.getString(R.string.some_days, Text.parts(d.units));
        return d.overtime == 0 ? s : s + " · " + c.getString(R.string.overtime_short, Text.hours(d.overtime));
    }
}
