package com.safralogic.backend.modules.reports.application.service;

import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.visit.domain.entity.Visit;

/** Dados já consolidados, filtrados e confirmados como do usuário, que alimentam o PDF. */
public record ReportData(
        Farm farm,
        Producer producer,
        Cycle cycle,
        List<Field> fields,
        List<Visit> visits,
        List<Operation> operations,
        /** Resultado econômico da safra pedida; nulo quando o relatório não é de uma safra. */
        SeasonResult seasonResult) {
}
