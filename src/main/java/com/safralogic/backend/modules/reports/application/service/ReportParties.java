package com.safralogic.backend.modules.reports.application.service;

/** Os nomes que um relatório cita (fazenda, talhão, produtor), lidos pelas fachadas dos outros módulos. */
public record ReportParties(String farmName, String fieldName, Long producerId, String producerName,
        String producerEmail) {
}
