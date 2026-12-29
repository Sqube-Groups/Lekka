package com.sqube.lekka;

import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** The pages that slide up: one day, a worker, money, sites, settings. */
final class Forms {
    private static final int NAME = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    private final MainActivity a;

    Forms(MainActivity a) {
        this.a = a;
    }

    private String s(int id, Object... with) {
        return a.getString(id, with);
    }

    /** A calendar to pick a day, not later than today. */
    void pickDay(int day, IntConsumer picked) {
        LocalDate d = LocalDate.ofEpochDay(day);
        DatePickerDialog p = new DatePickerDialog(a, Look.now.light ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert : android.R.style.Theme_DeviceDefault_Dialog_Alert,
            (v, y, m, n) -> picked.accept((int) Math.min(Ui.today(), LocalDate.of(y, m + 1, n).toEpochDay())), d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        p.getDatePicker().setMaxDate(LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        a.show(p);
    }

    // ---- one day of one worker

    void day(Book.Worker w, int day, boolean link) {
        Wages.Day old = a.book().daysOf(w.id).get(day);
        Sheet sheet = new Sheet(a, w.name);
        sheet.note(Ui.date(a, day, "EEEE, d MMMM yyyy"));
        int[] units = {0, 50, 100, 150, 200};
        int[] now = {old == null ? -1 : old.units, old == null ? 0 : old.overtime, old != null && old.holiday ? 1 : 0};

        sheet.label(R.string.how_much);
        LinearLayout marks = Ui.line(a);
        List<MarkView> all = new ArrayList<>();
        Runnable show = () -> {
            for (int i = 0; i < units.length; i++) all.get(i).button(new Wages.Day(day, units[i], 0, false, 0), now[2] == 0 && now[0] == units[i]);
            all.get(units.length).button(new Wages.Day(day, Wages.FULL, 0, true, 0), now[2] == 1);
        };
        for (int i = 0; i <= units.length; i++) {
            int at = i;
            MarkView m = new MarkView(a);
            m.setContentDescription(i == units.length ? s(R.string.holiday) : Ui.day(a, new Wages.Day(day, units[i], 0, false, 0)));
            Ui.role(m);
            m.setOnClickListener(v -> {
                now[2] = at == units.length ? 1 : 0;
                now[0] = at == units.length ? Wages.FULL : units[at];
                show.run();
            });
            all.add(m);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, a.dp(52), 1);
            if (i > 0) p.leftMargin = a.dp(6);
            marks.addView(m, p);
        }
        show.run();
        sheet.add(marks, 8);
        sheet.note(s(R.string.sun_note));

        sheet.label(R.string.overtime);
        LinearLayout steps = Ui.line(a);
        TextView hours = Ui.text(a, "", 20, Look.now.text, 600);
        hours.setGravity(Gravity.CENTER);
        Runnable tell = () -> hours.setText(s(R.string.hours, Text.hours(now[1])));
        TextView less = Ui.button(a, "−", false, () -> {
            now[1] = Math.max(0, now[1] - 30);
            tell.run();
        });
        TextView more = Ui.button(a, "+", false, () -> {
            now[1] = Math.min(16 * 60, now[1] + 30);
            if (now[0] < 0) {
                now[0] = Wages.FULL;
                show.run();
            }
            tell.run();
        });
        less.setContentDescription(s(R.string.less));
        more.setContentDescription(s(R.string.more));
        less.setTextSize(24);
        more.setTextSize(24);
        tell.run();
        steps.addView(less, Ui.size(a, 72, 52));
        steps.addView(hours, Ui.share());
        steps.addView(more, Ui.size(a, 72, 52));
        sheet.add(steps, 8);
        if (w.rate().overtime == 0) sheet.note(s(R.string.no_overtime_rate));

        sheet.button(s(R.string.save), true, () -> {
            Wages.Day mark = now[0] < 0 ? null : new Wages.Day(day, now[0], now[1], now[2] == 1, 0);
            if (a.save(() -> a.store.mark(List.of(w.id), day, mark))) sheet.dismiss();
        });
        if (old != null) sheet.button(s(R.string.clear), false, () -> {
            if (a.save(() -> a.store.mark(List.of(w.id), day, null))) sheet.dismiss();
        });
        if (link) sheet.button(s(R.string.open_worker, w.name), false, () -> {
            sheet.dismiss();
            a.openWorker(w.id);
        });
        a.show(sheet);
    }

    // ---- a worker

    void worker(Book.Worker old) {
        Sheet sheet = new Sheet(a, s(old == null ? R.string.add_worker : R.string.edit_worker));
        Wages.Rate rate = old == null ? null : old.rate();
        EditText name = sheet.field(R.string.name, old == null ? "" : old.name, NAME, 60);
        EditText phone = sheet.field(R.string.phone, old == null ? "" : old.phone, InputType.TYPE_CLASS_PHONE, 20);

        int[] parts = {0, 30, 26};
        boolean[] monthly = {rate != null && rate.monthly};
        int[] part = {rate == null ? 0 : Math.max(0, List.of(0, 30, 26).indexOf(rate.parts))};
        long[] site = {old != null ? old.site : a.site};
        sheet.label(R.string.paid_how);
        List<View> onlyMonthly = new ArrayList<>();
        TextView[] payName = new TextView[1];
        Runnable show = () -> {
            for (View v : onlyMonthly) v.setVisibility(monthly[0] ? View.VISIBLE : View.GONE);
            payName[0].setText(s(monthly[0] ? R.string.wage_month : R.string.wage_day));
        };
        sheet.segments(2, new String[] {s(R.string.per_day), s(R.string.per_month)}, monthly[0] ? 1 : 0, i -> {
            monthly[0] = i == 1;
            show.run();
        });
        int from = sheet.list.getChildCount();
        EditText pay = sheet.amount(R.string.wage_day, rate == null ? 0 : rate.pay);
        payName[0] = (TextView) sheet.list.getChildAt(from);
        from = sheet.list.getChildCount();
        sheet.label(R.string.divide);
        sheet.segments(3, new String[] {s(R.string.days_of_month), "30", "26"}, part[0], i -> part[0] = i);
        sheet.note(s(R.string.monthly_note));
        for (int i = from; i < sheet.list.getChildCount(); i++) onlyMonthly.add(sheet.list.getChildAt(i));
        EditText overtime = sheet.amount(R.string.overtime_rate, rate == null ? 0 : rate.overtime);
        EditText before = old == null ? sheet.amount(R.string.old_due, 0) : null;
        show.run();

        if (!a.book().sites.isEmpty()) {
            sheet.label(R.string.site);
            TextView[] chosen = new TextView[1];
            chosen[0] = Ui.button(a, siteName(site[0]), false, () -> pickSite(site[0], R.string.no_site, id -> {
                site[0] = id;
                chosen[0].setText(siteName(id));
            }));
            sheet.add(chosen[0], 6);
        }

        sheet.button(s(R.string.save), true, () -> {
            String called = name.getText().toString().trim(), extra = overtime.getText().toString().trim();
            String owed = before == null ? "" : before.getText().toString().trim();
            long amount = Text.paise(pay.getText().toString()), hour = extra.isEmpty() ? 0 : Text.paise(extra), due = owed.isEmpty() ? 0 : Text.paise(owed);
            if (called.isEmpty()) Sheet.wrong(name, R.string.need_name);
            else if (amount <= 0) Sheet.wrong(pay, R.string.need_amount);
            else if (hour < 0) Sheet.wrong(overtime, R.string.need_amount);
            else if (due < 0) Sheet.wrong(before, R.string.need_amount);
            else {
                Book.Worker w = new Book.Worker();
                if (old != null) {
                    w.id = old.id;
                    w.order = old.order;
                    w.left = old.left;
                    w.rates.addAll(old.rates);
                }
                w.name = called;
                w.phone = phone.getText().toString().trim();
                w.site = site[0];
                Wages.Rate now = new Wages.Rate(Ui.today(), monthly[0], amount, hour, monthly[0] ? parts[part[0]] : 0);
                if (old == null) {
                    w.rates.add(now);
                    if (!a.save(() -> a.store.save(w))) return;
                    if (due > 0) a.save(() -> a.store.save(money(w.id, Ui.today(), Book.OLD, due, "")));
                    sheet.dismiss();
                } else if (now.same(rate)) {
                    if (a.save(() -> a.store.save(w))) sheet.dismiss();
                } else if (a.book().daysOf(w.id).isEmpty()) {
                    since(w, now, Integer.MIN_VALUE);
                    if (a.save(() -> a.store.save(w))) sheet.dismiss();
                } else {
                    YearMonth m = YearMonth.now();
                    sheet.dismiss();
                    a.show(Sheet.choose(a, s(R.string.rate_from), new String[] {s(R.string.from_today), s(R.string.from_month, Ui.month(a, m)), s(R.string.from_start)}, -1, i -> {
                        since(w, now, i == 0 ? Ui.today() : i == 1 ? Book.first(m) : Integer.MIN_VALUE);
                        a.save(() -> a.store.save(w));
                    }));
                }
            }
        });
        if (old != null) {
            sheet.button(s(old.left == 0 ? R.string.mark_left : R.string.bring_back), false, () -> {
                sheet.dismiss();
                leave(old, old.left == 0);
            });
            sheet.button(s(R.string.delete_worker), false, () -> {
                sheet.dismiss();
                a.show(Sheet.ask(a, s(R.string.delete_worker), s(R.string.delete_sure, old.name), R.string.delete, () -> {
                    a.worker = 0;
                    a.save(() -> a.store.delete(old));
                }));
            });
        }
        if (old == null) sheet.startWith(name);
        a.show(sheet);
    }

    /** Puts a new rate in force from a day on. Later ones are dropped. */
    private static void since(Book.Worker w, Wages.Rate r, int day) {
        int first = w.rates.get(0).from;
        w.rates.removeIf(x -> x.from >= day);
        w.rates.add(new Wages.Rate(w.rates.isEmpty() ? Math.min(first, Ui.today()) : day, r.monthly, r.pay, r.overtime, r.parts));
    }

    private void leave(Book.Worker old, boolean leaves) {
        Book.Worker w = new Book.Worker();
        w.id = old.id;
        w.name = old.name;
        w.phone = old.phone;
        w.site = old.site;
        w.order = old.order;
        w.rates.addAll(old.rates);
        w.left = leaves ? Ui.today() : 0;
        a.save(() -> a.store.save(w));
    }

    private static Book.Money money(long worker, int day, int kind, long amount, String note) {
        Book.Money m = new Book.Money();
        m.worker = worker;
        m.day = day;
        m.kind = kind;
        m.amount = amount;
        m.note = note;
        return m;
    }

    // ---- money

    void money(Book.Worker w, Book.Money old) {
        Sheet sheet = new Sheet(a, s(old == null ? R.string.give : R.string.edit_money));
        sheet.note(w.name + " · " + Ui.due(a, a.book().due(w)));
        EditText amount = sheet.amount(R.string.amount, old == null ? 0 : old.amount);
        int[] order = {Book.ADVANCE, Book.PAID, Book.BONUS, Book.CUT, Book.OLD};
        int count = old != null && old.kind == Book.OLD ? 5 : 4;
        String[] names = new String[count];
        int[] kind = {0}, day = {old == null ? Ui.today() : old.day};
        for (int i = 0; i < count; i++) {
            names[i] = s(Ui.kind(order[i]));
            if (old != null && order[i] == old.kind) kind[0] = i;
        }
        sheet.label(R.string.what_for);
        sheet.segments(2, names, kind[0], i -> kind[0] = i);
        sheet.label(R.string.date);
        TextView[] date = new TextView[1];
        date[0] = Ui.button(a, Ui.date(a, day[0], "EEE, d MMM yyyy"), false, () -> pickDay(day[0], d -> {
            day[0] = d;
            date[0].setText(Ui.date(a, d, "EEE, d MMM yyyy"));
        }));
        sheet.add(date[0], 6);
        EditText note = sheet.field(R.string.note, old == null ? "" : old.note, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        sheet.button(s(R.string.save), true, () -> {
            long paise = Text.paise(amount.getText().toString());
            if (paise <= 0) {
                Sheet.wrong(amount, R.string.need_amount);
                return;
            }
            Book.Money m = money(w.id, day[0], order[kind[0]], paise, note.getText().toString().trim());
            if (old != null) m.id = old.id;
            if (a.save(() -> a.store.save(m))) sheet.dismiss();
        });
        if (old != null) sheet.button(s(R.string.delete), false, () -> {
            sheet.dismiss();
            a.show(Sheet.ask(a, s(R.string.delete), s(Ui.kind(old.kind)) + ", " + Text.money(old.amount) + ", " + Ui.date(a, old.day, "d MMMM yyyy"), R.string.delete,
                () -> a.save(() -> a.store.delete(old))));
        });
        if (old == null) sheet.startWith(amount);
        a.show(sheet);
    }

    void settle(Book.Worker w) {
        long due = a.book().due(w);
        Sheet sheet = new Sheet(a, s(R.string.settle));
        sheet.note(due > 0 ? s(R.string.settle_text, Text.money(due), w.name) : due == 0 ? s(R.string.settle_nothing) : s(R.string.settle_advance, w.name, Text.money(-due)));
        boolean[] leaves = {false};
        if (due > 0) {
            if (w.left == 0) sheet.toggle(s(R.string.mark_left), s(R.string.left_more), false, on -> leaves[0] = on);
            sheet.button(s(R.string.settle_done, Text.money(due)), true, () -> {
                if (!a.save(() -> a.store.save(money(w.id, Ui.today(), Book.PAID, due, "")))) return;
                sheet.dismiss();
                if (leaves[0]) leave(w, true);
            });
        } else if (w.left == 0) {
            sheet.button(s(R.string.mark_left), false, () -> {
                sheet.dismiss();
                leave(w, true);
            });
        }
        a.show(sheet);
    }

    // ---- sharing

    void send(Book.Worker w, YearMonth month) {
        Paper paper = new Paper(a, a.book(), a.business());
        Sheet sheet = new Sheet(a, s(R.string.send));
        sheet.note(w.name + " · " + Ui.month(a, month));
        String number = Text.whatsApp(w.phone);
        if (number != null) sheet.row(s(R.string.send_whatsapp), w.phone, () -> {
            sheet.dismiss();
            whatsApp(number, paper.slipText(w, month));
        });
        sheet.row(s(R.string.send_pdf), s(R.string.send_pdf_more), () -> {
            sheet.dismiss();
            share(() -> paper.slip(w, month), "application/pdf");
        });
        sheet.row(s(R.string.send_text), null, () -> {
            sheet.dismiss();
            shareText(paper.slipText(w, month));
        });
        a.show(sheet);
    }

    /** Opens the chat with the worker. Only WhatsApp gets the text: without it, the user picks another app. */
    private void whatsApp(String number, String text) {
        Uri chat = Uri.parse("https://wa.me/" + number + "?text=" + Uri.encode(text));
        for (String app : new String[] {"com.whatsapp", "com.whatsapp.w4b"}) {
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, chat).setPackage(app));
                return;
            } catch (ActivityNotFoundException e) {
                // try the next one
            }
        }
        shareText(text);
    }

    private void shareText(String text) {
        a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null));
    }

    interface Maker {
        File make() throws IOException;
    }

    void share(Maker maker, String type) {
        try {
            File f = maker.make();
            Uri uri = Shared.uri(a, f);
            Intent send = new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, f.getName())
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri(f.getName(), uri));
            a.startActivity(Intent.createChooser(send, null));
        } catch (IOException | IllegalStateException e) {
            a.say(s(R.string.save_failed));
        }
    }

    // ---- sites

    private String siteName(long id) {
        Book.Site x = a.book().site(id);
        return x == null ? s(R.string.no_site) : x.name;
    }

    interface Picked {
        void site(long id);
    }

    void pickSite(long now, int none, Picked picked) {
        List<Book.Site> sites = a.book().sites;
        String[] names = new String[sites.size() + 1];
        names[0] = s(none);
        int chosen = 0;
        for (int i = 0; i < sites.size(); i++) {
            names[i + 1] = sites.get(i).name;
            if (sites.get(i).id == now) chosen = i + 1;
        }
        a.show(Sheet.choose(a, s(R.string.site), names, chosen, i -> picked.site(i == 0 ? 0 : sites.get(i - 1).id)));
    }

    void sites() {
        Sheet sheet = new Sheet(a, s(R.string.sites));
        if (a.book().sites.isEmpty()) sheet.note(s(R.string.sites_none));
        for (Book.Site x : a.book().sites) sheet.row(x.name, null, () -> {
            sheet.dismiss();
            site(x);
        });
        sheet.button(s(R.string.add_site), true, () -> {
            sheet.dismiss();
            site(null);
        });
        a.show(sheet);
    }

    private void site(Book.Site old) {
        Sheet sheet = new Sheet(a, s(old == null ? R.string.add_site : R.string.site));
        EditText name = sheet.field(R.string.site_name, old == null ? "" : old.name, NAME, 40);
        sheet.button(s(R.string.save), true, () -> {
            String called = name.getText().toString().trim();
            if (called.isEmpty()) Sheet.wrong(name, R.string.need_name);
            else if (a.save(() -> a.store.site(old == null ? 0 : old.id, called))) {
                sheet.dismiss();
                sites();
            }
        });
        if (old != null) sheet.button(s(R.string.delete), false, () -> {
            sheet.dismiss();
            a.show(Sheet.ask(a, old.name, s(R.string.delete_site_sure), R.string.delete, () -> {
                if (a.site == old.id) a.site = 0;
                a.save(() -> a.store.delete(old));
            }));
        });
        a.show(sheet);
    }

    // ---- order of the list

    void order() {
        Sheet sheet = new Sheet(a, s(R.string.order));
        List<Book.Worker> list = new ArrayList<>(a.book().workers);
        LinearLayout rows = Ui.column(a);
        sheet.add(rows, 4);
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            rows.removeAllViews();
            for (int i = 0; i < list.size(); i++) {
                int at = i;
                Book.Worker w = list.get(i);
                if (w.left != 0) continue;
                LinearLayout row = Ui.line(a);
                row.addView(Ui.text(a, w.name, 17, Look.now.text, 500), Ui.share());
                for (int step : new int[] {-1, 1}) {
                    int to = next(list, at, step);
                    View b = Ui.icon(a, step < 0 ? R.drawable.ic_up : R.drawable.ic_down, s(step < 0 ? R.string.move_up : R.string.move_down, w.name), Look.now.text, () -> {
                        list.set(at, list.get(to));
                        list.set(to, w);
                        show[0].run();
                    });
                    b.setEnabled(to >= 0);
                    b.setAlpha(to >= 0 ? 1 : 0.25f);
                    row.addView(b);
                }
                rows.addView(row);
            }
        };
        show[0].run();
        sheet.button(s(R.string.by_name), false, () -> {
            java.text.Collator names = java.text.Collator.getInstance(Ui.locale(a));
            list.sort((x, y) -> names.compare(x.name, y.name));
            show[0].run();
        });
        sheet.button(s(R.string.save), true, () -> {
            if (a.save(() -> a.store.order(list))) sheet.dismiss();
        });
        a.show(sheet);
    }

    /** The next worker up or down who hasn't left, or -1. */
    private static int next(List<Book.Worker> list, int at, int step) {
        for (int i = at + step; i >= 0 && i < list.size(); i += step) if (list.get(i).left == 0) return i;
        return -1;
    }

    // ---- settings

    void settings() {
        Sheet sheet = new Sheet(a, s(R.string.settings));
        String[] codes = {"", "en", "kn", "hi", "te", "ta", "ml", "mr", "gu", "bn", "pa", "or"};
        String[] languages = {s(R.string.like_phone), "English", "ಕನ್ನಡ", "हिन्दी", "తెలుగు", "தமிழ்", "മലയാളം", "मराठी", "ગુજરાતી", "বাংলা", "ਪੰਜਾਬੀ", "ଓଡ଼ିଆ"};
        String[] looks = {s(R.string.like_phone), s(R.string.light), s(R.string.dark)};
        int language = Math.max(0, List.of(codes).indexOf(a.prefs.getString("language", ""))), look = a.prefs.getInt("look", 0);
        String business = a.business();
        sheet.row(s(R.string.business), business.isEmpty() ? s(R.string.business_more) : business, () -> {
            sheet.dismiss();
            business();
        });
        sheet.row(s(R.string.sites), a.book().sites.isEmpty() ? s(R.string.sites_none) : Integer.toString(a.book().sites.size()), () -> {
            sheet.dismiss();
            sites();
        });
        sheet.row(s(R.string.language), languages[language], () -> {
            sheet.dismiss();
            a.show(Sheet.choose(a, s(R.string.language), languages, language, i -> {
                a.prefs.edit().putString("language", codes[i]).apply();
                a.recreate();
            }));
        });
        sheet.row(s(R.string.look), looks[look], () -> {
            sheet.dismiss();
            a.show(Sheet.choose(a, s(R.string.look), looks, look, i -> {
                a.prefs.edit().putInt("look", i).apply();
                a.recreate();
            }));
        });
        sheet.row(s(R.string.backup), s(R.string.backup_more), () -> {
            sheet.dismiss();
            a.pickFile(true);
        });
        sheet.row(s(R.string.restore), s(R.string.restore_more), () -> {
            sheet.dismiss();
            a.pickFile(false);
        });
        sheet.row(s(R.string.privacy), null, () -> {
            sheet.dismiss();
            Sheet p = new Sheet(a, s(R.string.privacy));
            p.note(s(R.string.privacy_text));
            a.show(p);
        });
        sheet.note("Lekka " + BuildConfig.VERSION_NAME + " · Sqube");
        a.show(sheet);
    }

    private void business() {
        Sheet sheet = new Sheet(a, s(R.string.business));
        sheet.note(s(R.string.business_more));
        EditText name = sheet.field(R.string.business, a.business(), NAME, 60);
        sheet.button(s(R.string.save), true, () -> {
            a.prefs.edit().putString("business", name.getText().toString().trim()).apply();
            sheet.dismiss();
        });
        a.show(sheet);
    }
}
