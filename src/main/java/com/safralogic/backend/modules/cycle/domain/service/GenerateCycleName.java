package com.safralogic.backend.modules.cycle.domain.service;

import java.time.LocalDate;

public class GenerateCycleName {

    public String generate(String culture, LocalDate startDate) {
        int year = startDate.getYear();
        int baseYear;
        int shortYear;
        if (startDate.getMonthValue() >= 7) {
            baseYear = year;
            shortYear = (year + 1) % 100;
        } else {
            baseYear = year - 1;
            shortYear = year % 100;
        }
        return String.format("Safra %s %d/%02d", culture, baseYear, shortYear);
    }

}
