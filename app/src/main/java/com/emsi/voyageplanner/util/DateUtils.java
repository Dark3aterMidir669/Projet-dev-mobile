package com.emsi.voyageplanner.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Utilitaires de dates (Java pur, testable sans Android).
 * Stockage en base : ISO "yyyy-MM-dd" ; affichage : "dd/MM/yyyy".
 */
public final class DateUtils {
    private static final String ISO = "yyyy-MM-dd";
    private static final String DISPLAY = "dd/MM/yyyy";

    private DateUtils() {
    }

    private static SimpleDateFormat format(String pattern) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US);
        f.setLenient(false);
        return f;
    }

    /** Date du jour au format ISO. */
    public static String today() {
        return format(ISO).format(new Date());
    }

    /** Construit une date ISO à partir des valeurs d'un DatePicker (mois de 0 à 11). */
    public static String toIso(int year, int monthZeroBased, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day);
    }

    /** "2026-12-25" -> "25/12/2026" (renvoie la valeur d'origine si invalide). */
    public static String isoToDisplay(String iso) {
        if (iso == null || iso.isEmpty()) {
            return "";
        }
        try {
            Date d = format(ISO).parse(iso);
            return format(DISPLAY).format(d);
        } catch (ParseException e) {
            return iso;
        }
    }

    /** "2026-12-25" -> "25/12". */
    public static String shortDisplay(String iso) {
        String full = isoToDisplay(iso);
        return full.length() >= 5 ? full.substring(0, 5) : full;
    }

    /** "25/12/2026" -> "2026-12-25", ou null si vide / invalide. */
    public static String displayToIso(String display) {
        if (display == null || display.trim().isEmpty()) {
            return null;
        }
        try {
            Date d = format(DISPLAY).parse(display.trim());
            return format(ISO).format(d);
        } catch (ParseException e) {
            return null;
        }
    }

    /** Calendar correspondant à une date ISO (aujourd'hui si invalide). */
    public static Calendar isoToCalendar(String iso) {
        Calendar c = Calendar.getInstance();
        if (iso == null || iso.isEmpty()) {
            return c;
        }
        try {
            c.setTime(format(ISO).parse(iso));
        } catch (ParseException e) {
            // on garde la date du jour
        }
        return c;
    }

    /** Nombre de jours du séjour, bornes incluses (0 si dates invalides). */
    public static long daysInclusive(String startIso, String endIso) {
        try {
            Date s = format(ISO).parse(startIso);
            Date e = format(ISO).parse(endIso);
            long diff = e.getTime() - s.getTime();
            return Math.round(diff / 86400000.0) + 1;
        } catch (ParseException | NullPointerException ex) {
            return 0;
        }
    }

    /** Vrai si start <= end (comparaison lexicographique valable pour le format ISO). */
    public static boolean isValidRange(String startIso, String endIso) {
        return startIso != null && endIso != null && endIso.compareTo(startIso) >= 0;
    }

    /** Vrai si value est dans [start, end]. */
    public static boolean isBetween(String value, String startIso, String endIso) {
        return value != null && value.compareTo(startIso) >= 0 && value.compareTo(endIso) <= 0;
    }

    /** Montant en dirhams : "1500 MAD" ou "1500.50 MAD". */
    public static String formatMoney(double value) {
        if (value == Math.floor(value)) {
            return String.format(Locale.FRANCE, "%.0f MAD", value);
        }
        return String.format(Locale.FRANCE, "%.2f MAD", value);
    }
}
