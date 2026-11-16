package com.safralogic.backend.modules.reports.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.domain.dto.ReportEmailContent;
import com.safralogic.backend.modules.reports.domain.dto.ReportHighlight;
import com.safralogic.backend.shared.infrastructure.email.service.SmtpAttachmentMailAdapter;
import com.safralogic.backend.shared.infrastructure.email.template.EmailTemplateProcessor;

/** O e-mail renderizado de verdade (Thymeleaf real, com o template do projeto): escape, parágrafos e dados. */
class ReportEmailAdapterTest {

    private final SmtpAttachmentMailAdapter sender = mock(SmtpAttachmentMailAdapter.class);
    private final ReportEmailAdapter adapter = new ReportEmailAdapter(new EmailTemplateProcessor(engine()), sender);

    private static SpringTemplateEngine engine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/email/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private ReportEmailContent content(String message, String senderEmail) {
        return new ReportEmailContent("João Batista", "joao@fazenda.com", "Relatório - Talhão 12", message,
                "Carlos Técnico", senderEmail, "Relatório de Visita Técnica", "Talhão 12", "Fazenda Boa Vista",
                LocalDate.of(2026, 11, 16), "relatorio-visit.pdf", 245_760L,
                List.of(new ReportHighlight("Visitas no período", "4"), new ReportHighlight("Última visita", "10/11/2026, Vistoria")));
    }

    @Test
    void render_escapesEveryUserText() {
        ReportEmailContent hostile = new ReportEmailContent("<b>João</b>", "joao@fazenda.com", "Assunto",
                "<script>alert(1)</script>\n\n<img src=x onerror=alert(2)>", "<i>Técnico</i>", "a@b.com",
                "Relatório de Visita Técnica", "Talhão <1>", "Fazenda & Cia", LocalDate.of(2026, 11, 16),
                "r<1>.pdf", 100L, List.of(new ReportHighlight("<u>Rótulo</u>", "<b>9</b>")));

        String html = adapter.render(hostile).html();

        assertThat(html).doesNotContain("<script>", "<img src=x", "<b>João", "<i>Técnico", "<u>Rótulo", "<b>9</b>");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;", "Fazenda &amp; Cia", "Talhão &lt;1&gt;");
    }

    @Test
    void render_turnsBlankLineSeparatedBlocksIntoParagraphs_andShowsTheReportData() {
        String html = adapter.render(content("Olá!\n\nSegue o relatório.\nQualquer dúvida, fale comigo.", "c@x.com"))
                .html();

        assertThat(html).contains("Olá!", "Segue o relatório.", "Qualquer dúvida, fale comigo.");
        assertThat(html).contains("Relatório de Visita Técnica", "Talhão 12", "Fazenda Boa Vista", "16/11/2026");
        assertThat(html).contains("segue em anexo (PDF, ", "240 KB", "relatorio-visit.pdf", "Carlos Técnico", "c@x.com");
        assertThat(html).contains("Visitas no período", "Última visita", "10/11/2026, Vistoria");
        assertThat(html).contains("#047857", "max-width: 600px", "font-size: 16px").doesNotContain("gradient", "<img", "src=", "url(");
    }

    @Test
    void render_hasAPlainTextVersion_andAPreheader() {
        RenderedReportEmail email = adapter.render(content("Olá!\n\nSegue o relatório.", "c@x.com"));

        assertThat(email.text()).contains("Olá, João Batista.", "Segue o relatório.", "Fazenda: Fazenda Boa Vista",
                "relatorio-visit.pdf", "c@x.com", "Visitas no período: 4", "PDF, 240 KB").doesNotContain("<");
        assertThat(email.html()).contains("Olá! Segue o relatório.");
    }

    @Test
    void render_withoutTechnicianEmail_omitsTheEmailLine() {
        String html = adapter.render(content("Olá", null)).html();

        assertThat(html).doesNotContain("a resposta vai direto para o técnico").contains("Carlos Técnico");
    }

    @Test
    void send_usesTheSameRenderedHtml_withReplyToAndThePdf() {
        byte[] pdf = "%PDF".getBytes();
        ReportEmailContent content = content("Olá", "carlos@safralogic.com");

        adapter.send(content, pdf);

        verify(sender).send(eq("joao@fazenda.com"), eq("carlos@safralogic.com"), eq("Carlos Técnico"),
                eq("Relatório - Talhão 12"), eq(adapter.render(content).html()), eq(adapter.render(content).text()),
                eq("relatorio-visit.pdf"), eq(pdf));
    }

    @Test
    void sizeLabel_usesBytesKilobytesAndMegabytes() {
        assertThat(ReportEmailAdapter.sizeLabel(900)).isEqualTo("900 B");
        assertThat(ReportEmailAdapter.sizeLabel(245_760)).isEqualTo("240 KB");
        assertThat(ReportEmailAdapter.sizeLabel(1_258_291)).isEqualTo("1,2 MB");
    }

    @Test
    void paragraphsOf_ignoresBlankBlocks_andNormalizesLineEndings() {
        assertThat(ReportEmailAdapter.paragraphsOf("a\r\nb\r\n\r\n\r\n  \r\nc")).hasSize(2);
        assertThat(ReportEmailAdapter.paragraphsOf("   ")).isEmpty();
    }

    @Test
    void reportWithoutField_omitsTheFieldRow_inHtmlAndText_withoutADash() {
        ReportEmailContent farmWide = new ReportEmailContent("João", "joao@fazenda.com", "Assunto", "Olá",
                "Carlos", null, "Relatório de Safra Completa", null, "Fazenda Boa Vista",
                LocalDate.of(2026, 11, 16), "r.pdf", 1000L, List.of());

        RenderedReportEmail email = adapter.render(farmWide);

        assertThat(email.html()).doesNotContain("Talhão").doesNotContain("—");
        assertThat(email.text()).doesNotContain("Talhão").doesNotContain("—").contains("Fazenda: Fazenda Boa Vista");
    }

    @Test
    void render_plainTextHasNoAllCapsHeading() {
        assertThat(adapter.render(content("Olá", null)).text()).contains("Dados do relatório")
                .doesNotContain("DADOS DO RELATÓRIO");
    }
}
