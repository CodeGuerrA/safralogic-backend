package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.reports.application.exception.ProducerEmailMissingException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportNotFoundException;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Draft;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Sender;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportEmailPort;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/**
 * O destinatário é sempre o e-mail do produtor dono do relatório, resolvido no servidor; nada do cliente
 * escolhe o endereço. Recurso de outro usuário é 404 em cada elo da cadeia.
 */
class ReportEmailServiceTest {

    private static final String USER = "ana";
    private static final byte[] PDF = "%PDF-1.7 conteudo".getBytes();
    private static final Sender SENDER = new Sender("Carlos Técnico", "carlos@safralogic.com");

    private final ReportFindPort findPort = mock(ReportFindPort.class);
    private final FarmModuleFacade farmFacade = mock(FarmModuleFacade.class);
    private final FieldModuleFacade fieldFacade = mock(FieldModuleFacade.class);
    private final ProducerModuleFacade producerFacade = mock(ProducerModuleFacade.class);
    private final StorageReadPort storage = mock(StorageReadPort.class);
    private final ReportEmailPort emailPort = mock(ReportEmailPort.class);
    private final ReportEmailSummaryService summary = mock(ReportEmailSummaryService.class);
    private final ReportEmailService service = new ReportEmailService(findPort, farmFacade, fieldFacade,
            producerFacade, storage, emailPort, summary);

    @BeforeEach
    void ownChain() {
        when(findPort.findByIdAndOwner(7L, USER)).thenReturn(Optional.of(Report.builder().id(7L).farmId(1L)
                .fieldId(2L).type(ReportType.VISIT).fileName("relatorio-visit.pdf").objectKey("relatorios/7.pdf")
                .generatedBy(USER).status(ReportStatus.READY).createdAt(LocalDateTime.of(2026, 11, 16, 9, 0))
                .build()));
        when(farmFacade.findFarmById(1L, USER)).thenReturn(Farm.builder().id(1L).name("Fazenda Boa Vista")
                .producerId(3L).build());
        when(fieldFacade.findFieldById(2L, USER)).thenReturn(Field.builder().id(2L).identification("Talhão 12")
                .build());
        when(producerFacade.findProducerById(3L, USER)).thenReturn(Producer.builder().id(3L).name("João Batista")
                .email("joao@fazenda.com").build());
        when(storage.getObject("relatorios/7.pdf")).thenAnswer(call -> new ByteArrayInputStream(PDF));
        when(summary.highlights(any(), eq(USER))).thenReturn(List.of(new ReportHighlight("Visitas no período", "4")));
        when(emailPort.render(any())).thenReturn(new RenderedReportEmail("Assunto", "<p>oi</p>", "oi"));
    }

    @Test
    void draft_showsTheProducerAsRecipient_andTheAttachment() {
        Draft draft = service.draft(7L, USER);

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
        service.send(7L, "Meu assunto", "Olá", SENDER, USER);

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
        service.send(7L, "Assunto", "Olá", SENDER, USER);

        ArgumentCaptor<byte[]> pdf = ArgumentCaptor.forClass(byte[].class);
        verify(emailPort).send(any(), pdf.capture());
        assertThat(pdf.getValue()).isEqualTo(PDF);
    }

    @Test
    void send_ofAnotherUsersReport_is404_andSendsNothing() {
        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, "intruso"))
                .isInstanceOf(ReportNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whenTheFarmIsNotTheUsers_is404() {
        when(farmFacade.findFarmById(eq(1L), eq(USER))).thenThrow(new FarmNotFoundException(
                com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode.FARM_NOT_FOUND, "x", 1L));

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER))
                .isInstanceOf(FarmNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_whenTheProducerIsNotTheUsers_is404() {
        when(producerFacade.findProducerById(3L, USER)).thenThrow(
                new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND, "x", 3L));

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER))
                .isInstanceOf(ProducerNotFoundException.class);
        verify(emailPort, never()).send(any(), any());
    }

    @Test
    void send_withoutProducerEmail_is400_withAStableCode() {
        when(producerFacade.findProducerById(3L, USER)).thenReturn(Producer.builder().id(3L).name("João")
                .email("  ").build());

        assertThatThrownBy(() -> service.send(7L, "A", "B", SENDER, USER))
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

        assertThatThrownBy(() -> service.send(8L, "A", "B", SENDER, USER))
                .isInstanceOf(ReportNotAvailableException.class);
        verify(emailPort, never()).send(any(), any());
    }
}
