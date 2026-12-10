package com.macompta.application.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Formats de date français (ENF-14). */
final class Dates {

    private static final DateTimeFormatter FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Dates() {
    }

    static String fr(LocalDate date) {
        return date == null ? "" : date.format(FR);
    }
}
