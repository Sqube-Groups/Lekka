package com.sqube.lekka;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.SQLException;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;

/** The one window: attendance of a day, the workers, the month, and the account of one worker. */
public final class MainActivity extends Activity {
    private static final int SAVE_COPY = 1, OPEN_COPY = 2, LARGEST_COPY = 64 << 20;

    Store store;
    SharedPreferences prefs;
    long site, worker;
    private int tab, day, lastToday;
    private YearMonth month = YearMonth.now();
    private boolean showLeft;

    private final Forms forms = new Forms(this);
    private FrameLayout frame;
    private LinearLayout top, body, bottom, tabs;
    private ScrollView scroll;
    private View offer;
    private String shown = "";
    private Dialog dialog;
    private Object backCallback;

    @Override protected void attachBaseContext(Context c) {
        String language = c.getSharedPreferences("lekka", MODE_PRIVATE).getString("language", "");
        if (!language.isEmpty()) {
            Configuration conf = new Configuration(c.getResources().getConfiguration());
            conf.setLocale(Locale.forLanguageTag(language));
            c = c.createConfigurationContext(conf);
        }
        super.attachBaseContext(c);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("lekka", MODE_PRIVATE);
        store = Store.get(this);
        day = lastToday = Ui.today();
        site = prefs.getLong("site", 0);
        if (saved != null) {
            tab = saved.getInt("tab");
            day = saved.getInt("day");
            lastToday = saved.getInt("today");
            worker = saved.getLong("worker");
            month = YearMonth.parse(saved.getString("month"));
        }
        int look = prefs.getInt("look", 0);
        boolean night = look == 2 || look == 0 && (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Look.now = night ? Look.NIGHT : Look.DAY;
        build();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putInt("day", day);
        out.putInt("today", lastToday);
        out.putLong("worker", worker);
        out.putString("month", month.toString());
    }

    @Override protected void onResume() {
        super.onResume();
        int today = Ui.today();
        if (today != lastToday) { // left open over night
            if (day == lastToday || day > today) day = today;
            if (month.equals(YearMonth.from(LocalDate.ofEpochDay(lastToday)))) month = YearMonth.now();
            lastToday = today;
        }
        refresh();
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    // ---- used by the pages that slide up

    int dp(float v) {
        return Ui.dp(this, v);
    }

    Book book() {
        return store.book;
    }

    String business() {
        return prefs.getString("business", "");
    }

    void show(Dialog d) {
        dialog = d;
        d.show();
    }

    void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    /** Runs a change and shows it. False when it could not be saved. */
    boolean save(Runnable change) {
        try {
            change.run();
        } catch (SQLException e) {
            say(getString(R.string.save_failed));
            return false;
        }
        refresh();
        return true;
    }

    void openWorker(long id) {
        worker = id;
        refresh();
    }

    // ---- frame

    private void build() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getDecorView().getWindowInsetsController().setSystemBarsAppearance(Look.now.light ? bars : 0, bars);
        } else if (Look.now.light) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        getWindow().setStatusBarColor(Look.now.back);
        getWindow().setNavigationBarColor(Look.now.card);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Look.now.back);
        top = Ui.column(this);
        top.setPadding(dp(16), dp(8), dp(16), dp(8));
        body = Ui.column(this);
        body.setPadding(dp(16), dp(4), dp(16), dp(24));
        scroll = new ScrollView(this);
        scroll.addView(body);
        bottom = Ui.column(this);
        bottom.setPadding(dp(16), dp(8), dp(16), dp(10));
        LinearLayout page = Ui.column(this);
        page.addView(top);
        page.addView(scroll, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        page.addView(bottom);
        frame = new FrameLayout(this);
        int wide = Math.min(getResources().getConfiguration().screenWidthDp, 640);
        frame.addView(page, new FrameLayout.LayoutParams(dp(wide), Ui.FILL, Gravity.CENTER_HORIZONTAL));
        root.addView(frame, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        tabs = Ui.line(this);
        tabs.setBackgroundColor(Look.now.card);
        tabs.setGravity(Gravity.CENTER);
        root.addView(tabs, new LinearLayout.LayoutParams(Ui.FILL, Ui.WRAP));
        if (Build.VERSION.SDK_INT >= 30) root.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            tabs.setPadding(0, 0, 0, bars.bottom);
            return in;
        });
        setContentView(root);
    }

    private void tabs() {
        tabs.removeAllViews();
        int[] pictures = {R.drawable.ic_today, R.drawable.ic_people, R.drawable.ic_report}, names = {R.string.attendance, R.string.workers, R.string.month};
        for (int i = 0; i < 3; i++) {
            int at = i, colour = i == tab ? Look.now.accent : Look.now.soft;
            LinearLayout box = Ui.column(this);
            box.setGravity(Gravity.CENTER);
            box.setPadding(dp(4), dp(8), dp(4), dp(8));
            ImageView picture = new ImageView(this);
            picture.setImageResource(pictures[i]);
            picture.setImageTintList(ColorStateList.valueOf(colour));
            box.addView(picture, Ui.size(this, 26, 26));
            TextView name = Ui.text(this, getString(names[i]), 13, colour, i == tab ? 600 : 500);
            name.setGravity(Gravity.CENTER);
            box.addView(name);
            box.setSelected(i == tab);
            box.setBackground(Ui.press(null));
            Ui.role(box);
            box.setOnClickListener(v -> {
                tab = at;
                worker = 0;
                refresh();
            });
            tabs.addView(box, new LinearLayout.LayoutParams(0, dp(64), 1));
        }
    }

    /** Draws the page again and stays at the same place in it. */
    void refresh() {
        if (isDestroyed()) return;
        if (worker != 0 && book().worker(worker) == null) worker = 0;
        if (site != 0 && book().site(site) == null) site = 0;
        String now = worker != 0 ? "worker" + worker : "tab" + tab;
        int at = now.equals(shown) ? scroll.getScrollY() : 0;
        shown = now;
        top.removeAllViews();
        body.removeAllViews();
        bottom.removeAllViews();
        tabs();
        if (worker != 0) account(book().worker(worker));
        else if (tab == 0) attendance();
        else if (tab == 1) workers();
        else report();
        bottom.setVisibility(bottom.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        scroll.post(() -> scroll.scrollTo(0, at));
        listenForBack(worker != 0 || tab != 0);
    }

    // ---- back: from a worker to the list, from other pages to the attendance, then out

    private void back() {
        if (worker != 0) worker = 0;
        else tab = 0;
        refresh();
    }

    private void listenForBack(boolean want) {
        if (Build.VERSION.SDK_INT < 33) return;
        if (want && backCallback == null) {
            OnBackInvokedCallback c = this::back;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, c);
            backCallback = c;
        } else if (!want && backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
    }

    /** For Android 12 and older. Newer ones call the callback above. */
    @android.annotation.SuppressLint("GestureBackNavigation") @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (worker != 0 || tab != 0) back();
        else super.onBackPressed();
    }

    // ---- parts

    /** The name of the page. With sites, it is the site and can be changed. */
    private void title(int name, boolean bySite) {
        LinearLayout line = Ui.line(this);
        TextView t = Ui.heading(this, getString(name), 24);
        if (bySite && !book().sites.isEmpty()) {
            Book.Site s = book().site(site);
            t.setText(s == null ? getString(R.string.all_sites) : s.name);
            t.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_down, 0);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(Look.now.accent));
            t.setCompoundDrawablePadding(dp(6));
            t.setMinHeight(dp(48));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setBackground(Ui.press(null));
            Ui.role(t);
            t.setOnClickListener(v -> forms.pickSite(site, R.string.all_sites, id -> {
                site = id;
                prefs.edit().putLong("site", id).apply();
                refresh();
            }));
            FrameLayout left = new FrameLayout(this);
            left.addView(t, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
            line.addView(left, Ui.share());
        } else {
            line.addView(t, Ui.share());
        }
        line.addView(Ui.icon(this, R.drawable.ic_settings, getString(R.string.settings), Look.now.soft, forms::settings));
        top.addView(line);
    }

    /** ‹ something › */
    private LinearLayout steps(String name, Runnable tap, Runnable before, Runnable after) {
        LinearLayout line = Ui.line(this);
        line.setBackground(Ui.shape(Look.now.card, dp(16)));
        line.addView(Ui.icon(this, R.drawable.ic_back, getString(R.string.earlier), Look.now.text, before));
        TextView t = Ui.text(this, name, 17, Look.now.text, 600);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        if (tap != null) {
            t.setBackground(Ui.press(null));
            Ui.role(t);
            t.setOnClickListener(v -> tap.run());
        }
        line.addView(t, Ui.share());
        View next = Ui.icon(this, R.drawable.ic_next, getString(R.string.later), Look.now.text, after == null ? () -> {} : after);
        next.setEnabled(after != null);
        next.setAlpha(after != null ? 1 : 0.25f);
        line.addView(next);
        return line;
    }

    private LinearLayout months() {
        return steps(Ui.month(this, month), null, () -> turn(-1), month.isBefore(YearMonth.now()) ? () -> turn(1) : null);
    }

    private void turn(int months) {
        month = month.plusMonths(months);
        refresh();
    }

    private void add(View v, float gap) {
        body.addView(v, Ui.below(this, gap));
    }

    private void empty(int title, int text, int button, Runnable tap) {
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(12), dp(48), dp(12), dp(24));
        ImageView picture = new ImageView(this);
        picture.setImageResource(R.drawable.icon_front);
        picture.setBackground(Ui.shape(getColor(R.color.icon_back), dp(28)));
        box.addView(picture, Ui.size(this, 112, 112));
        TextView head = Ui.heading(this, getString(title), 21), more = Ui.text(this, getString(text), 16, Look.now.soft, 400);
        head.setGravity(Gravity.CENTER);
        more.setGravity(Gravity.CENTER);
        more.setLineSpacing(0, 1.15f);
        box.addView(head, Ui.below(this, 22));
        box.addView(more, Ui.below(this, 8));
        if (tap != null) box.addView(Ui.button(this, getString(button), true, tap), Ui.below(this, 22));
        add(box, 0);
    }

    /** A bar with a way back, for some seconds. */
    private void offer(String text, Runnable undo) {
        if (offer != null) frame.removeView(offer);
        LinearLayout bar = Ui.line(this);
        bar.setBackground(Ui.shape(Look.now.text, dp(14)));
        bar.setPadding(dp(16), dp(4), dp(6), dp(4));
        bar.addView(Ui.text(this, text, 15, Look.now.back, 500), Ui.share());
        TextView t = Ui.button(this, getString(R.string.undo), Look.now.light ? 0xFFFFC94D : 0xFF1D3FBB, 0, () -> {
            frame.removeView(bar);
            undo.run();
        });
        bar.addView(t);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.min(dp(480), frame.getWidth() - dp(32)), Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = dp(12);
        frame.addView(bar, p);
        bar.announceForAccessibility(text);
        offer = bar;
        bar.postDelayed(() -> frame.removeView(bar), 6000);
    }

    // ---- attendance

    private void attendance() {
        title(R.string.attendance, true);
        if (book().workers.isEmpty()) {
            empty(R.string.empty_title, R.string.empty_text, R.string.add_worker, () -> forms.worker(null));
            return;
        }
        int today = Ui.today();
        String name = (day == today ? getString(R.string.today) + ", " : day == today - 1 ? getString(R.string.yesterday) + ", " : "") + Ui.date(this, day, day >= today - 1 ? "d MMMM" : "EEE, d MMM yyyy");
        top.addView(steps(name, () -> forms.pickDay(day, this::go), () -> go(day - 1), day < today ? () -> go(day + 1) : null), Ui.below(this, 4));

        List<Book.Worker> list = book().on(day, site);
        if (list.isEmpty()) {
            empty(R.string.nobody_here, R.string.nobody_here_more, R.string.add_worker, () -> forms.worker(null));
            return;
        }
        LinearLayout sums = Ui.card(this);
        add(sums, 0);
        Runnable sum = () -> daySums(sums, list);
        sum.run();
        for (Book.Worker w : list) add(markRow(w, sum), 8);
    }

    private void go(int to) {
        day = to;
        refresh();
    }

    private void daySums(LinearLayout card, List<Book.Worker> list) {
        card.removeAllViews();
        int[] counts = new int[4]; // present, half, absent, holiday
        long cost = 0;
        List<Long> open = new ArrayList<>();
        for (Book.Worker w : list) {
            Wages.Day d = book().daysOf(w.id).get(day);
            if (d == null) {
                open.add(w.id);
                continue;
            }
            counts[d.holiday ? 3 : d.units == 0 ? 2 : d.units < Wages.FULL ? 1 : 0]++;
            cost += Wages.sum(List.of(d), w.rates).earned();
        }
        LinearLayout line = Ui.line(this);
        Wages.Day[] signs = {new Wages.Day(0, Wages.FULL, 0, false, 0), new Wages.Day(0, Wages.HALF, 0, false, 0), new Wages.Day(0, 0, 0, false, 0), new Wages.Day(0, Wages.FULL, 0, true, 0)};
        for (int i = 0; i < 4; i++) {
            if (i == 3 && counts[i] == 0) continue;
            LinearLayout one = Ui.line(this);
            MarkView m = new MarkView(this).button(signs[i], true);
            m.setScaleX(0.8f);
            m.setScaleY(0.8f);
            one.addView(m, Ui.size(this, 30, 30));
            TextView n = Ui.text(this, Integer.toString(counts[i]), 18, Look.now.text, 600);
            n.setPadding(dp(5), 0, dp(12), 0);
            one.addView(n);
            one.setContentDescription(Ui.day(this, signs[i]) + ": " + counts[i]);
            one.setFocusable(true);
            line.addView(one);
        }
        LinearLayout pay = Ui.column(this);
        TextView money = Ui.text(this, Text.money(cost), 18, Look.now.text, 600), what = Ui.text(this, getString(R.string.cost_day), 13, Look.now.soft, 400);
        money.setGravity(Gravity.END);
        what.setGravity(Gravity.END);
        pay.addView(money);
        pay.addView(what);
        line.addView(pay, Ui.share());
        card.addView(line);
        if (!open.isEmpty()) {
            String name = open.size() == list.size() ? getString(R.string.mark_all) : getString(R.string.mark_rest, String.valueOf(open.size()));
            card.addView(Ui.button(this, name, true, () -> {
                if (!save(() -> store.mark(open, day, new Wages.Day(day, Wages.FULL, 0, false, 0)))) return;
                scroll.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                int then = day;
                offer(getString(R.string.marked, String.valueOf(open.size())), () -> save(() -> store.mark(open, then, null)));
            }), Ui.below(this, 12));
        }
    }

    private View markRow(Book.Worker w, Runnable sum) {
        LinearLayout row = Ui.line(this), words = Ui.column(this);
        row.setBackground(Ui.press(Ui.shape(Look.now.card, dp(18))));
        row.setPadding(dp(16), dp(10), dp(10), dp(10));
        TextView name = Ui.text(this, w.name, 17, Look.now.text, 600), more = Ui.text(this, "", 14, Look.now.soft, 400);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.setPadding(0, 0, dp(8), 0);
        words.addView(name);
        words.addView(more);
        row.addView(words, Ui.share());
        int[] units = {Wages.FULL, Wages.HALF, 0};
        MarkView[] marks = new MarkView[3];
        Runnable show = () -> {
            Wages.Day d = book().daysOf(w.id).get(day);
            boolean special = d != null && (d.holiday || d.overtime > 0 || d.units > Wages.FULL);
            more.setText(special ? Ui.day(this, d) : Ui.pay(this, w.rate()));
            more.setTextColor(special ? Look.now.accent : Look.now.soft);
            for (int i = 0; i < 3; i++) {
                boolean on = d != null && (i == 0 ? d.units >= Wages.FULL : d.units == units[i]);
                marks[i].button(on ? d : new Wages.Day(day, units[i], 0, false, 0), on);
            }
        };
        for (int i = 0; i < 3; i++) {
            int at = i;
            MarkView m = marks[i] = new MarkView(this);
            m.setContentDescription(w.name + ": " + Ui.day(this, new Wages.Day(day, units[i], 0, false, 0)));
            Ui.role(m);
            m.setOnClickListener(v -> {
                Wages.Day d = book().daysOf(w.id).get(day);
                boolean same = d != null && (at == 0 ? d.units >= Wages.FULL : d.units == units[at]);
                if (same && (d.holiday || d.overtime > 0 || d.units > Wages.FULL)) { // more than a tap could bring back
                    forms.day(w, day, true);
                    return;
                }
                Wages.Day next = same ? null : new Wages.Day(day, units[at], d == null || at == 2 ? 0 : d.overtime, false, 0);
                try {
                    store.mark(List.of(w.id), day, next);
                } catch (SQLException e) {
                    say(getString(R.string.save_failed));
                }
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                show.run();
                sum.run();
            });
            LinearLayout.LayoutParams p = Ui.size(this, 50, 48);
            p.leftMargin = dp(6);
            row.addView(m, p);
        }
        show.run();
        Ui.role(row);
        row.setOnClickListener(v -> forms.day(w, day, true));
        return row;
    }

    // ---- workers

    private void workers() {
        title(R.string.workers, false);
        if (book().workers.isEmpty()) {
            empty(R.string.empty_title, R.string.empty_text, R.string.add_worker, () -> forms.worker(null));
            return;
        }
        long due = 0, advance = 0;
        List<Book.Worker> here = new ArrayList<>(), left = new ArrayList<>();
        for (Book.Worker w : book().workers) {
            (w.left == 0 ? here : left).add(w);
            long d = book().due(w);
            if (d > 0) due += d;
            else advance -= d;
        }
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.shape(Look.now.ink, dp(20)));
        card.addView(Ui.text(this, getString(R.string.to_pay_all), 15, 0xFFD5DEFF, 400));
        card.addView(Ui.text(this, Text.money(due), 34, 0xFFFFFFFF, 600));
        if (advance > 0) card.addView(Ui.text(this, getString(R.string.advance_left) + ": " + Text.money(advance), 15, 0xFFFFD77A, 500));
        add(card, 0);

        List<Long> sites = new ArrayList<>();
        for (Book.Site s : book().sites) sites.add(s.id);
        sites.add(0L);
        for (long id : sites) {
            boolean first = true;
            for (Book.Worker w : here) {
                if (w.site != id) continue;
                if (first && !book().sites.isEmpty()) group(id == 0 ? getString(R.string.no_site) : book().site(id).name);
                add(workerRow(w), first && book().sites.isEmpty() ? 12 : 8);
                first = false;
            }
        }
        if (!left.isEmpty()) {
            TextView t = Ui.button(this, getString(R.string.left_count, String.valueOf(left.size())), Look.now.soft, 0, () -> {
                showLeft = !showLeft;
                refresh();
            });
            t.setCompoundDrawablesWithIntrinsicBounds(0, 0, showLeft ? R.drawable.ic_up : R.drawable.ic_down, 0);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(Look.now.soft));
            add(t, 14);
            if (showLeft) for (Book.Worker w : left) add(workerRow(w), 8);
        }
        if (here.size() > 1) add(Ui.button(this, getString(R.string.order), Look.now.accent, 0, forms::order), 8);
        bottom.addView(Ui.button(this, getString(R.string.add_worker), true, () -> forms.worker(null)));
    }

    private void group(String name) {
        TextView t = Ui.heading(this, name, 15);
        t.setTextColor(Look.now.soft);
        add(t, 18);
    }

    private View workerRow(Book.Worker w) {
        LinearLayout row = Ui.line(this), words = Ui.column(this);
        row.setBackground(Ui.press(Ui.shape(Look.now.card, dp(18))));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        words.setPadding(0, 0, dp(10), 0);
        words.addView(Ui.text(this, w.name, 17, Look.now.text, 600));
        words.addView(Ui.text(this, Ui.pay(this, w.rate()), 14, Look.now.soft, 400));
        row.addView(words, Ui.share());
        long due = book().due(w);
        LinearLayout money = Ui.column(this);
        TextView sum = Ui.text(this, Text.money(Math.abs(due)), 17, due > 0 ? Look.now.text : due < 0 ? Look.now.half : Look.now.soft, 600);
        TextView what = Ui.text(this, getString(due > 0 ? R.string.to_pay : due < 0 ? R.string.k_advance : R.string.nothing_due), 13, Look.now.soft, 400);
        sum.setGravity(Gravity.END);
        what.setGravity(Gravity.END);
        if (due != 0) money.addView(sum);
        money.addView(what);
        row.addView(money);
        Ui.role(row);
        row.setOnClickListener(v -> openWorker(w.id));
        return row;
    }

    // ---- the account of one worker

    private void account(Book.Worker w) {
        LinearLayout head = Ui.line(this);
        head.addView(Ui.icon(this, R.drawable.ic_back, getString(R.string.back), Look.now.text, this::back));
        LinearLayout words = Ui.column(this);
        words.addView(Ui.heading(this, w.name, 21));
        Book.Site at = book().site(w.site);
        words.addView(Ui.text(this, Ui.pay(this, w.rate()) + (at == null ? "" : " · " + at.name) + (w.left == 0 ? "" : " · " + getString(R.string.left)), 14, Look.now.soft, 400));
        head.addView(words, Ui.share());
        if (!w.phone.isEmpty()) head.addView(Ui.icon(this, R.drawable.ic_call, getString(R.string.call), Look.now.accent, () -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", w.phone, null)));
            } catch (ActivityNotFoundException e) {
                say(getString(R.string.no_app));
            }
        }));
        head.addView(Ui.icon(this, R.drawable.ic_edit, getString(R.string.edit_worker), Look.now.accent, () -> forms.worker(w)));
        top.addView(head);

        long due = book().due(w);
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.shape(Look.now.ink, dp(20)));
        card.addView(Ui.text(this, getString(due < 0 ? R.string.advance_left : R.string.to_pay_now), 15, 0xFFD5DEFF, 400));
        card.addView(Ui.text(this, Text.money(Math.abs(due)), 34, due < 0 ? 0xFFFFD77A : 0xFFFFFFFF, 600));
        LinearLayout two = Ui.line(this);
        two.addView(Ui.button(this, getString(R.string.give), 0xFF141A2B, 0xFFFFC94D, () -> forms.money(w, null)), new LinearLayout.LayoutParams(0, Ui.FILL, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.FILL, 1);
        p.leftMargin = dp(10);
        two.addView(Ui.button(this, getString(R.string.settle), 0xFFFFFFFF, 0x33FFFFFF, () -> forms.settle(w)), p);
        card.addView(two, Ui.below(this, 12));
        add(card, 0);

        add(months(), 14);
        LinearLayout box = Ui.card(this);
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        calendar(box, w);
        add(box, 8);

        Book.Account a = book().account(w, month);
        LinearLayout sums = Ui.card(this);
        sum(sums, getString(R.string.days), Text.parts(a.work.units), false);
        if (a.work.overtime > 0) sum(sums, getString(R.string.overtime), getString(R.string.hours, Text.hours(a.work.overtime)), false);
        if (a.before != 0) sum(sums, getString(R.string.before), Text.money(a.before), false);
        sum(sums, getString(R.string.earned), Text.money(a.work.earned()), false);
        if (a.bonus != 0) sum(sums, getString(R.string.k_bonus), Text.money(a.bonus), false);
        if (a.cut != 0) sum(sums, getString(R.string.k_cut), Text.money(-a.cut), false);
        if (a.advance != 0) sum(sums, getString(R.string.k_advance), Text.money(-a.advance), false);
        if (a.paid != 0) sum(sums, getString(R.string.k_paid), Text.money(-a.paid), false);
        sum(sums, getString(month.equals(YearMonth.now()) ? R.string.balance : R.string.balance_end), Text.money(a.balance), true);
        add(sums, 8);
        add(Ui.button(this, getString(R.string.send), true, () -> forms.send(w, month)), 10);

        List<Book.Money> money = book().moneyOf(w.id, month);
        group(getString(R.string.money));
        if (money.isEmpty()) add(Ui.text(this, getString(R.string.no_money), 15, Look.now.soft, 400), 6);
        for (Book.Money m : money) {
            LinearLayout row = Ui.line(this), what = Ui.column(this);
            row.setBackground(Ui.press(Ui.shape(Look.now.card, dp(16))));
            row.setPadding(dp(16), dp(10), dp(16), dp(10));
            what.addView(Ui.text(this, getString(Ui.kind(m.kind)), 16, Look.now.text, 500));
            what.addView(Ui.text(this, Ui.date(this, m.day, "d MMM") + (m.note.isEmpty() ? "" : " · " + m.note), 14, Look.now.soft, 400));
            row.addView(what, Ui.share());
            row.addView(Ui.text(this, Text.money(m.effect()), 16, Look.now.text, 600));
            Ui.role(row);
            row.setOnClickListener(v -> forms.money(w, m));
            add(row, 8);
        }
    }

    private void sum(LinearLayout to, String name, String value, boolean strong) {
        LinearLayout line = Ui.line(this);
        line.setPadding(0, dp(strong ? 8 : 4), 0, dp(4));
        line.addView(Ui.text(this, name, strong ? 17 : 15, strong ? Look.now.text : Look.now.soft, strong ? 600 : 400), Ui.share());
        line.addView(Ui.text(this, value, strong ? 19 : 16, Look.now.text, 600));
        to.addView(line);
    }

    /** Weeks begin on Sunday, as calendars in India have it. */
    private void calendar(LinearLayout to, Book.Worker w) {
        LinearLayout line = Ui.line(this);
        for (int i = 0; i < 7; i++) {
            TextView t = Ui.text(this, java.time.DayOfWeek.of(i == 0 ? 7 : i).getDisplayName(java.time.format.TextStyle.SHORT, Ui.locale(this)), 12, Look.now.soft, 500);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            line.addView(t, Ui.share());
        }
        to.addView(line);
        int shift = month.atDay(1).getDayOfWeek().getValue() % 7, today = Ui.today();
        for (int i = 0; i < 42; i++) {
            int number = i - shift + 1;
            if (i % 7 == 0) {
                if (number > month.lengthOfMonth()) break;
                to.addView(line = Ui.line(this));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
            if (number < 1 || number > month.lengthOfMonth()) {
                line.addView(new View(this), p);
                continue;
            }
            int date = Book.first(month) + number - 1;
            Wages.Day d = book().daysOf(w.id).get(date);
            MarkView m = new MarkView(this).date(number, d, date == today);
            if (date > today) m.setAlpha(0.4f);
            else {
                m.setContentDescription(Ui.date(this, date, "d MMMM") + ": " + Ui.day(this, d));
                Ui.role(m);
                m.setOnClickListener(v -> forms.day(w, date, false));
            }
            line.addView(m, p);
        }
    }

    // ---- the month

    private void report() {
        title(R.string.month, true);
        top.addView(months(), Ui.below(this, 4));
        List<Book.Worker> list = book().active(month, site);
        if (list.isEmpty()) {
            empty(R.string.report_empty, R.string.report_empty_more, 0, null);
            return;
        }
        long earned = 0, paid = 0, units = 0;
        for (Book.Worker w : list) {
            Book.Account a = book().account(w, month);
            Wages.Sum work = book().work(w, month, site);
            earned += work.earned() + (site == 0 ? a.bonus - a.cut : 0);
            paid += a.paid + a.advance;
            units += work.units;
        }
        LinearLayout sums = Ui.card(this);
        sum(sums, getString(R.string.workers), Integer.toString(list.size()), false);
        sum(sums, getString(R.string.days), Text.parts(units), false);
        if (site == 0) sum(sums, getString(R.string.paid), Text.money(paid), false);
        sum(sums, getString(R.string.earned), Text.money(earned), true);
        add(sums, 0);
        for (Book.Worker w : list) {
            Wages.Sum work = book().work(w, month, site);
            LinearLayout row = Ui.line(this), words = Ui.column(this);
            row.setBackground(Ui.press(Ui.shape(Look.now.card, dp(18))));
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            words.setPadding(0, 0, dp(10), 0);
            words.addView(Ui.text(this, w.name, 17, Look.now.text, 600));
            words.addView(Ui.text(this, getString(R.string.some_days, Text.parts(work.units)) + (work.overtime == 0 ? "" : " · " + getString(R.string.overtime_short, Text.hours(work.overtime))), 14, Look.now.soft, 400));
            row.addView(words, Ui.share());
            row.addView(Ui.text(this, Text.money(work.earned()), 17, Look.now.text, 600));
            Ui.role(row);
            row.setOnClickListener(v -> openWorker(w.id));
            add(row, 8);
        }
        Paper paper = new Paper(this, book(), business());
        bottom.addView(Ui.button(this, getString(R.string.share_register), true, () -> forms.share(() -> paper.register(month, site), "application/pdf")));
        bottom.addView(Ui.button(this, getString(R.string.share_table), false, () -> forms.share(() -> paper.table(month, site), "text/csv")), Ui.below(this, 8));
    }

    // ---- a copy of everything, in a file the user chooses

    void pickFile(boolean save) {
        Intent i = new Intent(save ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(save ? "application/json" : "*/*");
        if (save) i.putExtra(Intent.EXTRA_TITLE, "Lekka " + LocalDate.now() + ".json");
        try {
            startActivityForResult(i, save ? SAVE_COPY : OPEN_COPY);
        } catch (ActivityNotFoundException e) {
            say(getString(R.string.no_app));
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) return;
        String copy = request == SAVE_COPY ? book().write() : null;
        new Thread(() -> { // the file may be in the cloud
            if (copy != null) {
                boolean done = writeCopy(uri, copy);
                runOnUiThread(() -> say(getString(done ? R.string.saved : R.string.save_failed)));
                return;
            }
            Book found = readCopy(uri);
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                if (found == null) say(getString(R.string.restore_bad));
                else show(Sheet.ask(this, getString(R.string.restore), getString(R.string.restore_sure, String.valueOf(found.workers.size()), String.valueOf(book().workers.size())), R.string.replace, () -> {
                    if (save(() -> store.replace(found))) say(getString(R.string.restored));
                }));
            });
        }).start();
    }

    private boolean writeCopy(Uri uri, String copy) {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) return false;
            out.write(copy.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException | RuntimeException e) { // the app that keeps the file can fail in any way
            return false;
        }
    }

    private Book readCopy(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[16384];
            for (int n; (n = in.read(part)) > 0; ) {
                all.write(part, 0, n);
                if (all.size() > LARGEST_COPY) return null;
            }
            return Book.read(new String(all.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException | RuntimeException e) {
            return null;
        }
    }
}
