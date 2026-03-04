# 🛸 SafraLogic Backend

[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=bugs)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)

O **SafraLogic Backend** é uma plataforma robusta de gestão agropecuária inteligente, desenvolvida com os mais altos padrões de engenharia de software. O sistema utiliza uma arquitetura modular focada em escalabilidade, segurança e manutenibilidade.

---

## 🏛️ Arquitetura e Design

O projeto segue os princípios do **Antigravity Project Constitution**, garantindo um código limpo e orientado ao domínio.

*   **Arquitetura Hexagonal (Ports & Adapters):** Desacoplamento total entre a lógica de negócio (Core) e as tecnologias externas (Banco de Dados, Keycloak, APIs de IA).
*   **Modular Monolith:** Organização por domínios de negócio (User, Farm, Producer, Field, AgriLibrary), permitindo uma futura transição suave para microsserviços se necessário.
*   **Domínio Puro:** Entidades de domínio são POJOs puros, sem dependências de frameworks.

---

## 🚀 Tecnologias Utilizadas

*   **Linguagem:** Java 21 (LTS)
*   **Framework:** Spring Boot 3.x
*   **Segurança:** Keycloak (OAuth2 / OpenID Connect)
*   **Banco de Dados:** PostgreSQL (Principal) e MySQL (Keycloak)
*   **Cache/Messaging:** Redis
*   **IA:** OpenAI Integration
*   **Qualidade:** SonarCloud (Análise Estática)
*   **Infraestrutura:** Docker & Docker Compose

---

## 🛡️ Sprint de Qualidade e Segurança (Recent Updates)

Recentemente, o projeto passou por uma refatoração profunda para atingir o estado de **Zero Dívida Técnica**:

### 🔒 Segurança Avançada
- **Secrets Management:** Remoção total de credenciais hardcoded. Implementada injeção via variáveis de ambiente.
- **Stateless Auth:** Configuração refinada de segurança stateless via JWT, eliminando riscos de CSRF.
- **Proteção de PII:** Padrões rigorosos de log para evitar exposição de dados sensíveis.

### 🏗️ Excelência em Engenharia
- **Hierarquia de Exceções:** Achatamento da árvore de herança para conformidade com a regra `S110` do SonarQube. Todas as exceções herdam diretamente de `BusinessException`.
- **Clean Code:** Remoção de imports redundantes, extração de literais duplicados para constantes e eliminação de código morto.
- **Acessibilidade (E-mail):** Templates de e-mail modernizados com CSS inline e conformidade WCAG AA.

### 📊 Status SonarCloud
- **Bugs:** 0
- **Vulnerabilidades:** 0
- **Security Hotspots:** 0 (Revisados)
- **Technical Debt:** 0 horas

---

## 🛠️ Como Executar

### Pré-requisitos
- Docker e Docker Compose
- Java 21
- Maven 3.9+

### Passo a Passo
1.  **Clone o repositório:**
    ```bash
    git clone https://github.com/CodeGuerrA/safralogic-backend.git
    ```
2.  **Configure as variáveis de ambiente:**
    Crie um arquivo `.env` na raiz do projeto baseado nas chaves listadas em `docker-compose.yml`.
3.  **Suba a infraestrutura:**
    ```bash
    docker-compose up -d
    ```
4.  **Execute o backend:**
    ```bash
    ./mvnw spring-boot:run
    ```

---

## 📝 Padrões de Desenvolvimento
- **Nomenclatura:** Sem sufixos `DTO` ou `VO`. Uso de `Request`/`Response`.
- **Injeção de Dependência:** Uso obrigatório de `@RequiredArgsConstructor` (Constructor Injection).
- **Documentação:** Swagger/OpenAPI disponível em `/swagger-ui.html`.

---
_Desenvolvido sob os mandatos do **Antigravity Agent**._
