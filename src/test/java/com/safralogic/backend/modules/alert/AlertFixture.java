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
        return new OperationRef(id, "ana", 10L, "Talhão Norte", 5L, "Fazenda Boa Vista", type, date);
    }

    public static SoilReportRef soilReport(long fieldId, LocalDate reportDate) {
        return new SoilReportRef(fieldId, "Talhão Norte", 5L, "Fazenda Boa Vista", "ana", reportDate);
    }
}
