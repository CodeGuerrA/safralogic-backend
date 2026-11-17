package com.safralogic.backend.modules.reports.application.service;

import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;

/** Monta o {@link ReportDataLoader} dos testes a partir dos papéis que ele lê, sem repetir a montagem em cada teste. */
public final class ReportDataLoaders {

    private ReportDataLoaders() {
    }

    public static ReportDataLoader of(FarmReader farmReader, FieldIdentificationReader fieldIdentificationReader,
            ProducerReader producerReader, FarmFieldPageLister fieldLister, CycleReader cycleReader,
            VisitPageLister visitLister, OperationPageLister operationLister, SeasonPlanLookup planLookup) {
        return new ReportDataLoader(
                new ReportPartiesLoader(farmReader, fieldIdentificationReader, producerReader),
                new ReportFieldWorkLoader(fieldLister, cycleReader, visitLister, operationLister, planLookup));
    }
}
