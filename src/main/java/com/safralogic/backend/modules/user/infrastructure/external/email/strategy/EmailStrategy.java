package com.safralogic.backend.modules.user.infrastructure.external.email.strategy;

/**
 * Interface Strategy (GoF) para diferentes tipos de email.
 *
 * <p>Cada implementacao define o assunto e constroi o conteudo HTML
 * a partir de um DTO tipado. Permite adicionar novos tipos de email
 * sem alterar codigo existente (Open/Closed Principle).</p>
 *
 * <p>Implementacoes:</p>
 * <ul>
 *   <li>{@link WelcomeEmailStrategy} - email de boas-vindas com senha temporaria</li>
 *   <li>{@link RecoveryCodeEmailStrategy} - email com codigo de recuperacao de senha</li>
 * </ul>
 *
 * @param <T> tipo do DTO de conteudo do email (ex: {@link WelcomeEmailContent})
 *
 * @see EmailStrategyExecutor
 */
public interface EmailStrategy<T> {

    /**
     * Retorna o assunto (subject) do email.
     *
     * @return assunto fixo do tipo de email
     */
    String getSubject();

    /**
     * Constroi o conteudo HTML do email a partir do DTO de dados.
     *
     * @param dto dados para popular o template
     * @return HTML renderizado pronto para envio
     * @throws EmailTemplateException se falhar ao processar o template
     */
    String buildContent(T dto);
}
