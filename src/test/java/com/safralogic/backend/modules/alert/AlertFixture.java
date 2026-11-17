package com.safralogic.backend.modules.alert;

import java.time.LocalDate;

import com.safralogic.backend.modules.alert.domain.model.OperationRef;
import com.safralogic.backend.modules.alert.domain.model.SoilReportRef;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

public final class AlertFixture {

    public static final LocalDate TODAY = LocalDate.of(2026, 11, 16);

    private AlertFixture() {
    }

    public static OperationRef operation(long id, OperationType type, LocalDate date) {
        return new OperationRef(id, "ana", 10L, "Talhão Norte", 5L, "Fazenda Boa Vista", type.name(),
                type.getDescription(), date, false);
    }

    /** Plantio pendente cujo retrato do ZARC diz que a data está fora (ou dentro) da janela. */
    public static OperationRef planting(long id, LocalDate date, boolean zarcOutOfWindow) {
        return new OperationRef(id, "ana", 10L, "Talhão Norte", 5L, "Fazenda Boa Vista", OperationType.PLANTING.name(),
                OperationType.PLANTING.getDescription(), date, zarcOutOfWindow);
    }

    public static SoilReportRef soilReport(long fieldId, LocalDate reportDate) {
        return new SoilReportRef(fieldId, "Talhão Norte", 5L, "Fazenda Boa Vista", "ana", reportDate);
    }
}
