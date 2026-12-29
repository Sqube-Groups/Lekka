package com.sqube.lekka;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class TextTest {
    @Test public void money() {
        assertEquals("₹0", Text.money(0));
        assertEquals("₹999", Text.money(99900));
        assertEquals("₹1,000", Text.money(100000));
        assertEquals("₹1,25,000", Text.money(12500000));
        assertEquals("₹1,00,00,000", Text.money(Book.MOST));
        assertEquals("−₹62.50", Text.money(-6250));
        assertEquals("₹0.05", Text.money(5));
    }

    @Test public void typing() {
        assertEquals(125050, Text.paise("1,250.5"));
        assertEquals(70000, Text.paise(" ₹700 "));
        assertEquals(50, Text.paise(".5"));
        assertEquals(Book.MOST, Text.paise("10000000"));
        for (String s : new String[] {"", "-5", "1.234", "abc", "1e5", "10000001", "99999999999", "."}) assertEquals(s, -1, Text.paise(s));
        for (long p : new long[] {5, 100, 6250, 12500000}) assertEquals(p, Text.paise(Text.typed(p)));
    }

    @Test public void parts() {
        assertEquals("0", Text.parts(0));
        assertEquals("0.5", Text.parts(50));
        assertEquals("22.5", Text.parts(2250));
        assertEquals("2.5", Text.hours(150));
    }

    @Test public void phones() {
        assertEquals("919876543210", Text.whatsApp("98765 43210"));
        assertEquals("919876543210", Text.whatsApp("098765-43210"));
        assertEquals("919876543210", Text.whatsApp("+91 98765 43210"));
        assertEquals("971501234567", Text.whatsApp("+971 50 123 4567"));
        assertNull(Text.whatsApp("12345"));
        assertNull(Text.whatsApp(""));
    }

    @Test public void cells() {
        assertEquals("Guest", Text.cell("Guest"));
        assertEquals("\"a, \"\"b\"\"\"", Text.cell("a, \"b\""));
        assertEquals("'=1+1", Text.cell("=1+1"));
    }
}
