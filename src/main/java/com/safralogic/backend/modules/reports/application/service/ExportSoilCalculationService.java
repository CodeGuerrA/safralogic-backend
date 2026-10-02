package com.safralogic.backend.modules.reports.application.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrocalculator.application.document.SoilCalculationDocument;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationExportFacade;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.shared.util.BrazilDateTime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Exporta cálculos gravados (CALC-11): o PDF da recomendação de um cálculo e o CSV do
 * histórico do talhão. Gerados na hora a partir do snapshot, sem arquivar: o snapshot
 * não muda, então o documento sai sempre igual. A posse é conferida pela facade do
 * histórico; o nome do arquivo leva só ids, nunca texto digitado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExportSoilCalculationService {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final SoilCalculationExportFacade exportFacade;
    private final FieldModuleFacade fieldFacade;
    private final FarmModuleFacade farmFacade;
    private final ProducerModuleFacade producerFacade;
    private final SoilCalculationPdf pdf;
    private final SoilCalculationCsv csv;

    public record ExportedFile(String fileName, byte[] content) {
    }

    public ExportedFile pdf(Long calculationId, String userId, String issuedBy) {
        SoilCalculationDocument document = exportFacade.findCalculationDocument(calculationId, userId);
        Field field = fieldFacade.findFieldById(document.fieldId(), userId);
        Farm farm = farmFacade.findFarmById(field.getFarmId(), userId);
        String producer = farm.getProducerId() == null ? null
                : producerFacade.findProducerById(farm.getProducerId(), userId).getName();

        SoilCalculationPdf.Header header = new SoilCalculationPdf.Header(producer, farm.getName(),
                location(farm), field.getIdentification(), area(field.getArea()), field.getCurrentCrop(), issuedBy,
                BrazilDateTime.nowDateTime());
        try {
            byte[] content = pdf.generate(document, header);
            log.info("PDF do cálculo gerado: id={}, fieldId={}", calculationId, document.fieldId());
            return new ExportedFile("recomendacao-calculo-" + calculationId + ".pdf", content);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gerar o PDF do cálculo " + calculationId, e);
        }
    }

    public ExportedFile csv(Long fieldId, String userId) {
        List<SoilCalculationDocument> documents = exportFacade.listCalculationDocuments(fieldId, userId);
        log.info("CSV do histórico gerado: fieldId={}, cálculos={}", fieldId, documents.size());
        return new ExportedFile("calculos-talhao-" + fieldId + ".csv", csv.write(documents));
    }

    private static String location(Farm farm) {
        if (farm.getCity() == null || farm.getCity().isBlank()) {
            return farm.getState();
        }
        return farm.getState() == null || farm.getState().isBlank() ? farm.getCity()
                : farm.getCity() + "/" + farm.getState();
    }

    private static String area(BigDecimal area) {
        if (area == null) {
            return null;
        }
        NumberFormat format = NumberFormat.getNumberInstance(PT_BR);
        format.setMaximumFractionDigits(Math.max(area.stripTrailingZeros().scale(), 0));
        return format.format(area) + " ha";
    }
}
