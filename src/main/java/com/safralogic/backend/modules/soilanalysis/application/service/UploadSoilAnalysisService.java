package com.safralogic.backend.modules.soilanalysis.application.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.validator.SoilAnalysisPdfValidator;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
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
    public SoilAnalysis execute(Long fieldId, MultipartFile file) {
        log.info("Upload de análise de solo: fieldId={}, fileName={}", fieldId, file.getOriginalFilename());

        pdfValidator.validate(file);

        try {
            String objectKey = ObjectKeyUtils.generate(StorageFolder.ANALISES_SOLO, file.getOriginalFilename());
            storageUploadPort.upload(file.getBytes(), file.getContentType(), objectKey);

            Cycle activeCycle = cycleFindPort.findActiveByFieldId(fieldId)
                    .orElseThrow(() -> new CycleNotFoundException(CycleErrorCode.CYCLE_NOT_FOUND_BY_FIELD_ID,
                            "Ciclo ativo não encontrado para o talhão", fieldId));

            SoilAnalysis soilAnalysis = SoilAnalysis.builder()
                    .fieldId(fieldId)
                    .cycleId(activeCycle.getId())
                    .fileName(file.getOriginalFilename())
                    .objectKey(objectKey)
                    .build();

            SoilAnalysis saved = savePort.save(soilAnalysis);
            log.info("Análise de solo salva: id={}, fieldId={}, cycleId={}", saved.getId(), fieldId,
                    activeCycle.getId());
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
