package com.safralogic.backend.modules.reports.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.field.application.facade.FarmFieldPageLister;
import com.safralogic.backend.modules.field.application.facade.FieldIdentificationReader;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.cycle.application.facade.CycleReader;
import com.safralogic.backend.modules.visit.application.facade.VisitPageLister;
import com.safralogic.backend.modules.operation.application.facade.OperationPageLister;
import com.safralogic.backend.modules.zarc.application.facade.SeasonPlanLookup;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailKeyReusedException;
import com.safralogic.backend.modules.reports.application.service.ReportDataLoader;
import com.safralogic.backend.modules.reports.application.service.ReportDataLoaders;
import com.safralogic.backend.modules.reports.application.service.ReportEmailComposer;
import com.safralogic.backend.modules.reports.application.service.ReportEmailSummaryService;
import com.safralogic.backend.modules.reports.application.service.ReportEmailTargetResolver;
import com.safralogic.backend.shared.util.BrazilDateTime;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.reports.application.exception.ProducerEmailMissingException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailAttachmentTooLargeException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailInProgressException;
import com.safralogic.backend.modules.reports.application.exception.ReportEmailRateLimitException;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDelivery;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailDraft;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailSender;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailIdempotencyPort.Claim;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailPort;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailQuotaPort;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageMetadataPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/**
 * O destinatário é sempre o e-mail do produtor dono do relatório, resolvido no servidor; nada do cliente
 * escolhe o endereço. Recurso de outro usuário é 404 em cada elo da cadeia.
 */
class ReportEmailFacadeTest {

    private static final String USER = "ana";
    private static final byte[] PDF = "%PDF-1.7 conteudo".getBytes();
    private static final ReportEmailSender SENDER = new ReportEmailSender("Carlos Técnico", "carlos@safralogic.com");

    private final ReportFindPort findPort = mock(ReportFindPort.class);
    private final FarmReader farmFacade = mock(FarmReader.class);
    private final FieldIdentificationReader fieldFacade = mock(FieldIdentificationReader.class);
    private final ProducerReader producerFacade = mock(ProducerReader.class);
    private final StorageReadPort storage = mock(StorageReadPort.class);
    private final ReportEmailPort emailPort = mock(ReportEmailPort.class);
    private final ReportEmailSummaryService summary = mock(ReportEmailSummaryService.class);
    private final StorageMetadataPort storageMetadata = mock(StorageMetadataPort.class);
    private final ReportEmailQuotaPort quota = mock(ReportEmailQuotaPort.class);
    private final ReportEmailIdempotencyPort idempotency = mock(ReportEmailIdempotencyPort.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-20T15:00:00Z"), BrazilDateTime.ZONE);
    private final ReportDataLoader dataLoader = ReportDataLoaders.of(farmFacade, fieldFacade,
            producerFacade, mock(FarmFieldPageLister.class), mock(CycleReader.class), mock(VisitPageLister.class),
            mock(OperationPageLister.class), mock(SeasonPlanLookup.class));
    private final ReportEmailFacade service = new ReportEmailFacade(
            new ReportEmailTargetResolver(findPort, dataLoader, storageMetadata),
            new ReportEmailComposer(summary, emailPort, clock), storage, quota, idempotency);

    @BeforeEach
    void ownChain() {
        when(findPort.findByIdAndOwner(7L, USER)).thenReturn(Optional.of(Report.builder().id(7L).farmId(1L)
                .fieldId(2L).type(ReportType.VISIT).fileName("relatorio-visit.pdf").objectKey("relatorios/7.pdf")
                .generatedBy(USER).status(ReportStatus.READY).createdAt(LocalDateTime.of(2026, 11, 16, 9, 0))
                .build()));
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa Vista")
                .producerId(3L).build());
        when(fieldFacade.findFieldIdentification(2L, USER)).thenReturn("Talhão 12");
        when(producerFacade.findProducerById(3L, USER)).thenReturn(Producer.builder().id(3L).name("João Batista")
                .email("joao@fazenda.com").build());
        when(storage.getObject("relatorios/7.pdf")).thenAnswer(call -> new ByteArrayInputStream(PDF));
        when(summary.highlights(any(), eq(USER))).thenReturn(List.of(new ReportHighlight("Visitas no período", "4")));
        when(storageMetadata.sizeOf("relatorios/7.pdf")).thenReturn((long) PDF.length);
        when(quota.tryConsume(any())).thenReturn(0L);
        when(emailPort.render(any())).thenReturn(new RenderedReportEmail("Assunto", "<p>oi</p>", "oi"));
    }

    @Test
    void draft_showsTheProducerAsRecipient_andTheAttachment() {
        ReportEmailDraft draft = service.draft(7L, USER);

        assertThat(draft.recipientName()).isEqualTo("João Batista");
        assertThat(draft.recipientEmail()).isEqualTo("joao@fazenda.com");
        assertThat(draft.attachmentFileName()).isEqualTo("relatorio-visit.pdf");
        assertThat(draft.attachmentSizeBytes()).isEqualTo(PDF.length);
        assertThat(draft.farmName()).isEqualTo("Fazenda Boa Vista");
        assertThat(draft.fieldName()).isEqualTo("Talhão 12");
    }

    @Test
    void preview_rendersWithTheSameContentTheSendUses() {
        service.preview(7L, "Meu assunto", "Olá", SENDER, USER);
        service.send(7L, "Meu assunto", "Olá", SENDER, USER, null);

        ArgumentCaptor<ReportEmailContent> rendered = ArgumentCaptor.forClass(ReportEmailContent.class);
        ArgumentCaptor<ReportEmailContent> sent = ArgumentCaptor.forClass(ReportEmailContent.class);
        verify(emailPort).render(rendered.capture());
        verify(emailPort).send(sent.capture(), any());
        assertThat(sent.getValue()).isEqualTo(rendered.getValue());
        assertThat(sent.getValue().recipientEmail()).isEqualTo("joao@fazenda.com");
        assertThat(sent.getValue().fieldName()).isEqualTo("Talhão 12");
        assertThat(sent.getValue().farmName()).isEqualTo("Fazenda Boa Vista");
        assertThat(sent.getValue().senderEmail()).isEqualTo("carlos@safralogic.com");
        assertThat(sent.getValue().attachmentSizeBytes()).isEqualTo(PDF.length);
        assertThat(sent.getValue().highlights()).extracting(ReportHighlight::label).containsExactly("Visitas no período");
    }

    @Test
    void send_attachesTheStoredPdf() {
        service.send(7L, "Assunto", "Olá", SENDER, USER, null);

        ArgumentCaptor<byte[]> pdf = ArgumentCaptor.forClass(byte[].class);
        verify(emailPort).send(any(), pdf.capture());
        assertThat(pdf.getValue()).isEqualTo(PDF);
    }

    @Test
    void send_ofAnotherUsersReport_is404_andSendsNothing() {
        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, "intruso", null))
                .isInstanceOf(ReportNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whenTheFarmIsNotTheUsers_is404() {
        when(farmFacade.findFarmById(eq(1L), eq(USER))).thenThrow(new FarmNotFoundException(
                com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode.FARM_NOT_FOUND, "x", 1L));

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, null))
                .isInstanceOf(FarmNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whenTheProducerIsNotTheUsers_is404() {
        when(producerFacade.findProducerById(3L, USER)).thenThrow(
                new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND, "x", 3L));

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, null))
                .isInstanceOf(ProducerNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_withoutProducerEmail_is400_withAStableCode() {
        when(producerFacade.findProducerById(3L, USER)).thenReturn(Producer.builder().id(3L).name("João")
                .email("  ").build());

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, null))
                .isInstanceOf(ProducerEmailMissingException.class)
                .satisfies(e -> assertThat(((ProducerEmailMissingException) e).getPublicCode())
                        .isEqualTo("PRODUCER_EMAIL_MISSING"));
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whileTheReportIsStillGenerating_is409() {
        when(findPort.findByIdAndOwner(8L, USER)).thenReturn(Optional.of(Report.builder().id(8L).farmId(1L)
                .fieldId(2L).type(ReportType.VISIT).objectKey("relatorios/8.pdf").generatedBy(USER)
                .status(ReportStatus.GENERATING).build()));

        assertThatThrownBy(() -> service.send(8L, "A", "B", SENDER, USER, null))
                .isInstanceOf(ReportNotAvailableException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void draftAndPreview_takeTheSizeFromTheStorageMetadata_withoutDownloadingThePdf() {
        service.draft(7L, USER);
        service.preview(7L, "A", "B", SENDER, USER);

        verify(storage, never()).getObject(any());
    }

    @Test
    void send_overTheUserQuota_isRefusedBeforeTouchingTheSmtp_andFreesTheKey() {
        when(quota.tryConsume(USER)).thenReturn(30L);
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.STARTED);

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, "chave-12345678"))
                .isInstanceOf(ReportEmailRateLimitException.class)
                .satisfies(e -> assertThat(((ReportEmailRateLimitException) e).getRetryAfterSeconds()).isEqualTo(30L));
        verify(emailPort, never()).send(any(), any());
        verify(idempotency).release(USER, 7L, "chave-12345678");
    }

    @Test
    void send_withAnAttachmentTooLarge_is422_andDoesNotSpendTheQuotaNorDownload() {
        when(storageMetadata.sizeOf("relatorios/7.pdf")).thenReturn(ReportEmailTargetResolver.MAX_ATTACHMENT_BYTES + 1);

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, null))
                .isInstanceOf(ReportEmailAttachmentTooLargeException.class);
        verify(quota, never()).tryConsume(any());
        verify(storage, never()).getObject(any());
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_withANewKey_sendsOnce_andRecordsTheResult() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.STARTED);

        ReportEmailDelivery delivery = service.send(7L, "A", "B", SENDER, USER, "chave-12345678");

        verify(emailPort).send(any(), any());
        verify(idempotency).complete(eq(USER), eq(7L), eq("chave-12345678"), any(), eq(delivery));
    }

    @Test
    void send_withAKeyAlreadySent_returnsThePreviousResult_withoutResending_orSpendingQuota() {
        ReportEmailDelivery previous = new ReportEmailDelivery("João Batista", "joao@fazenda.com");
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.ALREADY_SENT);
        when(idempotency.previousResult(USER, 7L, "chave-12345678")).thenReturn(Optional.of(previous));

        ReportEmailDelivery delivery = service.send(7L, "A", "B", SENDER, USER, "chave-12345678");

        assertThat(delivery).isEqualTo(previous);
        verify(emailPort, never()).send(any(), any());
        verify(quota, never()).tryConsume(any());
    }

    @Test
    void send_withAKeyStillRunning_is409_andSendsNothing() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.IN_PROGRESS);

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, "chave-12345678"))
                .isInstanceOf(ReportEmailInProgressException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whenTheSmtpFails_freesTheKey_soThePersonCanTryAgain() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.STARTED);
        doThrow(new IllegalStateException("smtp")).when(emailPort).send(any(), any());

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER, "chave-12345678"))
                .isInstanceOf(IllegalStateException.class);
        verify(idempotency).release(USER, 7L, "chave-12345678");
        verify(idempotency, never()).complete(any(), any(), any(), any(), any());
    }

    @Test
    void send_ofAnotherUsersReport_doesNotTouchTheIdempotencyKey() {
        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, "intruso", "chave-12345678"))
                .isInstanceOf(ReportNotFoundException.class);
        verify(idempotency, never()).claim(any(), any(), any(), any());
    }

    @Test
    void send_ofAReportWithoutField_hasNoFieldName_notADash() {
        when(findPort.findByIdAndOwner(9L, USER)).thenReturn(Optional.of(Report.builder().id(9L).farmId(1L)
                .type(ReportType.FULL_SEASON).fileName("r.pdf").objectKey("relatorios/9.pdf").generatedBy(USER)
                .status(ReportStatus.READY).createdAt(LocalDateTime.of(2026, 11, 16, 9, 0)).build()));
        when(storageMetadata.sizeOf("relatorios/9.pdf")).thenReturn(10L);
        when(storage.getObject("relatorios/9.pdf")).thenAnswer(call -> new ByteArrayInputStream(PDF));

        service.send(9L, "A", "B", SENDER, USER, null);

        ArgumentCaptor<ReportEmailContent> sent = ArgumentCaptor.forClass(ReportEmailContent.class);
        verify(emailPort).send(sent.capture(), any());
        assertThat(sent.getValue().fieldName()).isNull();
    }

    @Test
    void send_withAKeyUsedByAnotherBody_is422_andSendsNothing_norSpendsTheQuota() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.DIFFERENT_REQUEST);

        assertThatThrownBy(() -> service.send(7L, "Outro assunto", "B", SENDER, USER, "chave-12345678"))
                .isInstanceOf(ReportEmailKeyReusedException.class)
                .satisfies(e -> assertThat(((ReportEmailKeyReusedException) e).getPublicCode())
                        .isEqualTo("REPORT_EMAIL_KEY_REUSED"));
        verify(emailPort, never()).send(any(), any());
        verify(quota, never()).tryConsume(any());
        verify(idempotency, never()).release(any(), any(), any());
    }

    @Test
    void send_claimsWithAFingerprintOfSubjectAndMessage_thatChangesWhenEitherChanges() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.STARTED);
        ArgumentCaptor<String> fingerprint = ArgumentCaptor.forClass(String.class);

        service.send(7L, "Assunto", "Mensagem", SENDER, USER, "chave-12345678");
        service.send(7L, "Assunto", "Mensagem alterada", SENDER, USER, "chave-12345678");
        service.send(7L, "Assunto", "Mensagem", SENDER, USER, "chave-12345678");

        verify(idempotency, org.mockito.Mockito.times(3)).claim(eq(USER), eq(7L), eq("chave-12345678"),
                fingerprint.capture());
        assertThat(fingerprint.getAllValues().get(0)).isEqualTo(fingerprint.getAllValues().get(2))
                .isNotEqualTo(fingerprint.getAllValues().get(1)).hasSize(64);
        assertThat(ReportEmailFacade.fingerprint("ab", "c")).isNotEqualTo(ReportEmailFacade.fingerprint("a", "bc"));
    }

    @Test
    void send_whenRedisFailsToStoreTheResultAfterTheSmtpDelivered_keepsTheKey_andStillAnswersSent() {
        when(idempotency.claim(eq(USER), eq(7L), eq("chave-12345678"), any())).thenReturn(Claim.STARTED);
        doThrow(new IllegalStateException("redis")).when(idempotency).complete(any(), any(), any(), any(), any());

        ReportEmailDelivery delivery = service.send(7L, "A", "B", SENDER, USER, "chave-12345678");

        assertThat(delivery.recipientEmail()).isEqualTo("joao@fazenda.com");
        verify(emailPort).send(any(), any());
        verify(idempotency, never()).release(any(), any(), any());
    }

    @Test
    void send_ofAReportWithoutCreationDate_usesTheSystemClockInTheBusinessZone() {
        // 2026-11-20T15:00Z é 12h de Brasília, dia 20; em UTC puro, fim do dia 20 também, mas o relógio é o injetado.
        when(findPort.findByIdAndOwner(10L, USER)).thenReturn(Optional.of(Report.builder().id(10L).farmId(1L)
                .type(ReportType.MANAGEMENT).fileName("r.pdf").objectKey("relatorios/10.pdf").generatedBy(USER)
                .status(ReportStatus.READY).build()));
        when(storageMetadata.sizeOf("relatorios/10.pdf")).thenReturn(10L);
        when(storage.getObject("relatorios/10.pdf")).thenAnswer(call -> new ByteArrayInputStream(PDF));

        service.send(10L, "A", "B", SENDER, USER, null);

        ArgumentCaptor<ReportEmailContent> sent = ArgumentCaptor.forClass(ReportEmailContent.class);
        verify(emailPort).send(sent.capture(), any());
        assertThat(sent.getValue().reportDate()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(sent.getValue().reportTypeLabel()).isEqualTo("Relatório de Manejo");
    }
}
