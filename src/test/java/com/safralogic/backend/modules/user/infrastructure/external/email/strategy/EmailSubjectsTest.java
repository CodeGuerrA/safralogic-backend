package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.infrastructure.external.email.template.EmailTemplateProcessor;

/** Os e-mails do SafraLogic levam o nome do SafraLogic no assunto, nunca o de outro produto. */
class EmailSubjectsTest {

    private final EmailTemplateProcessor templates = mock(EmailTemplateProcessor.class);

    @Test
    void welcomeSubject_namesSafraLogic() {
        assertThat(new WelcomeEmailStrategy(templates).getSubject())
                .contains("SafraLogic")
                .doesNotContain("Best Whip");
    }

    @Test
    void recoveryCodeSubject_namesSafraLogic() {
        assertThat(new RecoveryCodeEmailStrategy(templates).getSubject())
                .contains("SafraLogic")
                .doesNotContain("Best Whip");
    }
}
