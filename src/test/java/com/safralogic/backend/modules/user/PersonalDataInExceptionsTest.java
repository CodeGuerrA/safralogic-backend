package com.safralogic.backend.modules.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.modules.user.application.orchestrator.SaveUserOrchestrator;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.adapter.UserPersistenceAdapter;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;

/**
 * O PostgreSQL escreve o valor na mensagem do erro ("Key (user_email)=(x) already exists"). Esse texto não pode
 * chegar ao log em WARN ou ERROR nem à mensagem da exceção, que o handler registra com a pilha inteira. A pessoa
 * se identifica por id; o erro, pela classe e pelo código.
 */
class PersonalDataInExceptionsTest {

    private static final String EMAIL = "ana.souza@fazenda.com";
    private static final String DUPLICATE_KEY = "could not execute statement; ERROR: duplicate key value violates "
            + "unique constraint \"uk_user_email\" Detail: Key (user_email)=(" + EMAIL + ") already exists.";

    private final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private ListAppender<ILoggingEvent> appender;
    private Level previousLevel;

    @BeforeEach
    void captureRootLogger() {
        appender = new ListAppender<>();
        appender.start();
        previousLevel = root.getLevel();
        root.setLevel(Level.INFO);
        root.addAppender(appender);
    }

    @AfterEach
    void releaseRootLogger() {
        root.detachAppender(appender);
        root.setLevel(previousLevel);
    }

    /** Tudo o que um arquivo de log mostraria em WARN ou acima: texto da linha e pilha com as causas. */
    private List<String> textAtWarnOrAbove() {
        List<String> text = new ArrayList<>();
        for (ILoggingEvent event : appender.list) {
            if (event.getLevel().isGreaterOrEqual(Level.WARN)) {
                text.add(event.getFormattedMessage());
                if (event.getThrowableProxy() != null) {
                    text.add(ThrowableProxyUtil.asString(event.getThrowableProxy()));
                }
            }
        }
        return text;
    }

    private static String messagesOfTheChain(Throwable thrown) {
        StringBuilder all = new StringBuilder();
        for (Throwable t = thrown; t != null; t = t.getCause()) {
            all.append(t.getMessage()).append('\n');
        }
        return all.toString();
    }

    private void assertNoEmailInLogsNorInTheThrown(Throwable thrown) {
        assertThat(thrown).isNotNull();
        assertThat(messagesOfTheChain(thrown)).doesNotContain(EMAIL);
        assertThat(textAtWarnOrAbove()).isNotEmpty().noneMatch(text -> text.contains(EMAIL));
    }

    @Test
    void creatingAUserThatTheDatabaseRefuses_keepsTheEmailOutOfLogAndException() {
        UserSavePort save = mock(UserSavePort.class);
        IdentityProviderPort identity = mock(IdentityProviderPort.class);
        when(identity.createUser(any())).thenReturn(new IdentityProviderCreationResponse("kc-new", "Temp#123"));
        when(save.save(any())).thenThrow(new DataIntegrityViolationException(DUPLICATE_KEY));
        SaveUserOrchestrator orchestrator = new SaveUserOrchestrator(save, identity, mock(UserRollbackPort.class),
                mock(NotificationPort.class));
        User user = UserFixture.validUser();

        Throwable thrown = catchThrowable(() -> orchestrator.execute(user));

        assertNoEmailInLogsNorInTheThrown(thrown);
    }

    @Test
    void savingAUserThatTheDatabaseRefuses_keepsTheEmailOutOfLogAndException() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException(DUPLICATE_KEY));
        UserPersistenceAdapter adapter = new UserPersistenceAdapter(repository, mock(UserPersistenceMapper.class));
        User user = UserFixture.validUser();

        Throwable thrown = catchThrowable(() -> adapter.save(user));

        assertNoEmailInLogsNorInTheThrown(thrown);
    }

    @Test
    void updatingTheEmailThatTheDatabaseRefuses_keepsTheEmailOutOfLogAndException() {
        UserRepository repository = mock(UserRepository.class);
        org.mockito.Mockito.doThrow(new DataIntegrityViolationException(DUPLICATE_KEY)).when(repository)
                .updateEmail(any(), any());
        UserPersistenceAdapter adapter = new UserPersistenceAdapter(repository, mock(UserPersistenceMapper.class));

        Throwable thrown = catchThrowable(() -> adapter.updateEmail("kc-1", EMAIL));

        assertNoEmailInLogsNorInTheThrown(thrown);
    }
}
