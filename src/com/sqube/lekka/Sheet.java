package com.sqube.lekka;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** A page that slides up from the bottom, and the parts it is made of. */
final class Sheet extends Dialog {
    final LinearLayout list;
    private final Activity a;

    Sheet(Activity a, CharSequence title) {
        super(a, R.style.Sheet);
        this.a = a;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        list = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(list);
        GradientDrawable back = Ui.shape(Look.now.sheet, 0);
        float c = dp(24);
        back.setCornerRadii(new float[] {c, c, c, c, 0, 0, 0, 0});
        scroll.setBackground(back);
        scroll.setClipToOutline(true);
        list.setPadding(dp(20), dp(14), dp(20), dp(20));
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) list.setPadding(dp(20), dp(14), dp(20), dp(20) + in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()).bottom);
            return in;
        });
        LinearLayout head = Ui.line(a);
        TextView name = Ui.heading(a, title, 21);
        head.addView(name, Ui.share());
        head.addView(Ui.icon(a, R.drawable.ic_close, a.getString(R.string.close), Look.now.soft, this::dismiss));
        list.addView(head);
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(Ui.FILL, Ui.WRAP);
        // Known before the page opens: Android keeps the first height of the window, also when the page becomes lower.
        if (Build.VERSION.SDK_INT >= 30) place.topMargin = dp(8) + a.getWindowManager().getCurrentWindowMetrics().getWindowInsets()
            .getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()).top;
        setContentView(scroll, place);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= 30) { // down to the edge of the screen
            w.setDecorFitsSystemWindows(false);
            WindowManager.LayoutParams p = w.getAttributes();
            p.setFitInsetsTypes(0);
            w.setAttributes(p);
        }
        w.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels, dp(560)), Ui.WRAP);
    }

    int dp(float v) {
        return Ui.dp(a, v);
    }

    void add(View v, float top) {
        list.addView(v, Ui.below(a, top));
    }

    TextView note(CharSequence s) {
        TextView t = Ui.text(a, s, 15, Look.now.soft, 400);
        t.setLineSpacing(0, 1.15f);
        add(t, 4);
        return t;
    }

    TextView label(int name) {
        TextView t = Ui.text(a, a.getString(name), 14, Look.now.soft, 500);
        add(t, 14);
        return t;
    }

    /** One line with a smaller line under it. */
    LinearLayout row(CharSequence name, CharSequence more, Runnable tap) {
        LinearLayout box = Ui.line(a), words = Ui.column(a);
        box.setMinimumHeight(dp(56));
        words.setPadding(0, dp(8), dp(12), dp(8));
        words.addView(Ui.text(a, name, 17, Look.now.text, 500));
        if (more != null) words.addView(Ui.text(a, more, 14, Look.now.soft, 400));
        box.addView(words, Ui.share());
        if (tap != null) {
            box.setBackground(Ui.press(null));
            Ui.role(box);
            box.setOnClickListener(v -> tap.run());
        }
        list.addView(box, new LinearLayout.LayoutParams(Ui.FILL, Ui.WRAP));
        return box;
    }

    void toggle(CharSequence name, CharSequence more, boolean on, Consumer<Boolean> changed) {
        Switch s = new Switch(a);
        LinearLayout box = row(name, more, s::toggle);
        s.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[] {Look.now.accent, Look.now.light ? 0xFFFFFFFF : 0xFFC9C9CE}));
        s.setTrackTintList(new ColorStateList(states, new int[] {Look.now.accent & 0x80FFFFFF, Look.now.soft & 0x80FFFFFF}));
        s.setContentDescription(name);
        s.setOnCheckedChangeListener((v, now) -> changed.accept(now));
        box.addView(s);
    }

    TextView button(CharSequence name, boolean strong, Runnable tap) {
        TextView t = Ui.button(a, name, strong, tap);
        add(t, 12);
        return t;
    }

    EditText field(int label, String value, int type, int longest) {
        TextView name = label(label);
        EditText e = new EditText(a);
        e.setId(View.generateViewId());
        name.setLabelFor(e.getId());
        e.setInputType(type);
        e.setSingleLine(true);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(longest)});
        e.setText(value);
        e.setSelection(e.length());
        e.setTextSize(18);
        e.setTextColor(Look.now.text);
        e.setTypeface(Look.font(a, 500));
        e.setBackground(Ui.shape(Look.now.field, dp(12)));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setMinHeight(dp(50));
        add(e, 6);
        return e;
    }

    EditText amount(int label, long paise) {
        return field(label, Text.typed(paise), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, 12);
    }

    /** Opens with the keyboard ready for this field. */
    void startWith(EditText e) {
        e.requestFocus();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    /** Shows what is wrong under a field, and goes there. */
    static void wrong(EditText e, int message) {
        e.requestFocus();
        e.setError(e.getContext().getString(message));
    }

    /** A few choices next to each other, with so many in a line. */
    void segments(int inLine, String[] names, int chosen, IntConsumer pick) {
        LinearLayout box = Ui.column(a), line = null;
        box.setBackground(Ui.shape(Look.now.field, dp(14)));
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        TextView[] all = new TextView[names.length];
        IntConsumer show = at -> {
            for (int i = 0; i < all.length; i++) {
                all[i].setSelected(i == at);
                all[i].setTextColor(i == at ? Look.now.onAccent : Look.now.text);
                all[i].setBackground(Ui.press(Ui.shape(i == at ? Look.now.accent : 0, dp(11))));
            }
        };
        for (int i = 0; i < names.length; i++) {
            int at = i;
            if (i % inLine == 0) box.addView(line = Ui.line(a));
            all[i] = Ui.text(a, names[i], 15, 0, 600);
            all[i].setGravity(Gravity.CENTER);
            all[i].setMinHeight(dp(48));
            all[i].setPadding(dp(4), dp(4), dp(4), dp(4));
            Ui.role(all[i]);
            all[i].setOnClickListener(v -> {
                show.accept(at);
                pick.accept(at);
            });
            line.addView(all[i], new LinearLayout.LayoutParams(0, Ui.FILL, 1));
        }
        show.accept(chosen);
        add(box, 6);
    }

    /** A list to pick one from. Picking closes it. */
    static Sheet choose(Activity a, CharSequence title, String[] names, int chosen, IntConsumer pick) {
        Sheet s = new Sheet(a, title);
        for (int i = 0; i < names.length; i++) {
            int at = i;
            LinearLayout row = s.row(names[i], null, () -> {
                s.dismiss();
                pick.accept(at);
            });
            if (i == chosen) {
                android.widget.ImageView tick = new android.widget.ImageView(a);
                tick.setImageResource(R.drawable.ic_tick);
                tick.setImageTintList(ColorStateList.valueOf(Look.now.accent));
                row.addView(tick);
                row.setSelected(true);
            }
        }
        return s;
    }

    /** Asks before something that can't be undone. */
    static Sheet ask(Activity a, CharSequence title, CharSequence question, int yes, Runnable doIt) {
        Sheet s = new Sheet(a, title);
        s.note(question);
        s.add(Ui.button(a, a.getString(yes), Look.now.onMark, Look.now.absent, () -> {
            s.dismiss();
            doIt.run();
        }), 14);
        s.button(a.getString(R.string.cancel), false, s::dismiss);
        return s;
    }
}
