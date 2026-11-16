package com.safralogic.backend.modules.ndvi.application.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;

/**
 * Escolhe os dois períodos da série: o atual e o anterior, para comparar.
 *
 * <p>Sem datas pedidas: a safra mais recente e a safra imediatamente anterior do talhão. A aberta vem primeiro;
 * entre as demais, a de início mais recente, e, no empate de início, a de maior id. Talhão sem safra: os últimos
 * 150 dias e o mesmo trecho um ano antes. Com datas pedidas: a janela pedida e a mesma janela um ano antes. Onde
 * o período não é uma safra de verdade, o rótulo é "Período atual" e "Período anterior". O fim nunca passa de hoje, e nenhum período passa de {@code maxDays}
 * (fica o trecho mais recente), para limitar as chamadas ao provedor.
 */
@Component
public class ObservationPeriodResolver {

    static final int DEFAULT_WINDOW_DAYS = 150;

    public record Period(String label, LocalDate start, LocalDate end) {
    }

    public record Periods(Period current, Period previous) {
    }

    public Periods fromCycles(List<Cycle> cycles, LocalDate today, int maxDays) {
        List<Cycle> newestFirst = cycles.stream()
                .filter(c -> c.getStartDate() != null)
                .sorted(Comparator
                        .comparing((Cycle c) -> c.getStatus() == CycleStatus.ACTIVE ? 0 : 1)
                        .thenComparing(Cycle::getStartDate, Comparator.reverseOrder())
                        .thenComparing(Cycle::getId, Comparator.nullsFirst(Comparator.<Long>reverseOrder())))
                .toList();
        if (newestFirst.isEmpty()) {
            return lastDays(today, maxDays);
        }
        Period current = ofCycle(newestFirst.get(0), today, maxDays);
        Period previous = newestFirst.size() > 1 ? ofCycle(newestFirst.get(1), today, maxDays) : null;
        return new Periods(current, previous);
    }

    public Periods fromRange(LocalDate from, LocalDate to, LocalDate today, int maxDays) {
        Period current = bounded("Período atual", from, to, today, maxDays);
        Period previous = bounded("Período anterior", from.minusYears(1), to.minusYears(1), today, maxDays);
        return new Periods(current, previous);
    }

    private Periods lastDays(LocalDate today, int maxDays) {
        int days = Math.min(DEFAULT_WINDOW_DAYS, maxDays);
        LocalDate start = today.minusDays(days);
        return new Periods(new Period("Período atual", start, today),
                new Period("Período anterior", start.minusYears(1), today.minusYears(1)));
    }

    private Period ofCycle(Cycle cycle, LocalDate today, int maxDays) {
        LocalDate end = cycle.getEndDate() != null ? cycle.getEndDate() : today;
        return bounded(cycle.getName(), cycle.getStartDate(), end, today, maxDays);
    }

    private Period bounded(String label, LocalDate start, LocalDate end, LocalDate today, int maxDays) {
        LocalDate boundedEnd = end.isAfter(today) ? today : end;
        LocalDate boundedStart = start.isAfter(boundedEnd) ? boundedEnd : start;
        if (boundedStart.plusDays(maxDays).isBefore(boundedEnd)) {
            boundedStart = boundedEnd.minusDays(maxDays);
        }
        return new Period(label, boundedStart, boundedEnd);
    }
}
