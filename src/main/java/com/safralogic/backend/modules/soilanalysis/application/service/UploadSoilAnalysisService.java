package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisUploadedEvent;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.validator.SoilAnalysisPdfValidator;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;
import com.safralogic.backend.modules.storage.domain.util.StorageFolder;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UploadSoilAnalysisService {

    private final SoilAnalysisPdfValidator pdfValidator;
    private final SoilAnalysisSavePort savePort;
    private final StorageUploadPort storageUploadPort;
    private final CycleFindPort cycleFindPort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Executa o upload de um arquivo de análise de solo.
     * Valida o arquivo PDF, realiza o upload para o armazenamento e salva o
     * registro
     * da análise de solo vinculado ao ciclo ativo.
     *
     * @param fieldId O ID do talhão associado à análise de solo.
     * @param file    O arquivo PDF contendo os resultados da análise de solo.
     * @return O registro de {@link SoilAnalysis} salvo.
     * @throws CycleNotFoundException        Caso um ciclo ativo não seja encontrado
     *                                       para o talhão.
     * @throws SoilAnalysisBusinessException Caso a validação falhe ou ocorra erro
     *                                       no upload.
     */
    public SoilAnalysis execute(Long fieldId, MultipartFile file, String userId) {
        log.info("Upload de análise de solo: fieldId={}, fileName={}", fieldId, file.getOriginalFilename());

        pdfValidator.validate(file);

        try {
            // O UUID no nome é o que garante chave única: só a data prefixada fazia
            // dois envios do MESMO arquivo no mesmo dia colidirem — o MinIO
            // sobrescrevia o objeto anterior e o INSERT batia na constraint unique
            // de object_key, com erro apontando para o storage. Mesmo remédio já
            // aplicado em StoreGeneratedReportService.
            String objectKey = ObjectKeyUtils.generate(StorageFolder.ANALISES_SOLO,
                    UUID.randomUUID() + "-" + file.getOriginalFilename());
            storageUploadPort.upload(file.getBytes(), file.getContentType(), objectKey);

            Cycle activeCycle = cycleFindPort.findActiveByFieldId(fieldId)
                    .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                            "Ciclo ativo não encontrado para o talhão", fieldId));

            SoilAnalysis soilAnalysis = SoilAnalysis.builder()
                    .fieldId(fieldId)
                    .cycleId(activeCycle.getId())
                    .fileName(file.getOriginalFilename())
                    .objectKey(objectKey)
                    .extractionStatus(ExtractionStatus.PENDING)
                    .build();

            SoilAnalysis saved = savePort.save(soilAnalysis);
            log.info("Análise de solo salva: id={}, fieldId={}, cycleId={}", saved.getId(), fieldId,
                    activeCycle.getId());

            // A leitura do laudo roda depois do commit: o upload não pode ficar
            // refém do modelo, que leva segundos e pode falhar.
            eventPublisher.publishEvent(new SoilAnalysisUploadedEvent(saved.getId(), userId));

            return saved;

        } catch (SoilAnalysisBusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Erro ao fazer upload da análise de solo: fieldId={}", fieldId, e);
            throw new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_UPLOAD_FAILED,
                    "Erro ao fazer upload da análise de solo", e);
        }
    }
}
