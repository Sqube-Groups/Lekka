package com.sqube.lekka;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.time.YearMonth;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Test;

public class BookTest {
    private static final YearMonth NOV = YearMonth.of(2026, 11), DEC = YearMonth.of(2026, 12);
    private final Book book = new Book();
    private Book.Worker w;

    private static int day(int m, int d) {
        return WagesTest.day(2026, m, d);
    }

    private void mark(int day, int units, long site) {
        book.daysOf(w.id).put(day, new Wages.Day(day, units, 0, false, site));
        book.changed(w.id);
    }

    private void money(int day, int kind, long amount) {
        Book.Money m = new Book.Money();
        m.id = book.money.size() + 1;
        m.worker = w.id;
        m.day = day;
        m.kind = kind;
        m.amount = amount;
        m.note = "a \"note\", ಕನ್ನಡ";
        book.money.add(m);
        book.changed(w.id);
    }

    @Before public void fill() {
        book.sites.add(new Book.Site(1, "Site A"));
        book.sites.add(new Book.Site(2, "Site B"));
        w = new Book.Worker();
        w.id = 7;
        w.name = "Guest";
        w.site = 1;
        w.rates.add(new Wages.Rate(day(11, 1), false, 70000, 0, 0));
        book.workers.add(w);
        mark(day(11, 30), 100, 1);
        mark(day(12, 1), 100, 1);
        mark(day(12, 2), 150, 2);
        money(day(11, 5), Book.OLD, 50000);
        money(day(12, 1), Book.ADVANCE, 100000);
        money(day(12, 2), Book.BONUS, 20000);
        money(day(12, 3), Book.CUT, 5000);
        money(day(12, 4), Book.PAID, 30000);
    }

    @Test public void account() {
        Book.Account a = book.account(w, DEC);
        assertEquals(120000, a.before); // 500 old and 700 earned
        assertEquals(175000, a.work.earned());
        assertEquals(180000, a.balance); // 1200 + 1750 + 200 - 50 - 1000 - 300
        assertEquals("the last month ends where the account stands", a.balance, book.due(w));
        assertEquals("a month begins where the one before ended", a.before, book.account(w, NOV).balance);
    }

    @Test public void balanceFollowsChanges() {
        long before = book.due(w);
        mark(day(12, 5), 100, 1);
        assertEquals(before + 70000, book.due(w));
        money(day(12, 5), Book.PAID, book.due(w));
        assertEquals(0, book.due(w));
    }

    @Test public void sites() {
        assertEquals(70000, book.work(w, DEC, 1).earned());
        assertEquals(105000, book.work(w, DEC, 2).earned());
        assertEquals(1, book.active(DEC, 2).size());
        assertEquals(0, book.active(NOV, 2).size());
        assertEquals("marked there that day", 1, book.on(day(12, 2), 2).size());
        assertEquals("works at A now", 0, book.on(day(12, 9), 2).size());
    }

    @Test public void leaving() {
        w.left = day(12, 2);
        assertEquals(1, book.on(day(12, 2), 0).size());
        assertEquals(0, book.on(day(12, 3), 0).size());
    }

    @Test public void copyComesBackTheSame() throws JSONException {
        String text = book.write();
        Book back = Book.read(text);
        assertEquals(text, back.write());
        assertEquals(book.due(w), back.due(back.worker(7)));
    }

    @Test public void damagedCopies() {
        String good = book.write();
        bad("");
        bad("[]");
        bad("{\"app\":\"other\"}");
        bad(good.substring(0, good.length() / 2));
        bad(changed(good, "\"version\":1", "\"version\":2"));
        bad(changed(good, "\"worker\":7", "\"worker\":8"));
        bad(changed(good, "\"kind\":4", "\"kind\":9"));
        bad(changed(good, "\"amount\":50000", "\"amount\":-50000"));
        bad(changed(good, "\"name\":\"Guest\"", "\"name\":\"\""));
        bad(changed(good, "\"site\":1", "\"site\":5"));
    }

    private static String changed(String s, String from, String to) {
        String out = s.replace(from, to);
        if (out.equals(s)) throw new AssertionError(from + " is not in the copy");
        return out;
    }

    private static void bad(String text) {
        assertThrows(JSONException.class, () -> Book.read(text));
    }
}
