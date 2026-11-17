package com.safralogic.backend.modules.alert.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.safralogic.backend.modules.alert.api.controller.AlertController;
import com.safralogic.backend.modules.alert.api.mapper.AlertApiMapper;
import com.safralogic.backend.modules.alert.application.facade.AlertModuleFacadeImpl;
import com.safralogic.backend.modules.alert.application.service.CountUnreadAlertsService;
import com.safralogic.backend.modules.alert.application.service.ListAlertsService;
import com.safralogic.backend.modules.alert.application.service.MarkAlertReadService;
import com.safralogic.backend.modules.alert.application.service.MarkAllAlertsReadService;
import com.safralogic.backend.modules.alert.domain.port.AlertFindPort;
import com.safralogic.backend.modules.alert.domain.port.AlertReadMarker;
import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;
import com.safralogic.backend.shared.exception.handler.BusinessExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ExceptionResponseBuilder;
import com.safralogic.backend.shared.exception.handler.GenericExceptionHandler;
import com.safralogic.backend.shared.exception.handler.I18nMessageResolver;
import com.safralogic.backend.shared.exception.handler.PersistenceExceptionHandler;
import com.safralogic.backend.shared.exception.handler.SecurityExceptionHandler;
import com.safralogic.backend.shared.exception.handler.ValidationExceptionHandler;

/**
 * A rota de verdade com os tratadores de exceção de verdade (o AlertControllerTest os troca por mocks):
 * alerta de outro usuário responde 404 com a mensagem do módulo, e id que não é número responde 400, não 500.
 */
class AlertHttpErrorsTest {

    private final AlertFindPort find = mock(AlertFindPort.class);
    private final AlertReadMarker update = mock(AlertReadMarker.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(LocalDateTime.of(2026, 11, 16, 9, 0).atZone(zone).toInstant(), zone);
        var facade = new AlertModuleFacadeImpl(mock(ListAlertsService.class), mock(CountUnreadAlertsService.class),
                new MarkAlertReadService(find, update, clock), mock(MarkAllAlertsReadService.class));

        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        I18nMessageResolver resolver = new I18nMessageResolver(messages);
        ExceptionResponseBuilder builder = new ExceptionResponseBuilder();
        AdvancedGlobalExceptionHandler advice = new AdvancedGlobalExceptionHandler(
                new ValidationExceptionHandler(resolver, builder), new BusinessExceptionHandler(resolver, builder),
                mock(SecurityExceptionHandler.class), new PersistenceExceptionHandler(resolver, builder),
                new GenericExceptionHandler(resolver, builder));

        mvc = MockMvcBuilders.standaloneSetup(new AlertController(facade, new AlertApiMapper(clock)))
                .setControllerAdvice(advice)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("bruno").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void markRead_alertOfAnotherUser_is404WithTheModuleMessage() throws Exception {
        when(find.findByIdAndUserId(1L, "bruno")).thenReturn(Optional.empty()); // o alerta 1 é da Ana

        mvc.perform(put("/api/v1/alerts/1/read"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Alerta não encontrado"));
    }

    @Test
    void markRead_idThatIsNotANumber_is400_not500() throws Exception {
        mvc.perform(put("/api/v1/alerts/abc/read"))
                .andExpect(status().isBadRequest());
    }
}
