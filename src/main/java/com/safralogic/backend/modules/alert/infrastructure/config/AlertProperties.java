package com.safralogic.backend.modules.alert.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuração da rotina de alertas ({@code alerts.*}).
 *
 * @param soilReportMaxAgeMonths prazo do laudo de solo; o padrão (24) e a fonte estão em SoilReportExpiryPolicy
 * @param weatherHorizonDays dias à frente olhados para risco climático
 * @param overdueLookbackDays quanto tempo para trás uma operação pendente ainda gera aviso de atraso
 */
@ConfigurationProperties(prefix = "alerts")
public record AlertProperties(
        @DefaultValue("24") int soilReportMaxAgeMonths,
        @DefaultValue("7") int weatherHorizonDays,
        @DefaultValue("60") int overdueLookbackDays) {
}
