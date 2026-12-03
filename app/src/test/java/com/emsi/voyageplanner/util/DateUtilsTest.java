package com.emsi.voyageplanner.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DateUtilsTest {

    @Test
    public void toIso_ajouteUnAuMois() {
        assertEquals("2026-12-05", DateUtils.toIso(2026, 11, 5));
    }

    @Test
    public void isoToDisplay_formatFrancais() {
        assertEquals("25/12/2026", DateUtils.isoToDisplay("2026-12-25"));
        assertEquals("25/12", DateUtils.shortDisplay("2026-12-25"));
    }

    @Test
    public void displayToIso_valideEtInvalide() {
        assertEquals("2026-12-25", DateUtils.displayToIso("25/12/2026"));
        assertNull(DateUtils.displayToIso("31/02/2026")); // date inexistante
        assertNull(DateUtils.displayToIso(""));
        assertNull(DateUtils.displayToIso("abc"));
    }

    @Test
    public void daysInclusive_compteLesBornes() {
        assertEquals(1, DateUtils.daysInclusive("2026-12-25", "2026-12-25"));
        assertEquals(7, DateUtils.daysInclusive("2026-12-25", "2026-12-31"));
        assertEquals(0, DateUtils.daysInclusive("n/a", "2026-12-31"));
    }

    @Test
    public void validationDesPlages() {
        assertTrue(DateUtils.isValidRange("2026-12-01", "2026-12-01"));
        assertTrue(DateUtils.isValidRange("2026-12-01", "2026-12-10"));
        assertFalse(DateUtils.isValidRange("2026-12-10", "2026-12-01"));
        assertTrue(DateUtils.isBetween("2026-12-05", "2026-12-01", "2026-12-10"));
        assertFalse(DateUtils.isBetween("2026-12-11", "2026-12-01", "2026-12-10"));
    }
}
