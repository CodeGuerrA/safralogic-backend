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
import com.safralogic.backend.modules.user.infrastructure.external.email.config.WebLinksProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeConfirmationContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.dto.EmailChangeNoticeContent;
import com.safralogic.backend.modules.user.infrastructure.external.email.service.EmailStrategyExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeConfirmationEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailChangeNoticeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.RecoveryCodeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.WelcomeEmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

/**
 * Os dois e-mails da troca: a confirmação vai ao endereço NOVO e o aviso ao ANTIGO, cada um com o seu link.
 * O executor é mock (nenhum e-mail real sai); os templates são renderizados de verdade.
 */
class EmailChangeEmailsTest {

    private final EmailStrategyExecutor executor = mock(EmailStrategyExecutor.class);
    private final EmailTemplateProcessor templates = realTemplates();
    private final EmailChangeConfirmationEmailStrategy confirmation = new EmailChangeConfirmationEmailStrategy(templates);
    private final EmailChangeNoticeEmailStrategy notice = new EmailChangeNoticeEmailStrategy(templates);
    private final EmailNotificationAdapter adapter = new EmailNotificationAdapter(executor,
            mock(WelcomeEmailStrategy.class), mock(RecoveryCodeEmailStrategy.class), confirmation, notice,
            new WebLinksProperties("https://app.exemplo.com/"));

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
    void notice_goesToTheCurrentAddress_andNamesTheNewOne() {
        adapter.sendEmailChangeNotice(user, "novo@fazenda.com", "tok-cancel", Duration.ofHours(1));

        ArgumentCaptor<EmailChangeNoticeContent> content = ArgumentCaptor.forClass(EmailChangeNoticeContent.class);
        verify(executor).execute(eq(user.getEmail()), eq(notice), content.capture());
        assertThat(content.getValue().cancelLink())
                .isEqualTo("https://app.exemplo.com/cancelar-troca-de-email?token=tok-cancel");

        String html = notice.buildContent(content.getValue());
        assertThat(html).contains("novo@fazenda.com")
                .contains("https://app.exemplo.com/cancelar-troca-de-email?token=tok-cancel")
                .contains("nada muda");
        // O aviso não carrega o link de confirmação: quem lê o e-mail antigo não confirma a troca
        assertThat(html).doesNotContain("confirmar-email");
        assertThat(notice.getSubject()).contains("SafraLogic");
    }
}
