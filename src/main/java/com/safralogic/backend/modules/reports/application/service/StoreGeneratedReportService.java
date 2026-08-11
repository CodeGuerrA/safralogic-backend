package com.safralogic.backend.modules.reports.application.service;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;
import com.safralogic.backend.modules.storage.domain.util.StorageFolder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Arquiva o PDF recém-gerado: sobe o arquivo para o MinIO e grava o metadado.
 *
 * Falha aqui PROPAGA, de propósito. A geração deixou de devolver o PDF ao
 * navegador, então o arquivo arquivado é a única cópia que existe: engolir o
 * erro entregaria um "relatório gerado com sucesso" que não pode ser aberto
 * depois. Enquanto o download era automático o silêncio se justificava — o
 * usuário tinha o documento na mão; sem ele, não se justifica mais.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreGeneratedReportService {

    private final StorageUploadPort storageUploadPort;
    private final ReportSavePort reportSavePort;

    public Report archive(ReportRequestDTO request, byte[] pdfContent, String fileName, String userId,
            String userName) {
        // O objectKey precisa ser único por GERAÇÃO, não por dia. ObjectKeyUtils
        // só prefixa a data, e o fileName carrega tipo + data — dois relatórios
        // do mesmo tipo no mesmo dia produziam a mesma chave e o segundo batia na
        // constraint unique de object_key, derrubando a geração inteira.
        String objectKey = ObjectKeyUtils.generate(StorageFolder.RELATORIOS,
                UUID.randomUUID() + "-" + fileName);
        storageUploadPort.upload(pdfContent, MediaType.APPLICATION_PDF_VALUE, objectKey);

        Report report = Report.builder()
                .farmId(request.getFarmId())
                .fieldId(request.getFieldIds().get(0))
                .cycleId(request.getCycleId())
                .type(request.getType())
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .observation(request.getObservation())
                .useAi(request.isUseAi())
                .fileName(fileName)
                .objectKey(objectKey)
                .generatedBy(userId)
                .generatedByName(userName)
                .build();

        Report saved = reportSavePort.save(report);
        log.info("Relatório arquivado: id={}, objectKey={}", saved.getId(), objectKey);
        return saved;
    }
}
