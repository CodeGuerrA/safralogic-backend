package com.safralogic.backend.modules.user.infrastructure.external.email.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** M2: o endereço do portal não tem padrão; vazio barra a subida e fora do perfil dev só https passa. */
class WebLinksPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void blankBaseUrl_isRejectedByValidation() {
        assertThat(validator.validate(new WebLinksProperties(""))).hasSize(1);
        assertThat(validator.validate(new WebLinksProperties("  "))).hasSize(1);
        assertThat(validator.validate(new WebLinksProperties(null))).hasSize(1);
        assertThat(validator.validate(new WebLinksProperties("https://app.exemplo.com"))).isEmpty();
    }

    @Test
    void outsideDev_httpFailsTheStartup_httpsPasses() {
        assertThatThrownBy(() -> new WebLinksHttpsGuard(new WebLinksProperties("http://localhost:5173")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("https");
        assertThatThrownBy(() -> new WebLinksHttpsGuard(new WebLinksProperties("HTTP://app.exemplo.com")))
                .isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new WebLinksHttpsGuard(new WebLinksProperties("https://app.exemplo.com")))
                .doesNotThrowAnyException();
    }

    @Test
    void theGuardOnlyExistsOutsideTheDevProfile() {
        var profile = WebLinksHttpsGuard.class.getAnnotation(org.springframework.context.annotation.Profile.class);
        assertThat(profile.value()).containsExactly("!dev");
    }

    @Test
    void link_dropsTheTrailingSlash() {
        assertThat(new WebLinksProperties("https://app.exemplo.com/").link("/confirmar-email", "tk"))
                .isEqualTo("https://app.exemplo.com/confirmar-email?token=tk");
    }
}
