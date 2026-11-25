package com.safralogic.backend.modules.ai.application.port;

/**
 * Cota de mensagens do assistente por pessoa (o {@code sub} do token, não o IP): cada mensagem pode custar várias
 * chamadas ao modelo, e atrás do proxy todos os usuários podem vir do mesmo endereço, então o filtro por IP não
 * protege o custo.
 *
 * <p>A cota recarrega aos poucos, não de hora em hora: com o limite de 60 por hora, a pessoa recebe de volta 1
 * mensagem por minuto, até o teto de 60, e o contador não zera na virada da hora. Quem gasta tudo de uma vez
 * volta a poder mandar uma mensagem no minuto seguinte, e não só na hora seguinte.
 */
public interface AiUserQuotaPort {

    /** Gasta uma mensagem da cota da pessoa; falso quando ela já gastou as que tinha, até a próxima voltar. */
    boolean tryConsume(String userId);

    /** Quantas mensagens a pessoa pode mandar por hora; entra no aviso de limite. */
    int messagesPerHour();
}
