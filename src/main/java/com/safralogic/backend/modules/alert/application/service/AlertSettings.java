package com.safralogic.backend.modules.alert.application.service;

/**
 * Janelas da rotina de alertas, de configuração.
 *
 * @param weatherHorizonDays quantos dias à frente as operações são olhadas para risco climático (o pedido
 *                           do Carlos é 7; a previsão do provedor chega a 16)
 * @param overdueLookbackDays quanto tempo para trás uma operação pendente ainda gera aviso de atraso; mais
 *                            velha que isso é abandono de cadastro, não atraso, e inundaria a lista
 */
public record AlertSettings(int weatherHorizonDays, int overdueLookbackDays) {
}
