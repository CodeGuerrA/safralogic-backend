# Arquitetura do Projeto: Best Whip Connect Backend

Este documento detalha os padrões arquiteturais e princípios de design utilizados no projeto. Nosso objetivo é manter o código sustentável, testável e independente de frameworks.

## 1. Clean Architecture (Arquitetura Limpa) 🧅
Organizamos o código em camadas concêntricas para proteger a regra de negócio.

*   **Regra de Ouro:** Dependências apontam apenas para dentro. O Domínio não conhece ninguém.
*   **Camadas:**
    *   **Domain (Núcleo):** Entidades (`User`) e Regras. Código puro java.
    *   **Application (Casos de Uso):** Serviços e Orquestradores (`UserCreator`). Coordena o fluxo.
    *   **Infrastructure (Detalhes):** Banco de dados, Frameworks, Bibliotecas externas.
    *   **Interfaces/Adapters:** Converte dados entre o mundo externo e o domínio (`UserPersistenceAdapter`).

## 2. Hexagonal Architecture (Ports and Adapters) 🐝
Complementa a Clean Architecture explicitando como o domínio se comunica com o mundo.

*   **Ports (Portas):** Interfaces definidas *dentro* do domínio que dizem "Eu preciso salvar um usuário" (`UserPersistencePort`).
*   **Adapters (Adaptadores):** Implementações na infraestrutura que dizem "Eu sei salvar no Postgres usando JPA" (`UserPersistenceAdapter`).
*   **Vantagem:** Podemos trocar o banco de dados mudando apenas o adaptador, sem tocar em uma linha de regra de negócio.

## 3. SOLID Principles 🧱
Princípios para escrever classes limpas e manuteníveis.

*   **S - Single Responsibility (SRP):** Cada classe tem uma única responsabilidade.
    *   *Ex:* `UsernameGenerator` só gera nomes, não salva no banco.
*   **O - Open/Closed (OCP):** Classes abertas para extensão, fechadas para modificação.
    *   *Ex:* Estratégia de Exceptions, onde podemos adicionar novos `ErrorCodes` sem quebrar a lógica base.
*   **L - Liskov Substitution (LSP):** Subclasses devem poder substituir as pais.
    *   *Ex:* `UserDeleteException` é um `UserException` e pode ser tratada como tal.
*   **I - Interface Segregation (ISP):** Interfaces pequenas e específicas.
    *   *Ex:* `UserSavePort` (só salva) vs `UserQueryPort` (só busca).
*   **D - Dependency Inversion (DIP):** Depender de abstrações, não de implementações.
    *   *Ex:* `UserCreator` depende de `UserSavePort` (interface), não de `UserRepository` (classe concreta).

## 4. Modular Monolith (Monólito Modular) 📦
Uma estratégia de estruturação de projeto.

*   Em vez de dividir por camadas técnicas (`controllers`, `services`, `repositories`), dividimos por **Domínio** (`modules/user`, `modules/payment`).
*   Cada módulo tem sua própria Clean Architecture interna.
*   Facilita a extração futura para Microsserviços.

## 5. Domain-Driven Design (DDD) - Tático 🗺️
Conceitos para modelar o código o mais próximo possível da realidade do negócio.

*   **Entities:** Objetos com identidade única (`User`).
*   **Value Objects:** Objetos definidos por seus atributos, imutáveis (Ex: `Email`, `CPF`, `UserErrorCode`).
*   **Domain Services:** Lógicas que não pertencem a uma única entidade (`UsernameGenerator`).
*   **Ubiquitous Language:** Usar nomes que o negócio entende (`Orchestrator`, `Creator`) em vez de termos técnicos genéricos.

## 6. Tratamento de Erros Centralizado 🛡️
Um padrão de resiliência e experiência do desenvolvedor.

*   **Global Exception Handler:** Um componente central (`AdvancedGlobalExceptionHandler`) que captura qualquer erro não tratado a nível de controller.
*   **Custom Exceptions:** Exceções ricas (`UserException`) que carregam "code" e "metadata", permitindo que o Handler gere respostas JSON internacionalizadas e amigáveis para o Frontend.
