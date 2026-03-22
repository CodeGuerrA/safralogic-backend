package com.safralogic.backend.shared.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

public final class BrazilDateTime {

    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private BrazilDateTime() {}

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
