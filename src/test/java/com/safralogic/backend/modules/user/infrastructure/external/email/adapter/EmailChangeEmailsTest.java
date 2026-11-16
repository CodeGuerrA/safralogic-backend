package com.safralogic.backend.modules.user.infrastructure.external.email.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.modules.user.infrastructure.external.email.config.SupportProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.config.WebLinksProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeCompletedContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeConfirmationContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeCurrentAddressContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.service.EmailStrategyExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeCompletedEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeConfirmationEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeCurrentAddressEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.RecoveryCodeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.WelcomeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

/**
 * Os dois e-mails da troca: um ao endereço NOVO (confirmar) e outro ao ATUAL (confirmar e "não fui eu").
 * O executor é mock (nenhum e-mail real sai); os templates são renderizados de verdade.
 */
class EmailChangeEmailsTest {

    private final EmailStrategyExecutor executor = mock(EmailStrategyExecutor.class);
    private final EmailTemplateProcessor templates = realTemplates();
    private final EmailChangeConfirmationEmailStrategy confirmation = new EmailChangeConfirmationEmailStrategy(templates);
    private final EmailChangeCompletedEmailStrategy completed = new EmailChangeCompletedEmailStrategy(templates);
    private final EmailChangeCurrentAddressEmailStrategy currentAddress = new EmailChangeCurrentAddressEmailStrategy(templates);
    private final EmailNotificationAdapter adapter = new EmailNotificationAdapter(executor,
            mock(WelcomeEmailStrategy.class), mock(RecoveryCodeEmailStrategy.class), confirmation, currentAddress,
            completed, new WebLinksProperties("https://app.exemplo.com/"), new SupportProperties("suporte@safralogic.exemplo"));

    private final User user = UserFixture.validUser();

    private static EmailTemplateProcessor realTemplates() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/email/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return new EmailTemplateProcessor(engine);
    }

    @Test
    void confirmation_goesToTheNewAddress_withTheConfirmLink() {
        adapter.sendEmailChangeConfirmation(user, "novo@fazenda.com", "tok-confirm", Duration.ofHours(1));

        ArgumentCaptor<EmailChangeConfirmationContent> content = ArgumentCaptor.forClass(EmailChangeConfirmationContent.class);
        verify(executor).execute(eq("novo@fazenda.com"), eq(confirmation), content.capture());
        assertThat(content.getValue().link()).isEqualTo("https://app.exemplo.com/confirmar-email?token=tok-confirm");
        assertThat(content.getValue().validityMinutes()).isEqualTo(60);

        String html = confirmation.buildContent(content.getValue());
        assertThat(html).contains("https://app.exemplo.com/confirmar-email?token=tok-confirm").contains("60");
        assertThat(confirmation.getSubject()).contains("SafraLogic");
    }

    @Test
    void currentAddressEmail_hasTheConfirmLinkAndTheNotMeLink_andNamesTheNewAddress() {
        adapter.sendEmailChangeCurrentAddressConfirmation(user, "novo@fazenda.com", "tok-current", "tok-cancel",
                Duration.ofHours(1));

        ArgumentCaptor<EmailChangeCurrentAddressContent> content =
                ArgumentCaptor.forClass(EmailChangeCurrentAddressContent.class);
        verify(executor).execute(eq(user.getEmail()), eq(currentAddress), content.capture());
        assertThat(content.getValue().confirmLink())
                .isEqualTo("https://app.exemplo.com/confirmar-email?token=tok-current");
        assertThat(content.getValue().cancelLink())
                .isEqualTo("https://app.exemplo.com/cancelar-troca-de-email?token=tok-cancel");

        String html = currentAddress.buildContent(content.getValue());
        assertThat(html).contains("novo@fazenda.com")
                .contains("https://app.exemplo.com/confirmar-email?token=tok-current")
                .contains("https://app.exemplo.com/cancelar-troca-de-email?token=tok-cancel")
                .contains("os dois endereços confirmarem").contains("Não fui eu");
        // Cada endereço recebe só o seu link: o do endereço novo não vai neste e-mail
        assertThat(html).doesNotContain("tok-confirm");
        assertThat(currentAddress.getSubject()).contains("SafraLogic");
    }

    @Test
    void completedNotice_goesToTheOldAddress_withTheSupportContact() {
        adapter.sendEmailChangeCompleted("Maria", "velho@fazenda.com", "novo@fazenda.com");

        ArgumentCaptor<EmailChangeCompletedContent> content = ArgumentCaptor.forClass(EmailChangeCompletedContent.class);
        verify(executor).execute(eq("velho@fazenda.com"), eq(completed), content.capture());

        String html = completed.buildContent(content.getValue());
        assertThat(html).contains("novo@fazenda.com").contains("suporte@safralogic.exemplo").contains("Não foi você?");
    }

    @Test
    void completedNotice_withoutAConfiguredSupportAddress_stillTellsWhomToCall() {
        String html = completed.buildContent(new EmailChangeCompletedContent("Maria", "novo@fazenda.com", ""));

        assertThat(html).contains("contato de suporte do SafraLogic").doesNotContain("suporte@");
    }

    /* O nome vem do cadastro e o e-mail novo, de quem pediu a troca: nenhum dos dois pode virar HTML. */
    @Test
    void nameAndEmail_areEscapedInEveryTemplate() {
        String name = "<script>alert('x')</script>";
        String email = "\"><img src=x onerror=alert(1)>@x.com";

        String confirmationHtml = confirmation.buildContent(
                new EmailChangeConfirmationContent(name, "https://app.exemplo.com/confirmar-email?token=t", 60));
        String currentHtml = currentAddress.buildContent(new EmailChangeCurrentAddressContent(name, email,
                "https://app.exemplo.com/confirmar-email?token=t", "https://app.exemplo.com/cancelar-troca-de-email?token=c", 60));
        String completedHtml = completed.buildContent(new EmailChangeCompletedContent(name, email, "suporte@x.com"));

        for (String html : java.util.List.of(confirmationHtml, currentHtml, completedHtml)) {
            assertThat(html).doesNotContain("<script>alert").doesNotContain("<img src=x").contains("&lt;script&gt;");
        }
        assertThat(currentHtml).contains("&quot;&gt;&lt;img");
        assertThat(completedHtml).contains("&quot;&gt;&lt;img");
    }
}
