package com.safralogic.backend.modules.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.orchestrator.SaveUserOrchestrator;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryGenerationService;
import com.safralogic.backend.modules.user.application.service.user.UsernameGeneratorAppService;
import com.safralogic.backend.modules.user.application.validator.UsernameGeneratorValidator;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.modules.user.domain.service.UsernameGenerator;
import com.safralogic.backend.modules.user.fixture.UserFixture;
import com.safralogic.backend.modules.user.infrastructure.repository.adapter.UserQueryAdapter;
import com.safralogic.backend.modules.user.infrastructure.repository.mapper.UserPersistenceMapper;
import com.safralogic.backend.shared.util.StringSanitizer;
import com.safralogic.backend.modules.user.domain.port.auth.PasswordRecoveryCodePort;
import com.safralogic.backend.modules.user.infrastructure.external.email.config.EmailSenderProperties;
import com.safralogic.backend.modules.user.infrastructure.external.email.exception.EmailTemplateException;
import com.safralogic.backend.modules.user.infrastructure.external.email.service.EmailSenderService;
import com.safralogic.backend.modules.user.infrastructure.external.email.service.EmailStrategyExecutor;
import com.safralogic.backend.modules.user.infrastructure.external.email.strategy.EmailStrategy;
import com.safralogic.backend.modules.user.infrastructure.external.redis.adapter.RedisPasswordRecoveryCodeAdapter;
import com.safralogic.backend.modules.user.infrastructure.repository.UserRepository;
import com.safralogic.backend.modules.user.infrastructure.repository.adapter.UserExistenceAdapter;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * O e-mail da pessoa é dado pessoal: não entra em log INFO, WARN nem ERROR dos serviços de recuperação de
 * senha, de envio e de checagem de existência. A convenção do projeto é e-mail e username só em DEBUG.
 */
class PersonalDataInLogsTest {

    private static final String EMAIL = "ana.souza@fazenda.com";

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

    private void assertNoTextAtInfoOrAbove(String personalData) {
        List<String> messages = appender.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).isNotEmpty();
        assertThat(messages).noneMatch(message -> message.contains(personalData));
    }

    private void assertNoEmailInLogs() {
        List<String> messages = appender.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).isNotEmpty();
        assertThat(messages).noneMatch(message -> message.contains(EMAIL));
    }

    @Test
    void generatingARecoveryCode_doesNotLogTheEmail() {
        new PasswordRecoveryGenerationService(mock(PasswordRecoveryCodePort.class)).generate(EMAIL);

        assertNoEmailInLogs();
    }

    @Test
    void redisFailures_doNotLogTheEmail() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new IllegalStateException("redis fora"));
        doThrow(new IllegalStateException("redis fora")).when(redis).delete(any(String.class));
        RedisPasswordRecoveryCodeAdapter adapter = new RedisPasswordRecoveryCodeAdapter(redis);

        catchThrowable(() -> adapter.save(EMAIL, "123456", Duration.ofMinutes(10)));
        catchThrowable(() -> adapter.get(EMAIL));
        catchThrowable(() -> adapter.incrementAttempts(EMAIL));
        catchThrowable(() -> adapter.clearAttempts(EMAIL));
        catchThrowable(() -> adapter.delete(EMAIL));

        assertNoEmailInLogs();
    }

    @Test
    void existenceCheckFailures_doNotLogTheEmailNorTheUsername() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.existsByEmailIncludingInactive(any())).thenThrow(new DataAccessResourceFailureException("banco fora"));
        when(repository.existsByUsernameIncludingInactive(any())).thenThrow(new DataAccessResourceFailureException("banco fora"));
        UserExistenceAdapter adapter = new UserExistenceAdapter(repository);

        catchThrowable(() -> adapter.existsByEmail(EMAIL));
        catchThrowable(() -> adapter.existsByUsername("ana.souza"));

        assertNoEmailInLogs();
        assertThat(appender.list.stream().map(ILoggingEvent::getFormattedMessage)).noneMatch(m -> m.contains("ana.souza"));
    }

    @Test
    void sendingEmail_neverLogsTheRecipientAtInfoOrAbove() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = mock(MimeMessage.class);
        when(sender.createMimeMessage()).thenReturn(message);
        EmailSenderService service = new EmailSenderService(sender, new EmailSenderProperties("noreply@safralogic.com"));

        service.send(EMAIL, "Assunto", "<p>oi</p>");
        doThrow(new MailSendException("smtp fora")).when(sender).send(any(MimeMessage.class));
        catchThrowable(() -> service.send(EMAIL, "Assunto", "<p>oi</p>"));
        catchThrowable(() -> service.recoverFromMailException(new MailSendException("smtp fora"), EMAIL, "Assunto", "<p>oi</p>"));

        assertNoEmailInLogs();
    }

    @Test
    @SuppressWarnings("unchecked")
    void templateFailure_doesNotLogTheEmail() {
        EmailStrategy<String> strategy = mock(EmailStrategy.class);
        when(strategy.getSubject()).thenReturn("Assunto");
        when(strategy.buildContent(any())).thenThrow(new EmailTemplateException("template quebrado", null, null));

        catchThrowable(() -> new EmailStrategyExecutor(mock(EmailSenderService.class)).execute(EMAIL, strategy, "x"));

        assertNoEmailInLogs();
    }

    @Test
    void creatingAUser_neverLogsTheUsernameAtInfoOrAbove_onSuccessOrFailure() {
        UserSavePort save = mock(UserSavePort.class);
        IdentityProviderPort identity = mock(IdentityProviderPort.class);
        User user = UserFixture.validUser();
        when(identity.createUser(any())).thenReturn(new IdentityProviderCreationResponse("kc-new", "Temp#123"));
        when(save.save(any())).thenAnswer(call -> call.getArgument(0)).thenThrow(new IllegalStateException("banco fora"));
        SaveUserOrchestrator orchestrator = new SaveUserOrchestrator(
                save, identity, mock(UserRollbackPort.class), mock(NotificationPort.class));

        orchestrator.execute(user);
        catchThrowable(() -> orchestrator.execute(UserFixture.validUser()));

        assertNoTextAtInfoOrAbove(user.getUsername());
    }

    @Test
    void keycloakBusinessFailure_whileCreatingAUser_doesNotLogTheUsername() {
        IdentityProviderPort identity = mock(IdentityProviderPort.class);
        when(identity.createUser(any())).thenThrow(
                new UserBusinessException(UserErrorCode.USER_CREATION_FAILED, "Keycloak indisponível", "x"));
        SaveUserOrchestrator orchestrator = new SaveUserOrchestrator(
                mock(UserSavePort.class), identity, mock(UserRollbackPort.class), mock(NotificationPort.class));
        User user = UserFixture.validUser();

        catchThrowable(() -> orchestrator.execute(user));

        assertNoTextAtInfoOrAbove(user.getUsername());
    }

    @Test
    void generatingAUsername_doesNotLogTheGeneratedUsernameAtInfoOrAbove() {
        UserFindPort find = mock(UserFindPort.class);
        when(find.findUsernamesByBaseUsername(any())).thenReturn(List.of());
        UsernameGeneratorAppService service = new UsernameGeneratorAppService(
                find, new StringSanitizer(), new UsernameGenerator(), new UsernameGeneratorValidator());

        String generated = service.generate("Ana", "Souza");

        assertThat(generated).isEqualTo("ana.souza");
        // Nada acima de DEBUG foi escrito: o apêndice só enxerga INFO, então a lista tem de estar vazia.
        assertThat(appender.list).noneMatch(event -> event.getFormattedMessage().contains(generated));
    }

    @Test
    void usernameLookupFailure_doesNotLogTheBaseUsername() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findUsernamesByBaseUsernameIncludingInactive(any()))
                .thenThrow(new DataAccessResourceFailureException("banco fora"));
        UserQueryAdapter adapter = new UserQueryAdapter(repository, mock(UserPersistenceMapper.class));

        catchThrowable(() -> adapter.findUsernamesByBaseUsername("ana.souza"));

        assertNoTextAtInfoOrAbove("ana.souza");
    }
}
