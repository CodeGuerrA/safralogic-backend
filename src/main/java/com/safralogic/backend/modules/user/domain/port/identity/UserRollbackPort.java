package com.safralogic.backend.modules.user.domain.port.identity;

/**
 * Interface que representa um "Output Port" (Porta de Saída) na Clean
 * Architecture/Hexagonal Architecture.
 *
 * Função: Definir um contrato de serviço que o núcleo da aplicação
 * (Domain/Application) precisa,
 * mas cujos detalhes de implementação pertencem à camada de infraestrutura
 * (Infrastructure).
 *
 * Como funciona:
 * - O Domínio/Aplicação declara esta interface para inverter a dependência. Ele
 * diz: "Eu preciso conseguir desfazer uma operação no sistema externo".
 * - A Infraestrutura implementa esta interface (ex: KeycloakRollbackStrategy).
 * - Em tempo de execução, a implementação concreta é injetada, permitindo que o
 * núcleo permaneça desacoplado de tecnologias externas (como Keycloak, Banco de
 * Dados, APIs, etc).
 */
public interface UserRollbackPort {
    void performRollback(String keycloakUserId, String username);
}
