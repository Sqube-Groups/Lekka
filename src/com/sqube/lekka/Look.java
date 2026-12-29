package com.sqube.lekka;

import android.content.Context;
import android.graphics.Typeface;
import android.util.SparseArray;

/** The colours by day and by night, and the font. */
final class Look {
    static final Look DAY = new Look(true, 0xFFF3F5FA, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE9EDF6, 0xFF141A2B, 0xFF5A6275, 0xFF1D3FBB, 0xFFFFFFFF, 0xFF1D3FBB,
        0xFF1B7F4B, 0xFF8F5600, 0xFFB3261E, 0xFF6A4BBC, 0xFFFFFFFF);
    static final Look NIGHT = new Look(false, 0xFF0E1118, 0xFF181C27, 0xFF1C212D, 0xFF272D3C, 0xFFEEF1F8, 0xFFA3ABBD, 0xFF9DB4FF, 0xFF0B1640, 0xFF22368A,
        0xFF4CC38A, 0xFFF0B429, 0xFFFF8A80, 0xFFB7A2FF, 0xFF10131A);

    static Look now = DAY;

    final boolean light;
    /** Page, cards, sheets, fields and quiet buttons, text, quiet text, highlight and the text on it, the card with the balance. */
    final int back, card, sheet, field, text, soft, accent, onAccent, ink;
    /** Marks: present, half a day, absent, paid holiday, and the sign on them. */
    final int present, half, absent, holiday, onMark;

    private Look(boolean light, int... c) {
        this.light = light;
        back = c[0]; card = c[1]; sheet = c[2]; field = c[3]; text = c[4]; soft = c[5]; accent = c[6]; onAccent = c[7]; ink = c[8];
        present = c[9]; half = c[10]; absent = c[11]; holiday = c[12]; onMark = c[13];
    }

    private static final SparseArray<Typeface> FONTS = new SparseArray<>();

    /** The app's own font. Letters of the Indian languages come from the phone. */
    static Typeface font(Context c, int weight) {
        Typeface t = FONTS.get(weight);
        if (t == null) FONTS.put(weight, t = new Typeface.Builder(c.getAssets(), "outfit.ttf").setFontVariationSettings("'wght' " + weight).setWeight(weight).build());
        return t;
    }
}
