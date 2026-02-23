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
    INVALID_EMAIL_FORMAT("user.email.invalid.format"), // Email fora do padrão (sem @, etc)

    // erros de geração
    USER_GENERATION_FAILED("user.generation.failed"), // Erro genérico na geração de usuário
    USER_GENERATION_INVALID_NAME("user.generation.invalid.name"), // Nome inválido para geração

    // erros de atualização
    USER_UPDATE_FAILED("user.update.failed"), // Erro ao tentar atualizar dados
    EMAIL_UNCHANGED("user.email.unchanged"), // Novo email idêntico ao atual
    USER_NOT_FOUND("user.not.found"), // ID ou Email não localizado

    // erros de deleção
    USER_DELETION_FAILED("user.deletion.failed"), // Erro ao remover usuário

    // erros de validação
    INVALID_PASSWORD("user.password.invalid"), // Senha atual incorreta
    PASSWORD_TOO_WEAK("user.password.too.weak"), // Senha nova não atende requisitos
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
