package com.sqube.lekka;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Works out what days of work are worth. Money is in paise, work in hundredths of a day, overtime in minutes. */
final class Wages {
    static final int FULL = 100, HALF = 50;

    private Wages() {}

    /** What a worker gets from one day on. */
    static final class Rate {
        final int from;
        final boolean monthly;
        final long pay, overtime;
        /** A monthly salary is divided by this many days. 0 stands for the days in that month. */
        final int parts;

        Rate(int from, boolean monthly, long pay, long overtime, int parts) {
            this.from = from;
            this.monthly = monthly;
            this.pay = pay;
            this.overtime = overtime;
            this.parts = parts;
        }

        boolean same(Rate r) {
            return monthly == r.monthly && pay == r.pay && overtime == r.overtime && (!monthly || parts == r.parts);
        }
    }

    /** One marked day. A paid holiday counts as work but was not worked. */
    static final class Day {
        final int day, units, overtime;
        final boolean holiday;
        final long site;

        Day(int day, int units, int overtime, boolean holiday, long site) {
            this.day = day;
            this.units = units;
            this.overtime = overtime;
            this.holiday = holiday;
            this.site = site;
        }
    }

    static final class Sum {
        int units, overtime;
        long wage, extra;

        long earned() {
            return wage + extra;
        }
    }

    /** The place in the list of the rate for a day. Days before the first rate use the first one. */
    static int rateOn(List<Rate> rates, int day) {
        int at = 0;
        for (int i = 1; i < rates.size(); i++) if (rates.get(i).from <= day) at = i;
        return at;
    }

    /**
     * Adds up days. Each month is rounded once to a whole rupee, not each day, so a full month
     * is exactly the salary and months can be added without small differences.
     */
    static Sum sum(Collection<Day> days, List<Rate> rates) {
        Sum sum = new Sum();
        Map<Long, long[]> parts = new HashMap<>();
        for (Day d : days) {
            LocalDate date = LocalDate.ofEpochDay(d.day);
            int rate = rateOn(rates, d.day);
            long key = (date.getYear() * 12L + date.getMonthValue()) * 10000 + rate;
            long[] part = parts.computeIfAbsent(key, k -> new long[] {0, 0, rate, date.lengthOfMonth()});
            part[0] += d.units;
            part[1] += d.overtime;
            sum.units += d.units;
            sum.overtime += d.overtime;
        }
        for (long[] part : parts.values()) {
            Rate r = rates.get((int) part[2]);
            long over = !r.monthly ? 1 : r.parts == 0 ? part[3] : r.parts;
            sum.wage += rupees(part[0] * r.pay, FULL * over);
            sum.extra += rupees(part[1] * r.overtime, 60);
        }
        return sum;
    }

    /** a / b in paise, rounded to a whole rupee. */
    private static long rupees(long a, long b) {
        b *= 100;
        return (2 * a + b) / (2 * b) * 100;
    }
}
