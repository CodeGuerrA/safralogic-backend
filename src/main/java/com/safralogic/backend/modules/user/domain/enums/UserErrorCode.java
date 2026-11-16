package com.safralogic.backend.modules.user.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// códigos de erro para o módulo de usuário
@Getter
@RequiredArgsConstructor
public enum UserErrorCode {

    // erros de criação
    USER_CREATION_FAILED("user.creation.failed"), // Falha genérica na criação (Keycloak ou DB)
    EMAIL_ALREADY_EXISTS("user.email.already.exists"), // Email já cadastrado no sistema

    // erros de geração
    USER_GENERATION_INVALID_NAME("user.generation.invalid.name"), // Nome inválido para geração

    // erro de gravação (criação, desativação, troca de papel: quem chama sabe qual operação foi)
    USER_SAVE_FAILED("user.save.failed"), // Falha técnica ao gravar o usuário no banco

    // erros de leitura
    USER_READ_FAILED("user.read.failed"), // Falha técnica ao consultar dados

    // erros de atualização
    USER_UPDATE_FAILED("user.update.failed"), // Erro ao tentar atualizar dados
    EMAIL_UNCHANGED("user.email.unchanged"), // Novo email idêntico ao atual
    USER_NOT_FOUND("user.not.found"), // ID ou Email não localizado
    EMAIL_CHANGE_WRONG_PASSWORD("user.email.change.wrong.password"), // Senha atual errada ao pedir a troca de e-mail
    EMAIL_CHANGE_TOKEN_INVALID("user.email.change.token.invalid"), // Link da troca de e-mail inválido, expirado ou já usado

    EMAIL_CHANGE_FLOW_CHANGED("user.email.change.flow.changed"), // Rota antiga de troca direta de e-mail (410)

    // erros de validação
    MANDATORY_PASSWORD_CHANGE("user.password.change.required"), // Troca de senha obrigatória
    PASSWORD_SAME_AS_CURRENT("user.password.unchanged"), // Nova senha igual à atual

    // erros de role
    ROLE_ASSIGNMENT_FAILED("role.assignment.failed"), // Falha ao atribuir ou remover role

    // erros de recuperação de senha
    RECOVERY_CODE_INVALID("recovery.code.invalid"), // Código de recuperação inválido ou expirado

    // erros de autenticação
    AUTHENTICATION_FAILED("auth.failed"), // Falha de autenticação
    TOKEN_REFRESH_FAILED("auth.token.refresh.failed"), // Falha na renovação do token
    LOGOUT_FAILED("auth.logout.failed"); // Falha ao realizar logout

    private final String messageKey;
}
