package com.example.homework.ui.entry;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** 验证表单金额与日期边界，避免无效内容进入 SQLite 写入流程。 */
public class EntryFormValidatorTest {

    @Test
    public void parsesAmountExactlyAsCents() {
        assertEquals(Long.valueOf(1), EntryFormValidator.parseAmount("0.01"));
        assertEquals(Long.valueOf(1850), EntryFormValidator.parseAmount("18.50"));
        assertEquals(Long.valueOf(230000), EntryFormValidator.parseAmount("2300"));
        assertEquals(Long.valueOf(100), EntryFormValidator.parseAmount("0001.00"));
        assertEquals(Long.valueOf(99999999), EntryFormValidator.parseAmount("999999.99"));
    }

    @Test
    public void rejectsInvalidAmountValues() {
        assertNull(EntryFormValidator.parseAmount(""));
        assertNull(EntryFormValidator.parseAmount("0"));
        assertNull(EntryFormValidator.parseAmount("-1.00"));
        assertNull(EntryFormValidator.parseAmount("1.234"));
        assertNull(EntryFormValidator.parseAmount("1000000.00"));
        assertNull(EntryFormValidator.parseAmount("1,000.00"));
    }

    @Test
    public void acceptsOnlyRealIsoCalendarDates() {
        org.junit.Assert.assertNotNull(EntryFormValidator.parseDate("2024-02-29"));
        assertNull(EntryFormValidator.parseDate("2025-02-29"));
        assertNull(EntryFormValidator.parseDate("2026-13-01"));
        assertNull(EntryFormValidator.parseDate("2026-06-1"));
    }
}
