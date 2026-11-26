package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Os textos de data e de link das operações, em um lugar só: o cartão de agendar, de reagendar e de concluir os repetem. */
public final class OperationLabels {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    private OperationLabels() {
    }

    /** Data e hora para o texto; operação antiga sem hora mostra só a data. */
    public static String whenOf(LocalDate date, LocalTime time) {
        return time == null ? date.format(DATE) : date.atTime(time).format(DATE_TIME);
    }

    /** A tela das operações do talhão. */
    public static String operationsLink(Long fieldId) {
        return "/talhoes/" + fieldId + "?aba=operacoes";
    }
}
