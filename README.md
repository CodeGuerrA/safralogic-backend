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
- **Secrets Management:** Credenciais injetadas via variáveis de ambiente (`.env`), nunca no código.
  Use `.env.example` como template.
- **Stateless Auth:** Configuração refinada de segurança stateless via JWT, eliminando riscos de CSRF.
- **Proteção de PII:** Padrões rigorosos de log para evitar exposição de dados sensíveis.

### 🏗️ Excelência em Engenharia
- **Hierarquia de Exceções:** Achatamento da árvore de herança para conformidade com a regra `S110` do SonarQube. Todas as exceções herdam diretamente de `BusinessException`.
- **Clean Code:** Remoção de imports redundantes, extração de literais duplicados para constantes e eliminação de código morto.
- **Acessibilidade (E-mail):** Templates de e-mail modernizados com CSS inline e conformidade WCAG AA.

### 📊 Status SonarCloud
Consulte os badges no topo deste README — eles refletem o estado atual da análise.
Números fixos não são mantidos aqui para não divergirem da realidade.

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
    ```bash
    cp .env.example .env
    ```
    Edite o `.env` e preencha as variáveis marcadas como `[OBRIGATÓRIA]`.
    Sem `POSTGRES_PASSWORD` o container do banco nem inicia.

3.  **Suba a stack completa:**
    ```bash
    docker compose up -d
    ```

    | Serviço | Porta no host | Observação |
    |---|---|---|
    | `postgres` | 5440 | banco principal |
    | `keycloak` | 8081 | console admin |
    | `keycloak-db` (MySQL) | 3310 | |
    | `redis` | 6382 | códigos de recuperação de senha |
    | `minio` | 9010 / 9011 | API / console |
    | `backend` | 8082 | API + Swagger |

    As portas são um bloco próprio para não colidir com outros projetos locais.
    Todas são configuráveis via `.env` (veja a seção 0 do `.env.example`).

4.  **Keycloak — realm automático:**
    O realm `safralogic-realm` (com o client `safralogic-client` e as roles
    `AGRONOMO`/`DEV`) é importado de `keycloak/realm-export.json` no primeiro boot.
    Só falta pegar o *Client Secret* em
    `http://localhost:8081` > `safralogic-realm` > Clients > `safralogic-client` >
    Credentials, e colar em `KEYCLOAK_CLIENT_SECRET` no `.env`.

5.  **Crie o primeiro usuário** (endpoint público, sem autenticação):
    ```bash
    curl -X POST http://localhost:8082/api/v1/users \
      -H "Content-Type: application/json" \
      -d '{"firstName":"Joao","lastName":"Silva","email":"joao@exemplo.com"}'
    ```
    A senha temporária vai por e-mail. Sem SMTP configurado, defina uma senha
    direto no console do Keycloak (Users > Credentials) e atribua a role `AGRONOMO`.

6.  **Alternativa — backend fora do Docker:**
    ```bash
    docker compose up -d postgres keycloak keycloak-db redis minio
    ./mvnw spring-boot:run
    ```
    Nesse modo as variáveis do `.env` precisam estar exportadas no shell.

### Rodando os testes
```bash
./mvnw clean test
```

---

## 📝 Padrões de Desenvolvimento
- **Nomenclatura:** Sem sufixos `DTO` ou `VO`. Uso de `Request`/`Response`.
- **Injeção de Dependência:** Uso obrigatório de `@RequiredArgsConstructor` (Constructor Injection).
- **Documentação:** Swagger/OpenAPI disponível em `/swagger-ui.html`.

---
_Desenvolvido sob os mandatos do **Antigravity Agent**._
