package com.sqube.lekka;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.Collection;
import java.util.List;

/** Saves the book in a database on the phone. Each change is written before it is shown. */
final class Store extends SQLiteOpenHelper {
    private static Store only;
    Book book = new Book();

    static synchronized Store get(Context c) {
        if (only == null) {
            Store s = new Store(c.getApplicationContext());
            s.load();
            only = s;
        }
        return only;
    }

    private Store(Context c) {
        super(c, "lekka.db", null, 1);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE sites (id INTEGER PRIMARY KEY, name TEXT NOT NULL)");
        db.execSQL("CREATE TABLE workers (id INTEGER PRIMARY KEY, name TEXT NOT NULL, phone TEXT NOT NULL, site INTEGER NOT NULL, place INTEGER NOT NULL, gone INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE rates (worker INTEGER NOT NULL REFERENCES workers ON DELETE CASCADE, since INTEGER NOT NULL, monthly INTEGER NOT NULL, pay INTEGER NOT NULL, overtime INTEGER NOT NULL, parts INTEGER NOT NULL, PRIMARY KEY (worker, since))");
        db.execSQL("CREATE TABLE days (worker INTEGER NOT NULL REFERENCES workers ON DELETE CASCADE, day INTEGER NOT NULL, units INTEGER NOT NULL, overtime INTEGER NOT NULL, holiday INTEGER NOT NULL, site INTEGER NOT NULL, PRIMARY KEY (worker, day)) WITHOUT ROWID");
        db.execSQL("CREATE TABLE money (id INTEGER PRIMARY KEY, worker INTEGER NOT NULL REFERENCES workers ON DELETE CASCADE, day INTEGER NOT NULL, kind INTEGER NOT NULL, amount INTEGER NOT NULL, note TEXT NOT NULL)");
        db.execSQL("CREATE INDEX money_worker ON money (worker)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {}

    private void load() {
        Book b = new Book();
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT id, name FROM sites ORDER BY id", null)) {
            while (c.moveToNext()) b.sites.add(new Book.Site(c.getLong(0), c.getString(1)));
        }
        try (Cursor c = db.rawQuery("SELECT id, name, phone, site, place, gone FROM workers ORDER BY place, id", null)) {
            while (c.moveToNext()) {
                Book.Worker w = new Book.Worker();
                w.id = c.getLong(0);
                w.name = c.getString(1);
                w.phone = c.getString(2);
                w.site = c.getLong(3);
                w.order = c.getInt(4);
                w.left = c.getInt(5);
                b.workers.add(w);
            }
        }
        try (Cursor c = db.rawQuery("SELECT worker, since, monthly, pay, overtime, parts FROM rates ORDER BY worker, since", null)) {
            while (c.moveToNext()) b.worker(c.getLong(0)).rates.add(new Wages.Rate(c.getInt(1), c.getInt(2) == 1, c.getLong(3), c.getLong(4), c.getInt(5)));
        }
        try (Cursor c = db.rawQuery("SELECT worker, day, units, overtime, holiday, site FROM days", null)) {
            while (c.moveToNext()) b.daysOf(c.getLong(0)).put(c.getInt(1), new Wages.Day(c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4) == 1, c.getLong(5)));
        }
        try (Cursor c = db.rawQuery("SELECT id, worker, day, kind, amount, note FROM money ORDER BY id", null)) {
            while (c.moveToNext()) {
                Book.Money m = new Book.Money();
                m.id = c.getLong(0);
                m.worker = c.getLong(1);
                m.day = c.getInt(2);
                m.kind = c.getInt(3);
                m.amount = c.getLong(4);
                m.note = c.getString(5);
                b.money.add(m);
            }
        }
        book = b;
    }

    private static ContentValues values(Object... pairs) {
        ContentValues v = new ContentValues();
        for (int i = 0; i < pairs.length; i += 2) {
            Object x = pairs[i + 1];
            if (x instanceof String) v.put((String) pairs[i], (String) x);
            else v.put((String) pairs[i], ((Number) x).longValue());
        }
        return v;
    }

    /** Runs all of it or nothing. */
    private void together(Runnable work) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            work.run();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void put(String table, ContentValues v) {
        getWritableDatabase().insertWithOnConflict(table, null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private long nextId(String table) {
        try (Cursor c = getWritableDatabase().rawQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table, null)) {
            c.moveToFirst();
            return c.getLong(0);
        }
    }

    // ---- days

    /** Marks a day for several workers. A mark of null clears it. */
    void mark(Collection<Long> workers, int day, Wages.Day mark) {
        together(() -> {
            for (long w : workers) {
                if (mark == null) getWritableDatabase().delete("days", "worker = " + w + " AND day = " + day, null);
                else put(w, new Wages.Day(day, mark.units, mark.overtime, mark.holiday, siteFor(w, day)));
            }
        });
        for (long w : workers) {
            if (mark == null) book.daysOf(w).remove(day);
            else book.daysOf(w).put(day, new Wages.Day(day, mark.units, mark.overtime, mark.holiday, siteFor(w, day)));
            book.changed(w);
        }
    }

    /** A day that was marked before stays with its site, also when the worker has moved since. */
    private long siteFor(long worker, int day) {
        Wages.Day old = book.daysOf(worker).get(day);
        return old != null ? old.site : book.worker(worker).site;
    }

    private void put(long worker, Wages.Day d) {
        put("days", values("worker", worker, "day", d.day, "units", d.units, "overtime", d.overtime, "holiday", d.holiday ? 1 : 0, "site", d.site));
    }

    // ---- workers

    /** Saves a new or changed worker with all rates. */
    void save(Book.Worker w) {
        boolean fresh = w.id == 0;
        if (fresh) {
            w.id = nextId("workers");
            for (Book.Worker x : book.workers) w.order = Math.max(w.order, x.order + 1);
        }
        try {
            together(() -> write(w, fresh));
        } catch (RuntimeException e) {
            if (fresh) w.id = 0;
            throw e;
        }
        if (fresh) book.workers.add(w);
        else book.workers.replaceAll(x -> x.id == w.id ? w : x);
        book.changed(w.id);
    }

    private void write(Book.Worker w, boolean fresh) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = values("id", w.id, "name", w.name, "phone", w.phone, "site", w.site, "place", w.order, "gone", w.left);
        if (fresh) db.insertOrThrow("workers", null, v);
        else db.update("workers", v, "id = " + w.id, null); // not REPLACE, that would delete the days too
        db.delete("rates", "worker = " + w.id, null);
        for (Wages.Rate r : w.rates) put("rates", values("worker", w.id, "since", r.from, "monthly", r.monthly ? 1 : 0, "pay", r.pay, "overtime", r.overtime, "parts", r.parts));
    }

    void delete(Book.Worker w) {
        getWritableDatabase().delete("workers", "id = " + w.id, null);
        book.workers.remove(w);
        book.days.remove(w.id);
        book.money.removeIf(m -> m.worker == w.id);
        book.changed(w.id);
    }

    void order(List<Book.Worker> list) {
        together(() -> {
            for (int i = 0; i < list.size(); i++) getWritableDatabase().update("workers", values("place", i), "id = " + list.get(i).id, null);
        });
        for (int i = 0; i < list.size(); i++) list.get(i).order = i;
        book.workers.sort((a, b) -> Integer.compare(a.order, b.order));
    }

    // ---- money

    void save(Book.Money m) {
        boolean fresh = m.id == 0;
        long id = fresh ? nextId("money") : m.id;
        getWritableDatabase().insertWithOnConflict("money", null, values("id", id, "worker", m.worker, "day", m.day, "kind", m.kind, "amount", m.amount, "note", m.note), SQLiteDatabase.CONFLICT_REPLACE);
        m.id = id;
        if (fresh) book.money.add(m);
        else book.money.replaceAll(x -> x.id == id ? m : x);
        book.changed(m.worker);
    }

    void delete(Book.Money m) {
        getWritableDatabase().delete("money", "id = " + m.id, null);
        book.money.removeIf(x -> x.id == m.id);
        book.changed(m.worker);
    }

    // ---- sites

    /** Adds a site, or gives it a new name. */
    Book.Site site(long id, String name) {
        Book.Site s = new Book.Site(id == 0 ? nextId("sites") : id, name);
        put("sites", values("id", s.id, "name", name));
        if (id == 0) book.sites.add(s);
        else book.sites.replaceAll(x -> x.id == id ? s : x);
        return s;
    }

    /** Its workers and days stay, without a site. */
    void delete(Book.Site s) {
        together(() -> {
            SQLiteDatabase db = getWritableDatabase();
            db.delete("sites", "id = " + s.id, null);
            db.update("workers", values("site", 0), "site = " + s.id, null);
            db.update("days", values("site", 0), "site = " + s.id, null);
        });
        load();
    }

    // ---- the whole book

    void replace(Book b) {
        together(() -> {
            SQLiteDatabase db = getWritableDatabase();
            for (String table : new String[] {"money", "days", "rates", "workers", "sites"}) db.delete(table, null, null);
            for (Book.Site s : b.sites) put("sites", values("id", s.id, "name", s.name));
            for (Book.Worker w : b.workers) {
                write(w, true);
                for (Wages.Day d : b.daysOf(w.id).values()) put(w.id, d);
            }
            for (Book.Money m : b.money) put("money", values("id", m.id, "worker", m.worker, "day", m.day, "kind", m.kind, "amount", m.amount, "note", m.note));
        });
        load();
    }
}
