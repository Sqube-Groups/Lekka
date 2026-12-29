package com.sqube.lekka;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything the user has written down: sites, workers, days and money. Kept in memory, saved by {@link Store}. */
final class Book {
    /** Kinds of money. PAID and ADVANCE lower what is due, BONUS and OLD raise it, CUT lowers it. */
    static final int PAID = 0, ADVANCE = 1, BONUS = 2, CUT = 3, OLD = 4;
    static final long MOST = 1_00_00_000_00L; // one crore rupees, in paise

    static final class Site {
        final long id;
        final String name;

        Site(long id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    static final class Worker {
        long id, site;
        String name = "", phone = "";
        /** Place in the list. */
        int order;
        /** The day the worker left, or 0. */
        int left;
        List<Wages.Rate> rates = new ArrayList<>();

        Wages.Rate rate() {
            return rates.get(rates.size() - 1);
        }
    }

    static final class Money {
        long id, worker, amount;
        int day, kind;
        String note = "";

        long effect() {
            return kind == BONUS || kind == OLD ? amount : -amount;
        }
    }

    /** One worker's account for one month. */
    static final class Account {
        Wages.Sum work;
        long before, bonus, cut, advance, paid, balance;
    }

    final List<Site> sites = new ArrayList<>();
    final List<Worker> workers = new ArrayList<>();
    final Map<Long, TreeMap<Integer, Wages.Day>> days = new HashMap<>();
    final List<Money> money = new ArrayList<>();
    private final Map<Long, Long> due = new HashMap<>();

    Site site(long id) {
        for (Site s : sites) if (s.id == id) return s;
        return null;
    }

    Worker worker(long id) {
        for (Worker w : workers) if (w.id == id) return w;
        return null;
    }

    TreeMap<Integer, Wages.Day> daysOf(long worker) {
        return days.computeIfAbsent(worker, k -> new TreeMap<>());
    }

    /** Workers on a site (0 for all) who had not left by that day, plus those who were marked on it. */
    List<Worker> on(int day, long site) {
        List<Worker> list = new ArrayList<>();
        for (Worker w : workers) {
            Wages.Day d = daysOf(w.id).get(day);
            boolean here = site == 0 || (d != null ? d.site : w.site) == site;
            if (here && (d != null || w.left == 0 || day <= w.left)) list.add(w);
        }
        return list;
    }

    /** Forget the worked-out balance of a worker after a change. */
    void changed(long worker) {
        due.remove(worker);
    }

    /** What is still to be paid today. Below zero: the worker has taken more than was earned. */
    long due(Worker w) {
        return due.computeIfAbsent(w.id, k -> until(w, Integer.MAX_VALUE));
    }

    private long until(Worker w, int end) {
        long sum = Wages.sum(daysOf(w.id).headMap(end, true).values(), w.rates).earned();
        for (Money m : money) if (m.worker == w.id && m.day <= end) sum += m.effect();
        return sum;
    }

    Wages.Sum work(Worker w, YearMonth month, long site) {
        Collection<Wages.Day> in = daysOf(w.id).subMap(first(month), true, last(month), true).values();
        if (site != 0) {
            List<Wages.Day> here = new ArrayList<>();
            for (Wages.Day d : in) if (d.site == site) here.add(d);
            in = here;
        }
        return Wages.sum(in, w.rates);
    }

    Account account(Worker w, YearMonth month) {
        Account a = new Account();
        a.before = until(w, first(month) - 1);
        a.work = work(w, month, 0);
        for (Money m : moneyOf(w.id, month)) {
            if (m.kind == PAID) a.paid += m.amount;
            else if (m.kind == ADVANCE) a.advance += m.amount;
            else if (m.kind == CUT) a.cut += m.amount;
            else if (m.kind == BONUS) a.bonus += m.amount;
            else a.before += m.amount; // an old balance belongs to the time before
        }
        a.balance = a.before + a.work.earned() + a.bonus - a.cut - a.advance - a.paid;
        return a;
    }

    /** Newest first. */
    List<Money> moneyOf(long worker, YearMonth month) {
        List<Money> list = new ArrayList<>();
        for (Money m : money) if (m.worker == worker && m.day >= first(month) && m.day <= last(month)) list.add(m);
        list.sort((a, b) -> a.day != b.day ? Integer.compare(b.day, a.day) : Long.compare(b.id, a.id));
        return list;
    }

    /** Workers with a marked day or money in the month. With a site, only its marked days count. */
    List<Worker> active(YearMonth month, long site) {
        List<Worker> list = new ArrayList<>();
        for (Worker w : workers) {
            boolean found = site == 0 && !moneyOf(w.id, month).isEmpty();
            for (Wages.Day d : daysOf(w.id).subMap(first(month), true, last(month), true).values()) found |= site == 0 || d.site == site;
            if (found) list.add(w);
        }
        return list;
    }

    static int first(YearMonth m) {
        return (int) m.atDay(1).toEpochDay();
    }

    static int last(YearMonth m) {
        return (int) m.atEndOfMonth().toEpochDay();
    }

    // ---- the copy the user can save

    String write() {
        try {
            JSONArray s = new JSONArray(), w = new JSONArray(), p = new JSONArray();
            for (Site x : sites) s.put(new JSONObject().put("id", x.id).put("name", x.name));
            for (Worker x : workers) {
                JSONArray rates = new JSONArray(), marks = new JSONArray();
                for (Wages.Rate r : x.rates) rates.put(new JSONArray().put(r.from).put(r.monthly ? 1 : 0).put(r.pay).put(r.overtime).put(r.parts));
                for (Wages.Day d : daysOf(x.id).values()) marks.put(new JSONArray().put(d.day).put(d.units).put(d.overtime).put(d.holiday ? 1 : 0).put(d.site));
                w.put(new JSONObject().put("id", x.id).put("name", x.name).put("phone", x.phone).put("site", x.site)
                    .put("order", x.order).put("left", x.left).put("rates", rates).put("days", marks));
            }
            for (Money x : money) p.put(new JSONObject().put("id", x.id).put("worker", x.worker).put("day", x.day)
                .put("kind", x.kind).put("amount", x.amount).put("note", x.note));
            return new JSONObject().put("app", "lekka").put("version", 1).put("sites", s).put("workers", w).put("money", p).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads a copy. Anything that doesn't fit makes the whole copy invalid, so that nothing is lost without a word. */
    static Book read(String text) throws JSONException {
        JSONObject all = new JSONObject(text);
        need(all.getString("app").equals("lekka") && all.getInt("version") == 1);
        Book b = new Book();
        Set<Long> ids = new HashSet<>();
        JSONArray list = all.getJSONArray("sites");
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Site s = new Site(o.getLong("id"), o.getString("name"));
            need(s.id > 0 && ids.add(s.id) && !s.name.isEmpty());
            b.sites.add(s);
        }
        list = all.getJSONArray("workers");
        ids.clear();
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Worker w = new Worker();
            w.id = o.getLong("id");
            w.name = o.getString("name");
            w.phone = o.getString("phone");
            w.site = o.getLong("site");
            w.order = o.getInt("order");
            w.left = o.getInt("left");
            need(w.id > 0 && ids.add(w.id) && !w.name.isEmpty() && (w.site == 0 || b.site(w.site) != null) && (w.left == 0 || day(w.left)));
            JSONArray rates = o.getJSONArray("rates"), marks = o.getJSONArray("days");
            need(rates.length() > 0);
            for (int j = 0; j < rates.length(); j++) {
                JSONArray r = rates.getJSONArray(j);
                Wages.Rate rate = new Wages.Rate(r.getInt(0), r.getInt(1) == 1, r.getLong(2), r.getLong(3), r.getInt(4));
                need(day(rate.from) && amount(rate.pay) && amount(rate.overtime) && rate.parts >= 0 && rate.parts <= 31);
                need(w.rates.isEmpty() || w.rate().from < rate.from);
                w.rates.add(rate);
            }
            TreeMap<Integer, Wages.Day> days = b.daysOf(w.id);
            for (int j = 0; j < marks.length(); j++) {
                JSONArray d = marks.getJSONArray(j);
                Wages.Day mark = new Wages.Day(d.getInt(0), d.getInt(1), d.getInt(2), d.getInt(3) == 1, d.getLong(4));
                need(day(mark.day) && mark.units >= 0 && mark.units <= 300 && mark.overtime >= 0 && mark.overtime <= 24 * 60);
                need((mark.site == 0 || b.site(mark.site) != null) && days.put(mark.day, mark) == null);
            }
            b.workers.add(w);
        }
        list = all.getJSONArray("money");
        Set<Long> moneyIds = new HashSet<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Money m = new Money();
            m.id = o.getLong("id");
            m.worker = o.getLong("worker");
            m.day = o.getInt("day");
            m.kind = o.getInt("kind");
            m.amount = o.getLong("amount");
            m.note = o.getString("note");
            need(m.id > 0 && moneyIds.add(m.id) && ids.contains(m.worker) && day(m.day) && m.kind >= PAID && m.kind <= OLD && amount(m.amount));
            b.money.add(m);
        }
        b.workers.sort((x, y) -> Integer.compare(x.order, y.order));
        return b;
    }

    private static boolean amount(long paise) {
        return paise >= 0 && paise <= MOST;
    }

    /** Between the years 2000 and 2100. */
    private static boolean day(int day) {
        return day >= LocalDate.of(2000, 1, 1).toEpochDay() && day < LocalDate.of(2100, 1, 1).toEpochDay();
    }

    private static void need(boolean ok) throws JSONException {
        if (!ok) throw new JSONException("not a valid copy");
    }
}
