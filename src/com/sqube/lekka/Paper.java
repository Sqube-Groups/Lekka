package com.sqube.lekka;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** The slip for one worker and the register for a month, as PDF, text or a table for Excel. */
final class Paper {
    private static final int INK = 0xFF141A2B, SOFT = 0xFF5A6275, LINE = 0xFFC9CFDD, BLUE = 0xFF1D3FBB, PALE = 0xFFEEF1F9;
    private final Context c;
    private final Book book;
    private final String business;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private Canvas canvas;

    Paper(Context c, Book book, String business) {
        this.c = c;
        this.book = book;
        this.business = business;
    }

    // ---- slip

    String slipText(Book.Worker w, YearMonth month) {
        StringBuilder s = new StringBuilder();
        if (!business.isEmpty()) s.append('*').append(business).append("*\n");
        s.append(c.getString(R.string.slip_title)).append(" · ").append(Ui.month(c, month)).append('\n').append(w.name).append("\n\n");
        String[][] lines = lines(w, month);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i][0] + ": " + lines[i][1];
            s.append(i == lines.length - 1 ? "*" + line + "*" : line).append('\n');
        }
        return s.toString().trim();
    }

    /** What the account of the month is made of. The last line is the balance. */
    private String[][] lines(Book.Worker w, YearMonth month) {
        Book.Account a = book.account(w, month);
        java.util.ArrayList<String[]> l = new java.util.ArrayList<>();
        l.add(new String[] {c.getString(R.string.days), Text.parts(a.work.units)});
        if (a.work.overtime > 0) l.add(new String[] {c.getString(R.string.overtime), c.getString(R.string.hours, Text.hours(a.work.overtime))});
        if (a.before != 0) l.add(new String[] {c.getString(R.string.before), Text.money(a.before)});
        l.add(new String[] {c.getString(R.string.wages), Text.money(a.work.wage)});
        if (a.work.extra != 0) l.add(new String[] {c.getString(R.string.overtime_pay), Text.money(a.work.extra)});
        if (a.bonus != 0) l.add(new String[] {c.getString(R.string.k_bonus), Text.money(a.bonus)});
        if (a.cut != 0) l.add(new String[] {c.getString(R.string.k_cut), Text.money(-a.cut)});
        if (a.advance != 0) l.add(new String[] {c.getString(R.string.k_advance), Text.money(-a.advance)});
        if (a.paid != 0) l.add(new String[] {c.getString(R.string.k_paid), Text.money(-a.paid)});
        l.add(new String[] {c.getString(a.balance < 0 ? R.string.advance_left : R.string.balance), Text.money(Math.abs(a.balance))});
        return l.toArray(new String[0][]);
    }

    /** Half an A4 page, easy to read on a phone. */
    File slip(Book.Worker w, YearMonth month) throws IOException {
        PdfDocument pdf = new PdfDocument();
        try {
            int wide = 420, high = 595, left = 32, right = wide - 32;
            PdfDocument.Page page = page(pdf, wide, high);
            float y = 48;
            if (!business.isEmpty()) {
                y = 44;
                write(fit(business, right - left, 17, 600), left, y, 17, INK, 600, Paint.Align.LEFT);
                y += 20;
            }
            write(c.getString(R.string.slip_title) + " · " + Ui.month(c, month), left, y, 11, SOFT, 400, Paint.Align.LEFT);
            line(left, y + 11, right, BLUE, 1.5f);
            y += 34;
            write(fit(w.name, 220, 15, 600), left, y, 15, INK, 600, Paint.Align.LEFT);
            write(Ui.pay(c, w.rate()), right, y, 11, SOFT, 400, Paint.Align.RIGHT);
            y += 14;

            // the calendar
            float cell = (right - left) / 7f, tall = 27;
            Map<Integer, Wages.Day> days = book.daysOf(w.id);
            for (int i = 0; i < 7; i++) write(weekday(i), left + cell * (i + 0.5f), y + 10, 8, SOFT, 500, Paint.Align.CENTER);
            y += 16;
            int shift = month.atDay(1).getDayOfWeek().getValue() % 7;
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                int at = d - 1 + shift;
                float x = left + cell * (at % 7), top = y + tall * (at / 7);
                Wages.Day mark = days.get(Book.first(month) + d - 1);
                box(x + 1, top + 1, cell - 2, tall - 2, mark == null ? 0xFFFFFFFF : PALE);
                write(Integer.toString(d), x + 5, top + 10, 7, SOFT, 400, Paint.Align.LEFT);
                if (mark == null) continue;
                write(sign(mark), x + cell / 2, top + 19, 12, mark.units == 0 ? 0xFFB3261E : INK, 600, Paint.Align.CENTER);
                if (mark.overtime > 0) write("+" + Text.hours(mark.overtime), x + cell - 4, top + 10, 6.5f, BLUE, 500, Paint.Align.RIGHT);
            }
            y += tall * ((shift + month.lengthOfMonth() + 6) / 7) + 10;
            write(legend() + "   +1 " + c.getString(R.string.overtime_h), left, y, 7, SOFT, 400, Paint.Align.LEFT);
            y += 10;

            String[][] lines = lines(w, month);
            for (int i = 0; i < lines.length; i++) {
                boolean end = i == lines.length - 1;
                if (end) box(left, y + 3, right - left, 25, PALE);
                y += end ? 20 : 17;
                write(lines[i][0], left + (end ? 8 : 0), y, end ? 13 : 11, end ? INK : SOFT, end ? 600 : 400, Paint.Align.LEFT);
                write(lines[i][1], right - (end ? 8 : 0), y, end ? 14 : 11, INK, 600, Paint.Align.RIGHT);
                if (i < lines.length - 2) line(left, y + 5, right, LINE, 0.5f);
            }
            y += 30;

            List<Book.Money> money = book.moneyOf(w.id, month);
            for (int i = money.size() - 1; i >= 0; i--) {
                if (y > high - 60) {
                    pdf.finishPage(page);
                    page = page(pdf, wide, high);
                    y = 48;
                }
                Book.Money m = money.get(i);
                String what = Ui.date(c, m.day, "d MMM") + "   " + c.getString(Ui.kind(m.kind)) + (m.note.isEmpty() ? "" : " · " + m.note);
                write(fit(what, right - left - 80, 9, 400), left, y, 9, SOFT, 400, Paint.Align.LEFT);
                write(Text.money(m.effect()), right, y, 9, INK, 500, Paint.Align.RIGHT);
                y += 14;
            }
            line(right - 120, high - 40, right, SOFT, 0.5f);
            write(c.getString(R.string.signature), right - 60, high - 29, 8, SOFT, 400, Paint.Align.CENTER);
            pdf.finishPage(page);
            return save(pdf, w.name, month);
        } finally {
            pdf.close();
        }
    }

    // ---- register

    /** A4 on its side, one line for each worker and one column for each day. */
    File register(YearMonth month, long site) throws IOException {
        List<Book.Worker> workers = book.active(month, site);
        PdfDocument pdf = new PdfDocument();
        try {
            int wide = 842, high = 595, left = 26, right = wide - 26, days = month.lengthOfMonth();
            float row = 18, cell = 13.4f;
            String[] heads = site == 0 ? new String[] {c.getString(R.string.days), c.getString(R.string.overtime_h), c.getString(R.string.earned), c.getString(R.string.paid), c.getString(R.string.balance)}
                : new String[] {c.getString(R.string.days), c.getString(R.string.overtime_h), c.getString(R.string.earned)};
            float[] widths = {34, 34, 60, 60, 62};
            float first = right;
            for (int i = 0; i < heads.length; i++) first -= widths[i];
            float grid = first - days * cell - 4;
            long units = 0, overtime = 0, earned = 0, paid = 0, balance = 0;
            int pages = Math.max(1, (workers.size() + 1 + 23) / 24), at = 0; // the sums need a line too
            for (int p = 1; p <= pages; p++) {
                PdfDocument.Page page = page(pdf, wide, high);
                write(fit(title(site), 500, 15, 600), left, 40, 15, INK, 600, Paint.Align.LEFT);
                write(c.getString(R.string.register_title) + " · " + Ui.month(c, month), left, 56, 10, SOFT, 400, Paint.Align.LEFT);
                write(p + " / " + pages, right, 40, 9, SOFT, 400, Paint.Align.RIGHT);
                float y = 68;
                box(left, y, right - left, 20, BLUE);
                write(c.getString(R.string.worker), left + 5, y + 13, 8, 0xFFFFFFFF, 600, Paint.Align.LEFT);
                for (int d = 1; d <= days; d++) write(Integer.toString(d), grid + (d - 0.5f) * cell, y + 13, 7, 0xFFFFFFFF, 500, Paint.Align.CENTER);
                float x = first;
                for (int i = 0; i < heads.length; i++) write(fit(heads[i], widths[i] - 4, 7.5f, 600), (x += widths[i]) - 4, y + 13, 7.5f, 0xFFFFFFFF, 600, Paint.Align.RIGHT);
                y += 20;
                for (int n = 0; n < 24 && at < workers.size(); n++, at++, y += row) {
                    Book.Worker w = workers.get(at);
                    if (n % 2 == 1) box(left, y, right - left, row, PALE);
                    write(fit((at + 1) + ". " + w.name, grid - left - 10, 9, 500), left + 5, y + 12, 9, INK, 500, Paint.Align.LEFT);
                    for (int d = 1; d <= days; d++) {
                        Wages.Day mark = book.daysOf(w.id).get(Book.first(month) + d - 1);
                        if (mark != null && (site == 0 || mark.site == site)) write(sign(mark), grid + (d - 0.5f) * cell, y + 12, 7.5f, mark.units == 0 ? 0xFFB3261E : INK, 500, Paint.Align.CENTER);
                    }
                    Wages.Sum sum = book.work(w, month, site);
                    Book.Account a = book.account(w, month);
                    long given = a.paid + a.advance;
                    sums(first, y, heads.length, widths, 500, sum.units, sum.overtime, sum.earned() + (site == 0 ? a.bonus - a.cut : 0), given, a.balance);
                    units += sum.units;
                    overtime += sum.overtime;
                    earned += sum.earned() + (site == 0 ? a.bonus - a.cut : 0);
                    paid += given;
                    balance += a.balance;
                    line(left, y + row, right, LINE, 0.4f);
                }
                if (p == pages) {
                    write(c.getString(R.string.total), left + 5, y + 13, 9, INK, 600, Paint.Align.LEFT);
                    sums(first, y + 1, heads.length, widths, 600, units, overtime, earned, paid, balance);
                    line(left, y + row + 2, right, INK, 0.8f);
                }
                write(legend() + (site == 0 ? "   ·   " + c.getString(R.string.register_note) : ""), left, high - 24, 7.5f, SOFT, 400, Paint.Align.LEFT);
                pdf.finishPage(page);
            }
            return save(pdf, c.getString(R.string.register_title), month);
        } finally {
            pdf.close();
        }
    }

    private void sums(float x, float y, int count, float[] widths, int weight, long units, long overtime, long... money) {
        for (int i = 0; i < count; i++) {
            String s = i == 0 ? Text.parts(units) : i == 1 ? overtime == 0 ? "–" : Text.hours((int) overtime) : Text.money(money[i - 2]);
            write(s, (x += widths[i]) - 4, y + 12, 8, INK, weight, Paint.Align.RIGHT);
        }
    }

    /** The same as a table for Excel or Google Sheets. */
    File table(YearMonth month, long site) throws IOException {
        StringBuilder s = new StringBuilder("\uFEFF"); // tells Excel that this is UTF-8
        s.append(Text.cell(c.getString(R.string.worker)));
        for (int d = 1; d <= month.lengthOfMonth(); d++) s.append(',').append(month.atDay(d));
        for (int h : new int[] {R.string.days, R.string.overtime_h, R.string.earned}) s.append(',').append(Text.cell(c.getString(h)));
        if (site == 0) for (int h : new int[] {R.string.paid, R.string.balance}) s.append(',').append(Text.cell(c.getString(h)));
        for (Book.Worker w : book.active(month, site)) {
            s.append("\r\n").append(Text.cell(w.name));
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                Wages.Day mark = book.daysOf(w.id).get(Book.first(month) + d - 1);
                s.append(',');
                if (mark != null && (site == 0 || mark.site == site)) s.append(mark.units / 100.0);
            }
            Wages.Sum sum = book.work(w, month, site);
            Book.Account a = book.account(w, month);
            s.append(',').append(sum.units / 100.0).append(',').append(sum.overtime / 60.0).append(',').append(rupees(sum.earned() + (site == 0 ? a.bonus - a.cut : 0)));
            if (site == 0) s.append(',').append(rupees(a.paid + a.advance)).append(',').append(rupees(a.balance));
        }
        File f = file(c.getString(R.string.register_title), month, ".csv");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(s.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    private static String rupees(long paise) {
        return java.math.BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString();
    }

    // ---- parts

    private String title(long site) {
        String s = site == 0 ? "" : book.site(site).name;
        return business.isEmpty() ? s.isEmpty() ? "Lekka" : s : s.isEmpty() ? business : business + " · " + s;
    }

    private String sign(Wages.Day d) {
        return d.holiday ? "H" : d.units == 0 ? "A" : d.units == Wages.FULL ? "P" : Text.parts(d.units);
    }

    private String legend() {
        return "P " + c.getString(R.string.present) + "   0.5 " + c.getString(R.string.half) + "   A " + c.getString(R.string.absent) + "   H " + c.getString(R.string.holiday);
    }

    /** Sunday first, as calendars in India have it. */
    private String weekday(int i) {
        return java.time.DayOfWeek.of(i == 0 ? 7 : i).getDisplayName(java.time.format.TextStyle.SHORT, Ui.locale(c));
    }

    private PdfDocument.Page page(PdfDocument pdf, int wide, int high) {
        PdfDocument.Page p = pdf.startPage(new PdfDocument.PageInfo.Builder(wide, high, pdf.getPages().size() + 1).create());
        canvas = p.getCanvas();
        return p;
    }

    private void write(String s, float x, float y, float size, int colour, int weight, Paint.Align align) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(align);
        paint.setTextSize(size);
        paint.setColor(colour);
        paint.setTypeface(Look.font(c, weight));
        canvas.drawText(s, x, y, paint);
    }

    /** Cuts a text that is too long. */
    private String fit(String s, float wide, float size, int weight) {
        paint.setTextSize(size);
        paint.setTypeface(Look.font(c, weight));
        if (paint.measureText(s) <= wide) return s;
        return s.substring(0, paint.breakText(s, true, wide - paint.measureText("…"), null)) + "…";
    }

    private void line(float x, float y, float to, int colour, float thick) {
        paint.setColor(colour);
        paint.setStrokeWidth(thick);
        canvas.drawLine(x, y, to, y, paint);
    }

    private void box(float x, float y, float w, float h, int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        canvas.drawRoundRect(x, y, x + w, y + h, 3, 3, paint);
    }

    private File file(String name, YearMonth month, String end) {
        String safe = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
        return new File(Shared.folder(c), (safe.length() > 40 ? safe.substring(0, 40) : safe) + " " + month + end);
    }

    private File save(PdfDocument pdf, String name, YearMonth month) throws IOException {
        File f = file(name, month, ".pdf");
        try (FileOutputStream out = new FileOutputStream(f)) {
            pdf.writeTo(out);
        }
        return f;
    }
}
