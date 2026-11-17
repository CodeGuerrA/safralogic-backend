package com.safralogic.backend.modules.reports.application.service;

import java.time.LocalDate;
import java.util.List;

import com.safralogic.backend.modules.cycle.domain.dto.SeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.zarc.domain.dto.ZarcSeasonPlan;

/** Dados já consolidados, filtrados e confirmados como do usuário, que alimentam o PDF. */
public record ReportData(
        Farm farm,
        Producer producer,
        Cycle cycle,
        List<Field> fields,
        List<Visit> visits,
        List<Operation> operations,
        /** Resultado econômico da safra pedida; nulo quando o relatório não é de uma safra. */
        SeasonResult seasonResult,
        /** Plano de plantio do ZARC da safra pedida, avaliado no plantio lançado (ou no previsto); nulo sem plano ou sem safra. */
        ZarcSeasonPlan zarcPlan,
        /** Data do plantio lançado (a mais antiga das operações de plantio finalizadas da safra); nula sem plantio lançado. */
        LocalDate launchedPlantingDate) {

    /** Sem a parte do ZARC: relatório que não é de uma safra ou que não a conta. */
    public ReportData(Farm farm, Producer producer, Cycle cycle, List<Field> fields, List<Visit> visits,
            List<Operation> operations, SeasonResult seasonResult) {
        this(farm, producer, cycle, fields, visits, operations, seasonResult, null, null);
    }
}
