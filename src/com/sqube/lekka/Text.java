package com.sqube.lekka;

import java.util.Locale;

/** Numbers as people in India write them. */
final class Text {
    private Text() {}

    /** Paise as "₹1,25,000" or "₹62.50". */
    static String money(long paise) {
        long all = Math.abs(paise), rupees = all / 100, rest = all % 100;
        return (paise < 0 ? "−₹" : "₹") + grouped(rupees) + (rest == 0 ? "" : String.format(Locale.ROOT, ".%02d", rest));
    }

    private static String grouped(long n) {
        String s = Long.toString(n);
        if (s.length() <= 3) return s;
        StringBuilder out = new StringBuilder(s.substring(s.length() - 3));
        for (int end = s.length() - 3; end > 0; end -= 2) out.insert(0, s.substring(Math.max(0, end - 2), end) + ",");
        return out.toString();
    }

    /** Paise from what was typed, or -1 when it is not an amount of money. */
    static long paise(String typed) {
        String s = typed.replace(",", "").replace("₹", "").trim();
        if (!s.matches("\\d{1,8}(\\.\\d{0,2})?|\\.\\d{1,2}")) return -1;
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot), rest = dot < 0 ? "" : s.substring(dot + 1);
        long value = (whole.isEmpty() ? 0 : Long.parseLong(whole)) * 100 + Long.parseLong((rest + "00").substring(0, 2));
        return value <= Book.MOST ? value : -1;
    }

    /** Paise as they are typed, for a field that is changed. */
    static String typed(long paise) {
        return paise == 0 ? "" : paise % 100 == 0 ? Long.toString(paise / 100) : String.format(Locale.ROOT, "%d.%02d", paise / 100, paise % 100);
    }

    /** Hundredths as "22.5". */
    static String parts(long hundredths) {
        return java.math.BigDecimal.valueOf(hundredths, 2).stripTrailingZeros().toPlainString();
    }

    /** Minutes of overtime as hours: "2.5". */
    static String hours(int minutes) {
        return parts(Math.round(minutes * 100 / 60.0));
    }

    /** A phone number as WhatsApp wants it, or null. Ten digits are taken as an Indian number. */
    static String whatsApp(String phone) {
        String s = phone.replaceAll("[^0-9+]", "");
        boolean abroad = s.startsWith("+") || s.startsWith("00");
        s = s.replace("+", "").replaceFirst("^0+", "");
        if (s.length() == 10 && !abroad) return "91" + s;
        return s.length() >= 11 && s.length() <= 15 ? s : null;
    }

    /** One field of a CSV file. A sign at the start would make a spreadsheet run it as a formula. */
    static String cell(String s) {
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return s.matches("(?s).*[\",\n\r].*") ? '"' + s.replace("\"", "\"\"") + '"' : s;
    }
}
