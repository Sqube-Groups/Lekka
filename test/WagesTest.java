package com.sqube.lekka;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class WagesTest {
    static int day(int y, int m, int d) {
        return (int) LocalDate.of(y, m, d).toEpochDay();
    }

    static Wages.Day work(int day, int units, int overtime) {
        return new Wages.Day(day, units, overtime, false, 0);
    }

    static List<Wages.Day> month(YearMonth m, int units) {
        List<Wages.Day> list = new ArrayList<>();
        for (int d = 1; d <= m.lengthOfMonth(); d++) list.add(work((int) m.atDay(d).toEpochDay(), units, 0));
        return list;
    }

    @Test public void daily() {
        List<Wages.Rate> rate = List.of(new Wages.Rate(0, false, 70000, 9000, 0));
        Wages.Sum s = Wages.sum(List.of(work(day(2026, 12, 1), 100, 0), work(day(2026, 12, 2), 50, 0), work(day(2026, 12, 3), 0, 0),
            work(day(2026, 12, 4), 150, 150)), rate);
        assertEquals(300, s.units);
        assertEquals(210000, s.wage);
        assertEquals(22500, s.extra); // 2.5 hours at ₹90
    }

    /** A full month is exactly the salary, whatever its length. */
    @Test public void fullMonths() {
        List<Wages.Rate> rate = List.of(new Wages.Rate(0, true, 1700000, 0, 0));
        for (int m = 1; m <= 12; m++) assertEquals(1700000, Wages.sum(month(YearMonth.of(2027, m), 100), rate).wage);
        assertEquals(850000, Wages.sum(month(YearMonth.of(2028, 2), 50), rate).wage);
    }

    @Test public void dividedBy26() {
        List<Wages.Rate> rate = List.of(new Wages.Rate(0, true, 1300000, 0, 26));
        assertEquals(500000, Wages.sum(month(YearMonth.of(2026, 12), 100).subList(0, 10), rate).wage);
    }

    @Test public void roundsOnceAMonth() {
        List<Wages.Rate> rate = List.of(new Wages.Rate(0, false, 62500, 0, 0));
        assertEquals(31300, Wages.sum(List.of(work(day(2026, 12, 1), 50, 0)), rate).wage); // ₹312.50
        assertEquals(62500, Wages.sum(List.of(work(day(2026, 12, 1), 50, 0), work(day(2026, 12, 2), 50, 0)), rate).wage);
    }

    /** A rise doesn't change what older days were worth. */
    @Test public void newRate() {
        List<Wages.Rate> rates = List.of(new Wages.Rate(day(2026, 11, 1), false, 60000, 0, 0), new Wages.Rate(day(2026, 12, 15), false, 70000, 0, 0));
        assertEquals(130000, Wages.sum(List.of(work(day(2026, 12, 14), 100, 0), work(day(2026, 12, 15), 100, 0)), rates).wage);
        assertEquals("before the first rate", 0, Wages.rateOn(rates, day(2026, 1, 1)));
        assertEquals(1, Wages.rateOn(rates, day(2027, 1, 1)));
    }
}
