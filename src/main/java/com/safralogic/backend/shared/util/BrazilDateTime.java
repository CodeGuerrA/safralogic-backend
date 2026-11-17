package com.safralogic.backend.shared.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class BrazilDateTime {

    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** Estrito: 31/02/2026 é recusado em vez de virar 03/03/2026. */
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private BrazilDateTime() {}

    /**
     * A data como um documento brasileiro a imprime: AAAA-MM-DD ou DD/MM/AAAA, conferida de verdade (dia que não
     * existe não vale). Nulo para vazio, para outro formato e para data impossível; nunca lança.
     */
    public static LocalDate parseDateOrNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        DateTimeFormatter format = trimmed.contains("/") ? BR_DATE : ISO_DATE;
        try {
            return LocalDate.parse(trimmed, format);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static LocalTime nowTime() {
        return LocalTime.now(ZONE);
    }

    public static LocalDateTime nowDateTime() {
        return LocalDateTime.now(ZONE);
    }

    public static LocalDate nowDate() {
        return LocalDate.now(ZONE);
    }
}
