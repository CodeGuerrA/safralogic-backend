package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.anyString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.cycle.application.exception.CycleNotFoundException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.validator.SoilAnalysisPdfValidator;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;

/**
 * Testes unitários para o serviço de upload de análise de solo.
 * <p>
 * Segue os padrões do projeto: Injeção por Mockito, AssertJ para asserções e
 * documentação focada em regras de negócio.
 */
@ExtendWith(MockitoExtension.class)
class UploadSoilAnalysisServiceTest {

        @Mock
        private SoilAnalysisPdfValidator pdfValidator;
        @Mock
        private SoilAnalysisSavePort savePort;
        @Mock
        private com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort findPort;
        @Mock
        private StorageUploadPort storageUploadPort;
        @Mock
        private CycleFindPort cycleFindPort;
        @Mock
        private ApplicationEventPublisher eventPublisher;

        @InjectMocks
        private UploadSoilAnalysisService service;

        /**
         * Auxiliar para criar um Mock de MultipartFile.
         */
        private MultipartFile mockFile() throws Exception {
                MultipartFile file = mock(MultipartFile.class);
                when(file.getOriginalFilename()).thenReturn("analise.pdf");
                when(file.getBytes()).thenReturn(new byte[] { 1, 2, 3 });
                when(file.getContentType()).thenReturn("application/pdf");
                return file;
        }

        @Test
        @DisplayName("Deve realizar upload do PDF e persistir análise de solo quando houver um ciclo ativo")
        void should_upload_pdf_and_persist_soil_analysis_within_active_cycle() throws Exception {
                // Cenário (Given)
                MockMultipartFile file = new MockMultipartFile(
                                "file", "analise.pdf", "application/pdf", new byte[] { 1, 2, 3 });
                Long fieldId = 10L;
                Long cycleId = 20L;

                SoilAnalysis expected = SoilAnalysis.builder()
                                .id(1L)
                                .fieldId(fieldId)
                                .cycleId(cycleId)
                                .fileName("analise.pdf")
                                .objectKey("analises-solo/2026-03-21-analise.pdf")
                                .build();

                when(storageUploadPort.upload(any(byte[].class), eq("application/pdf"), anyString()))
                                .thenReturn("analises-solo/2026-03-21-analise.pdf");
                when(cycleFindPort.findActiveByFieldId(fieldId))
                                .thenReturn(Optional.of(Cycle.builder().id(cycleId).build()));
                when(savePort.save(any())).thenReturn(expected);

                // Ação (When)
                SoilAnalysis result = service.execute(fieldId, file, "agronomo-1");

                // Validação (Then)
                assertThat(result.getId()).isEqualTo(1L);
                assertThat(result.getFieldId()).isEqualTo(fieldId);
                assertThat(result.getCycleId()).isEqualTo(cycleId);
                assertThat(result.getFileName()).isEqualTo("analise.pdf");

                verify(pdfValidator).validate(file);
                verify(storageUploadPort).upload(any(byte[].class), eq("application/pdf"), anyString());
                verify(savePort).save(any(SoilAnalysis.class));
        }

        @Test
        @DisplayName("Deve lançar erro quando o validador rejeita o arquivo (tipo inválido)")
        void should_throw_exception_when_validator_rejects_file() {
                MockMultipartFile file = new MockMultipartFile(
                                "file", "foto.jpg", "image/jpeg", new byte[] { 1, 2, 3 });

                doThrow(new SoilAnalysisBusinessException(
                                SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE, "Tipo inválido"))
                                .when(pdfValidator).validate(file);

                SoilAnalysisBusinessException ex = assertThrows(SoilAnalysisBusinessException.class,
                                () -> service.execute(10L, file, "agronomo-1"));

                assertThat(ex.getSoilAnalysisErrorCode())
                                .isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE);
                verifyNoInteractions(storageUploadPort, savePort);
        }

        @Test
        @DisplayName("Deve lançar erro de upload falho quando o storage falha")
        void should_throw_exception_when_storage_fails() throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file", "analise.pdf", "application/pdf", new byte[] { 1, 2, 3 });
                when(cycleFindPort.findActiveByFieldId(10L))
                                .thenReturn(Optional.of(Cycle.builder().id(20L).build()));

                when(storageUploadPort.upload(any(byte[].class), anyString(), anyString()))
                                .thenThrow(new RuntimeException("MinIO indisponível"));

                SoilAnalysisBusinessException ex = assertThrows(SoilAnalysisBusinessException.class,
                                () -> service.execute(10L, file, "agronomo-1"));

                assertThat(ex.getSoilAnalysisErrorCode()).isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_UPLOAD_FAILED);
                verifyNoInteractions(savePort);
        }

        @Test
        @DisplayName("Sem safra ativa: devolve CycleNotFoundException e nem sobe o PDF")
        void should_throw_exception_when_no_active_cycle_is_found() throws Exception {
                // Cenário
                Long fieldId = 1L;
                MultipartFile file = new MockMultipartFile("file", "analise.pdf", "application/pdf",
                                new byte[] { 1, 2, 3 });
                when(cycleFindPort.findActiveByFieldId(fieldId)).thenReturn(Optional.empty());

                // Ação e Validação
                assertThrows(CycleNotFoundException.class, () -> service.execute(fieldId, file, "agronomo-1"));

                verifyNoInteractions(storageUploadPort, savePort);
        }
        /**
         * Bug real: a chave era só "pasta/AAAA-MM-DD-nomearquivo". Subir o mesmo
         * nome de arquivo duas vezes no mesmo dia gerava a MESMA chave — o MinIO
         * sobrescrevia o objeto anterior e só então o INSERT batia na constraint
         * unique de object_key, devolvendo ao usuário um erro que apontava para o
         * storage. Relatórios já resolviam isso com UUID; análise de solo não.
         */
        @Test
        void execute_mesmoArquivoNoMesmoDia_geraChavesDiferentes() {
                Long fieldId = 10L;
                when(cycleFindPort.findActiveByFieldId(fieldId))
                                .thenReturn(Optional.of(Cycle.builder().id(20L).build()));
                when(savePort.save(any())).thenReturn(SoilAnalysis.builder().id(1L).build());
                when(storageUploadPort.upload(any(byte[].class), anyString(), anyString()))
                                .thenReturn("qualquer");

                MockMultipartFile arquivo = new MockMultipartFile(
                                "file", "analise.pdf", "application/pdf", "conteudo".getBytes());

                service.execute(fieldId, arquivo, "agronomo-1");
                service.execute(fieldId, arquivo, "agronomo-1");

                ArgumentCaptor<String> chaves = ArgumentCaptor.forClass(String.class);
                verify(storageUploadPort, times(2))
                                .upload(any(byte[].class), anyString(), chaves.capture());

                assertThat(chaves.getAllValues().get(0))
                                .isNotEqualTo(chaves.getAllValues().get(1));
                assertThat(chaves.getAllValues()).allMatch(k -> k.endsWith("analise.pdf"));
        }

        // ---- app offline: clientRequestId (Onda 1c) ----

        private final java.util.UUID key = java.util.UUID.fromString("0b9d2c1e-6f64-4a53-8d1b-2a1f3c4d5e6f");

        private MultipartFile plainFile() {
                return new MockMultipartFile("file", "analise.pdf", "application/pdf", new byte[] { 1, 2, 3 });
        }

        @Test
        @DisplayName("Reenvio com a mesma chave devolve o laudo da primeira vez, sem subir o arquivo nem disparar a leitura por IA")
        void should_returnTheExistingReport_withoutUploadingNorPublishing_when_theKeyWasAlreadyUsed()
                        throws Exception {
                SoilAnalysis first = SoilAnalysis.builder().id(5L).fieldId(10L).createdBy("ana").clientRequestId(key)
                                .build();
                when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.of(first));

                SoilAnalysis result = service.execute(10L, plainFile(), "ana", key);

                assertThat(result).isSameAs(first);
                verify(storageUploadPort, never()).upload(any(), any(), any());
                verify(savePort, never()).save(any());
                verify(eventPublisher, never()).publishEvent(any(Object.class));
        }

        @Test
        @DisplayName("A mesma chave em outro talhão responde 409 e não sobe nada")
        void should_answer409_when_theKeyBelongsToAReportOfAnotherField() throws Exception {
                SoilAnalysis first = SoilAnalysis.builder().id(5L).fieldId(99L).createdBy("ana").clientRequestId(key)
                                .build();
                when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.of(first));

                org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.execute(10L, plainFile(), "ana", key))
                                .isInstanceOf(com.safralogic.backend.shared.sync.ClientRequestConflictException.class);
                verify(storageUploadPort, never()).upload(any(), any(), any());
        }

        @Test
        @DisplayName("Quem perde a corrida devolve o vencedor e não dispara outra leitura por IA")
        void should_returnTheWinner_andNotPublish_when_aSimultaneousRequestWinsTheRace() throws Exception {
                SoilAnalysis winner = SoilAnalysis.builder().id(6L).fieldId(10L).createdBy("ana").clientRequestId(key)
                                .build();
                when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.empty(),
                                Optional.of(winner));
                when(cycleFindPort.findActiveByFieldId(10L)).thenReturn(Optional.of(Cycle.builder().id(20L).build()));
                when(savePort.save(any()))
                                .thenThrow(new com.safralogic.backend.shared.sync.DuplicateClientRequestException(null));

                SoilAnalysis result = service.execute(10L, mockFile(), "ana", key);

                assertThat(result).isSameAs(winner);
                verify(eventPublisher, never()).publishEvent(any(Object.class));
        }

        @Test
        @DisplayName("Com a chave nova grava dono e chave, e dispara a leitura uma vez")
        void should_storeOwnerAndKey_andPublishOnce_when_theKeyIsNew() throws Exception {
                when(findPort.findByCreatorAndClientRequestId("ana", key)).thenReturn(Optional.empty());
                when(cycleFindPort.findActiveByFieldId(10L)).thenReturn(Optional.of(Cycle.builder().id(20L).build()));
                when(savePort.save(any())).thenAnswer(inv -> {
                        SoilAnalysis in = inv.getArgument(0);
                        return in.toBuilder().id(7L).build();
                });

                SoilAnalysis result = service.execute(10L, mockFile(), "ana", key);

                assertThat(result.getCreatedBy()).isEqualTo("ana");
                assertThat(result.getClientRequestId()).isEqualTo(key);
                verify(eventPublisher).publishEvent(any(Object.class));
        }
}
