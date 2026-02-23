# Guia de Praticas de Codigo — Do Zero ao Avancado

Este guia explica TODAS as praticas de codigo que usamos no projeto. Foi escrito para que qualquer pessoa, mesmo sem experiencia previa nessas praticas, consiga entender e aplicar.

Cada secao comeca com uma analogia do mundo real, depois explica o conceito, e termina com exemplos de codigo mostrando o jeito CERTO e o jeito ERRADO.

---

## Indice

1. [Antes de Tudo — A Grande Ideia](#1-antes-de-tudo)
2. [Arquitetura Hexagonal](#2-arquitetura-hexagonal)
3. [SOLID](#3-solid)
4. [Clean Code](#4-clean-code)
5. [DRY — Don't Repeat Yourself](#5-dry)
6. [KISS — Keep It Simple, Stupid](#6-kiss)
7. [DDD — Domain-Driven Design](#7-ddd)
8. [POO — Programacao Orientada a Objetos](#8-poo)
9. [Quando os Principios se Contradizem](#9-conflitos)
10. [Mapa de Decisao Rapida](#10-mapa-de-decisao)
11. [Exemplo Final — Tudo Junto Certo](#11-tudo-certo)
12. [Exemplo Final — Tudo Junto Errado](#12-tudo-errado)

---

## 1. Antes de Tudo — A Grande Ideia

Imagine que voce esta construindo uma casa. Voce nao coloca os fios eletricos dentro dos canos de agua, certo? Cada sistema (eletrico, hidraulico, estrutural) fica separado, com sua propria funcao, e se comunica com os outros de forma organizada.

Software e igual. Os principios que vamos aprender sao as "regras de construcao" que garantem que o codigo:

- **Nao vire uma bagunca** quando crescer (SOLID, Clean Code)
- **Seja facil de trocar pecas** sem quebrar o resto (Arquitetura Hexagonal, DIP)
- **Nao tenha a mesma coisa escrita em dois lugares** (DRY)
- **Nao seja complicado sem necessidade** (KISS)
- **Fale a lingua do negocio**, nao a lingua do programador (DDD)
- **Proteja seus dados internos** de modificacoes externas descontroladas (POO)

Esses principios tem uma ordem de prioridade. Quando dois conflitam, o de cima vence:

```
1. Arquitetura Hexagonal  (as camadas sao sagradas)
2. DDD                    (o codigo fala a lingua do negocio)
3. SOLID + POO            (o design interno das classes)
4. Clean Code             (legibilidade)
5. DRY + KISS             (reuso e simplicidade)
```

Nao se preocupe em decorar tudo agora. Leia secao por secao, olhe os exemplos, e volte aqui para consultar quando precisar.

---

## 2. Arquitetura Hexagonal

### Analogia: Um restaurante

Imagine um restaurante:

- O **garcom** (API/Controller) recebe o pedido do cliente e leva para a cozinha. Ele nao cozinha.
- O **chef** (Application Service) organiza o preparo: "primeiro faz o molho, depois grelha a carne". Ele coordena, mas nao vai na fazenda buscar ingredientes.
- A **receita** (Domain) define AS REGRAS: "carne mal passada = 2 minutos de cada lado". A receita nao sabe se a carne veio do acougue X ou Y.
- O **fornecedor** (Infrastructure/Adapter) entrega os ingredientes. Se trocar de fornecedor, a receita nao muda.

Essa separacao e a Arquitetura Hexagonal. Cada parte tem sua funcao e nao invade a funcao da outra.

### O que e na pratica

O codigo e dividido em 4 camadas. Cada uma tem uma funcao unica:

```
┌─────────────────────────────────────────────────┐
│  API (Controller)                               │  ← Recebe requests HTTP
│    Garcom: recebe pedido, entrega resposta       │
├─────────────────────────────────────────────────┤
│  APPLICATION (Service, Facade, Validator)        │  ← Coordena o fluxo
│    Chef: organiza a sequencia de passos          │
├─────────────────────────────────────────────────┤
│  DOMAIN (Port, Entity, DTO, Exception, Enum)     │  ← As regras do negocio
│    Receita: define O QUE deve acontecer          │
├─────────────────────────────────────────────────┤
│  INFRASTRUCTURE (Adapter, Repository, Keycloak)  │  ← Conecta ao mundo externo
│    Fornecedor: entrega os ingredientes           │
└─────────────────────────────────────────────────┘
```

### A regra mais importante: quem conhece quem

As camadas de CIMA podem conhecer as de BAIXO, mas NUNCA ao contrario. O dominio (receita) NUNCA sabe detalhes da infraestrutura (fornecedor).

```
PERMITIDO (de cima para baixo):
  Controller conhece → Facade conhece → Service conhece → Port (interface)

PROIBIDO (de baixo para cima):
  Domain conhece Infrastructure?    NUNCA (a receita nao sabe o nome do acougue)
  Application conhece Adapter?      NUNCA (o chef nao sabe o telefone do fornecedor)
  Controller conhece Repository?    NUNCA (o garcom nao vai no estoque)
```

**Mas como o Service se comunica com o banco de dados se nao pode conhecer o Adapter?**

Atraves de **Ports**. Um Port e uma interface (um "contrato") que fica no Domain. O Domain diz: "eu preciso de alguem que saiba salvar um usuario". A Infrastructure implementa esse contrato.

```java
// ===== DOMAIN — define O QUE precisa (nao sabe o COMO) =====

// Isso e um Port. E uma interface. Tipo um contrato.
// Ele diz: "quem me implementar precisa saber fazer essas coisas"
public interface UserRoleAssignmentPort {
    void assignRole(String keycloakUserId, UserRole role);
    void removeRole(String keycloakUserId, UserRole role);
    List<String> getUserRoles(String keycloakUserId);
    void removeAllRoles(String keycloakUserId);
}
// Perceba: nenhum import de Keycloak, JPA, Spring aqui. Java puro.


// ===== INFRASTRUCTURE — define COMO faz =====

// Isso e um Adapter. Ele implementa o contrato do Port.
// Ele sabe que estamos usando Keycloak, mas o Domain nao precisa saber disso.
@Service
@RequiredArgsConstructor
public class KeycloakRoleAssignmentAdapter implements UserRoleAssignmentPort {

    private final KeycloakRoleAssigner keycloakRoleAssigner;  // classe que chama API do Keycloak

    @Override
    public void assignRole(String keycloakUserId, UserRole role) {
        try {
            keycloakRoleAssigner.assignRealmRole(keycloakUserId, role.name());
        } catch (WebApplicationException e) {
            // Converte erro tecnico do Keycloak em erro do nosso dominio
            throw new RoleAssignmentException("Erro ao atribuir role", keycloakUserId, role);
        }
    }

    // ... demais metodos
}
// Se amanha trocarmos Keycloak por Auth0, criamos um Auth0RoleAssignmentAdapter.
// O Service NAO muda. Ele so conhece o Port (interface).
```

### Por que ter DTOs separados por camada?

Cada camada tem seu proprio "formato de dados":

```
1. Cliente envia JSON → Controller recebe como CreateUserRequest (API DTO)
                         Este DTO tem validacoes (@NotBlank, @Email)

2. Controller converte → CreateUserData (Domain DTO)
                          Este DTO e Java puro, sem anotacoes de framework

3. Service passa para Port → Port recebe CreateUserData

4. Adapter converte → Chamada ao Keycloak ou JPA
                       Usa os tipos do framework internamente
```

**Por que nao usar o mesmo DTO em tudo?** Porque se o Keycloak mudar o formato dele, so o Adapter muda. Se mudar a validacao da API, so o DTO da API muda. Nenhuma camada "contagia" a outra.

### Tabela resumo — o que cada camada pode e nao pode

| Camada          | PODE fazer                                              | NAO PODE fazer                                      |
|-----------------|--------------------------------------------------------|------------------------------------------------------|
| **Domain**      | Definir interfaces (Ports), entidades, enums, excecoes  | Importar Spring, JPA, Keycloak, QUALQUER framework   |
| **Application** | Coordenar Services, chamar Ports, validar               | Importar classes concretas de Infrastructure          |
| **Infrastructure** | Implementar Ports, usar Keycloak, JPA, APIs externas | Conter regras de negocio                              |
| **API**         | Receber requests, validar formato, retornar responses   | Ter logica de negocio, acessar banco diretamente      |

---

## 3. SOLID

SOLID sao 5 principios de design de classes. O nome e uma sigla: **S**RP, **O**CP, **L**SP, **I**SP, **D**IP.

### S — Single Responsibility Principle (Principio da Responsabilidade Unica)

**Analogia**: Imagine um funcionario que e garcom, cozinheiro e caixa ao mesmo tempo. Se ele precisar ser substituido, quem vai assumir precisa saber fazer TRES coisas. E se mudar a forma de cozinhar, o garcom/caixa tambem e afetado.

**O principio**: Cada classe deve ter apenas UMA razao para mudar. Se voce precisa mudar a regra de validacao de roles, nao deveria precisar mexer na classe que atribui roles.

**Na pratica do projeto**: 1 Application Service = 1 operacao.

**ERRADO** — Uma classe faz 3 coisas diferentes:

```java
// Esta classe atribui, remove e valida roles.
// Se a regra de validacao mudar, mexemos aqui.
// Se a forma de atribuir mudar, mexemos aqui.
// Se a forma de remover mudar, mexemos aqui.
// Tres razoes para mudar = viola SRP.
@Service
@RequiredArgsConstructor
public class UserRoleService {

    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void assignRole(String keycloakId, UserRole role) {
        // ... atribui role
    }

    public void removeRole(String keycloakId, UserRole role) {
        // ... remove role
    }

    private void validateUserHasNoSystemRole(String keycloakId, UserRole role) {
        // ... valida se usuario ja tem role
    }
}
// Problema: se eu perguntar "o que essa classe faz?", a resposta e "varias coisas".
// O nome "UserRoleService" e generico — nao descreve uma acao especifica.
```

**CORRETO** — Cada classe faz UMA coisa:

```java
// Classe 1: so atribui role. Se a forma de atribuir mudar, so muda aqui.
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {

    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;

    public void assignRole(String keycloakId, UserRole role) {
        userRoleValidator.validateUserExists(keycloakId);
        userRoleValidator.validateUserHasNoSystemRole(keycloakId, role);
        userRoleAssignmentPort.removeAllRoles(keycloakId);
        userRoleAssignmentPort.assignRole(keycloakId, role);
    }
}
// Pergunta: "o que essa classe faz?" Resposta: "atribui role". Uma coisa so.

// Classe 2: so remove role.
@Service
@RequiredArgsConstructor
public class UserRoleRemover {

    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;

    public void removeRole(String keycloakId, UserRole role) {
        userRoleValidator.validateUserExists(keycloakId);
        userRoleAssignmentPort.removeRole(keycloakId, role);
    }
}

// Classe 3: so valida regras de role.
@Component
@RequiredArgsConstructor
public class UserRoleValidator {

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }

    public void validateUserHasNoSystemRole(String keycloakId, UserRole role) {
        // ... valida se ja tem role do sistema
    }
}
```

**Como saber se esta violando SRP?** Faca estas perguntas:
1. A classe tem mais de 1 metodo publico que faz coisas DIFERENTES? → Separe.
2. Tem metodos `validate*`, `check*`, `ensure*`? → Extraia para um `*Validator`.
3. Consigo explicar o que a classe faz em UMA frase curta? Se preciso de "e" (faz X **e** Y), ela faz demais.

---

### O — Open/Closed Principle (Aberto para Extensao, Fechado para Modificacao)

**Analogia**: Imagine uma tomada na parede. Voce pode plugar qualquer aparelho nela (extensivel), mas nao precisa reabrir a parede para isso (fechada para modificacao). A tomada aceita novos aparelhos sem mudar.

**O principio**: Voce deve conseguir adicionar funcionalidades novas sem alterar o codigo que ja existe e funciona.

**ERRADO** — Para adicionar um novo tipo, preciso mudar o metodo existente:

```java
// Toda vez que surge um novo tipo de email, eu MEXO neste metodo.
// Isso e perigoso: posso quebrar os tipos que ja funcionam.
public void sendEmail(String to, EmailType type) {
    if (type == EmailType.WELCOME) {
        // envia email de boas-vindas
    } else if (type == EmailType.PASSWORD_RESET) {
        // envia email de reset de senha
    }
    // Amanha preciso de CONFIRMATION... tenho que ABRIR este metodo e adicionar mais um if.
}
```

**CORRETO** — Cada tipo e uma classe separada. Adicionar novo tipo = criar nova classe:

```java
// Cada tipo de email e uma classe que implementa a mesma interface
public interface EmailStrategy {
    EmailType getType();
    void send(String to, Map<String, Object> variables);
}

// Tipo 1: ja existe e funciona
@Component
public class WelcomeEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.WELCOME; }
    public void send(String to, Map<String, Object> variables) { /* envia welcome */ }
}

// Tipo 2: ja existe e funciona
@Component
public class PasswordResetEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.PASSWORD_RESET; }
    public void send(String to, Map<String, Object> variables) { /* envia reset */ }
}

// Amanha preciso de CONFIRMATION? Crio uma classe nova.
// NAO mexo em NENHUM codigo existente. Nada que funcionava antes pode quebrar.
@Component
public class ConfirmationEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.CONFIRMATION; }
    public void send(String to, Map<String, Object> variables) { /* envia confirmacao */ }
}
```

**Quando NAO aplicar**: Se voce tem 2-3 tipos que NUNCA vao mudar, um if/else simples e mais pratico. Nao crie 5 classes para resolver algo que 3 linhas resolvem.

---

### L — Liskov Substitution Principle (Principio da Substituicao de Liskov)

**Analogia**: Se alguem me diz "me empresta um carro", eu espero que o carro ande para frente, freie e vire. Se eu receber um "carro" que nao freia, vou bater. Qualquer coisa que se diz "carro" precisa se comportar como carro.

**O principio**: Se uma classe implementa uma interface, ela deve cumprir TODOS os metodos dessa interface. Nao vale implementar e lancar "nao suportado".

**ERRADO** — A implementacao nao cumpre o contrato:

```java
public interface DocumentStoragePort {
    void save(String key, byte[] content);  // contrato diz: eu sei salvar
    byte[] load(String key);                // contrato diz: eu sei carregar
}

// Esta implementacao MENTE. Diz que sabe salvar, mas nao sabe.
@Component
public class ReadOnlyStorageAdapter implements DocumentStoragePort {

    @Override
    public byte[] load(String key) {
        return cloudStorage.download(key);  // este funciona
    }

    @Override
    public void save(String key, byte[] content) {
        throw new UnsupportedOperationException("Nao suportado!");
        // PROBLEMA: qualquer Service que chamar save() vai explodir em runtime.
        // O contrato PROMETEU que save funciona. Esta implementacao quebra a promessa.
    }
}
```

**CORRETO** — Divida a interface para que cada implementacao cumpra 100%:

```java
// Interface so de leitura
public interface DocumentReadPort {
    byte[] load(String key);
}

// Interface so de escrita
public interface DocumentWritePort {
    void save(String key, byte[] content);
}

// Esta implementacao cumpre 100% do que promete
@Component
public class ReadOnlyStorageAdapter implements DocumentReadPort {
    @Override
    public byte[] load(String key) {
        return cloudStorage.download(key);
    }
    // Nao implementa save porque nao PROMETE saber salvar.
}
```

---

### I — Interface Segregation Principle (Principio da Segregacao de Interface)

**Analogia**: Imagine um controle remoto com 200 botoes, mas voce so usa 5. Seria melhor ter um controle com so os botoes que voce precisa, certo?

**O principio**: Uma classe nao deve ser forcada a depender de metodos que nao usa. Se a interface tem 10 metodos e voce so usa 2, a interface e grande demais — divida.

**ERRADO** — Interface "gorda" que mistura tudo:

```java
// Uma interface que faz busca, persistencia, roles e email.
// Qualquer Service que precisar so de busca vai carregar tudo isso.
public interface UserPort {
    Optional<User> findById(String id);         // busca
    void save(User user);                        // persistencia
    void delete(String id);                      // persistencia
    void assignRole(String userId, UserRole r);  // roles
    void sendEmail(String to, String subject);   // email (!!!)
}
```

**CORRETO** — Interfaces pequenas e focadas:

```java
// Quem precisa buscar, injeta so isso
public interface UserFindPort {
    Optional<User> findByKeycloakId(String keycloakId);
}

// Quem precisa salvar/deletar, injeta so isso
public interface UserPersistencePort {
    void save(User user);
    void delete(String id);
}

// Quem precisa de roles, injeta so isso
public interface UserRoleAssignmentPort {
    void assignRole(String userId, UserRole role);
    void removeRole(String userId, UserRole role);
}

// Resultado: cada Service injeta SOMENTE o que precisa.
// Um Service de busca nao precisa saber que existe metodo de email.
```

---

### D — Dependency Inversion Principle (Principio da Inversao de Dependencia)

**Analogia**: Quando voce liga uma lampada na tomada, voce nao conecta os fios direto no gerador da Enel. Voce usa a TOMADA (interface). Se a Enel trocar o gerador, sua lampada continua funcionando.

**O principio**: Dependa de INTERFACES (tomadas), nao de IMPLEMENTACOES (geradores). No nosso projeto, Services dependem de Ports (interfaces), nunca de Adapters (implementacoes).

**ERRADO** — Service conectado direto na implementacao:

```java
// Este Service SABE que estamos usando Keycloak.
// Se trocar para Auth0, precisa reescrever ESTE Service.
import com.app.infrastructure.external.keycloak.adapter.KeycloakRoleAssignmentAdapter;

@Service
public class UserRoleAssigner {
    private final KeycloakRoleAssignmentAdapter adapter;  // classe CONCRETA!
}
```

**CORRETO** — Service conectado na interface (Port):

```java
// Este Service NAO SABE se e Keycloak, Auth0 ou qualquer outro.
// Ele so sabe que existe alguem que cumpre o contrato do Port.
import com.app.domain.port.identity.UserRoleAssignmentPort;

@Service
public class UserRoleAssigner {
    private final UserRoleAssignmentPort userRoleAssignmentPort;  // INTERFACE!
}
// Trocar Keycloak por Auth0 = criar novo Adapter. Este Service nao muda.
```

**Teste rapido**: Olhe cada `private final` no construtor da sua classe. E uma interface ou uma classe concreta? Se for concreta e nao for Validator/Utility local, e violacao.

---

## 4. Clean Code

### Analogia: Uma cozinha organizada

Imagine duas cozinhas. Na primeira, as facas estao na gaveta de facas, os temperos no rack de temperos, cada coisa no seu lugar. Na segunda, tem faca dentro da panela, sal no armario de pratos, e ninguem sabe onde esta nada.

Clean Code e a "cozinha organizada" do software. O objetivo e que qualquer pessoa abra o codigo e entenda o que esta acontecendo em segundos.

### Regras basicas

| Regra | Limite | Por que |
|-------|--------|---------|
| Tamanho maximo de um metodo | 20 linhas | Se tem mais, provavelmente faz coisas demais. Divida. |
| Niveis de aninhamento (if dentro de if) | Maximo 2 | Mais que 2 e confuso. Use "retorno antecipado" (early return). |
| Numeros magicos no codigo | Zero | `if (count >= 10)` — o que e 10? Use `MAX_ORDERS = 10`. |
| Codigo comentado | Zero | Se nao e mais usado, delete. O historico fica no Git. |
| Imports nao usados | Zero | E lixo visual. Delete. |

### Optional — como usar direito

`Optional` e uma caixa que PODE ou NAO ter algo dentro. O Java criou isso para acabar com `NullPointerException`.

```java
// CORRETO — se nao encontrar, lanca erro (porque a ausencia e um problema)
userFindPort.findByKeycloakId(id)
        .orElseThrow(() -> new UserNotFoundException(id));
// Traduzindo: "busque o usuario. Se nao achar, lance uma excecao dizendo que nao encontrou."

// CORRETO — se nao encontrar, tudo bem (porque a ausencia e um resultado valido)
Optional<User> user = userFindPort.findByKeycloakId(id);
// Traduzindo: "busque o usuario. Pode nao existir, e ta tudo bem."

// ERRADO — .get() sem verificar (pode explodir em runtime)
User user = userFindPort.findByKeycloakId(id).get();  // BOOM se nao existir!

// ERRADO — .orElse(null) (volta pro problema do null que Optional deveria resolver)
User user = userFindPort.findByKeycloakId(id).orElse(null);  // e dai? if (user != null)?
```

### Exceptions — quem trata onde (MUITO IMPORTANTE)

Imagine o erro como uma bola quente. Cada camada tem uma regra sobre essa bola:

```
INFRASTRUCTURE (Adapter):
    OBRIGATORIO pegar a bola quente.
    O Keycloak lancou um erro tecnico? O Adapter pega esse erro e transforma
    em um erro que o resto do sistema entende.

    Exemplo:
    try {
        keycloak.assignRole(userId, roleName);           // Keycloak pode lancar erro tecnico
    } catch (WebApplicationException e) {
        throw new RoleAssignmentException("Erro", e);   // transforma em erro do nosso dominio
    }

APPLICATION (Service/Facade):
    PROIBIDO pegar a bola. Deixa ela passar.
    Se o Adapter lancou RoleAssignmentException, o Service NAO tenta tratar.
    Ele deixa o erro subir naturalmente.

API (Controller):
    PROIBIDO pegar a bola. Deixa ela passar.
    O GlobalExceptionHandler (que fica no shared/) pega automaticamente
    e transforma em uma resposta HTTP bonita (400, 404, 500, etc.).

DOMAIN:
    PROIBIDO pegar a bola. O dominio so DEFINE as excecoes, nunca trata.
```

**O fluxo completo de um erro:**
```
1. Keycloak lanca WebApplicationException (erro tecnico)
2. → Adapter PEGA e lanca RoleAssignmentException (erro do nosso dominio)
3. → Service NAO pega, deixa subir
4. → Controller NAO pega, deixa subir
5. → GlobalExceptionHandler PEGA automaticamente
6. → Retorna HTTP 400 com mensagem bonita para o cliente
```

### Logs — cuidado com dados sensiveis

Logs sao como cameras de seguranca do sistema. Mas nao podemos gravar TUDO — existem dados sensiveis.

```java
// CORRETO — dados sensiveis so em nivel debug (nao aparece em producao)
log.info("Criando usuario");                    // sem dados sensiveis
log.debug("email={}, username={}", email, username);  // dados em debug (so aparece em dev)

// ERRADO — email no log.info (aparece em producao, qualquer pessoa pode ver)
log.info("Criando usuario com email={}", email);

// ERRADO — log.error sem o erro original (perde o rastreio da causa)
log.error("Erro: " + e.getMessage());           // so a mensagem, sem o stacktrace
// CORRETO
log.error("Erro ao criar usuario", e);          // passa a excecao inteira como ultimo parametro

// PROIBIDO SEMPRE — tokens e senhas em QUALQUER nivel
log.debug("token={}", accessToken);  // NUNCA. Nem em debug.
```

---

## 5. DRY — Don't Repeat Yourself

### Analogia: O numero de telefone

Imagine que voce anota o telefone do seu dentista em 3 cadernos diferentes. Um dia o dentista muda de numero. Voce atualiza em 1 caderno, esquece os outros 2. Agora 2 cadernos tem o numero errado.

Se voce tivesse anotado em UM lugar so e colocado "ver caderno principal" nos outros, bastaria atualizar 1 vez.

### O principio

Cada pedaco de logica deve existir em UM LUGAR SO. Se voce precisa mudar uma regra, deve alterar em UM arquivo so.

**ERRADO** — Mesma validacao copiada em 2 Services:

```java
// UserRoleAssigner.java
public void assignRole(String keycloakId, UserRole role) {
    // Este bloco verifica se o usuario existe
    userFindPort.findByKeycloakId(keycloakId)
            .orElseThrow(() -> new UserNotFoundException(keycloakId));
    // ...
}

// UserRoleRemover.java
public void removeRole(String keycloakId, UserRole role) {
    // O MESMO bloco copiado aqui. Se mudar a excecao, preciso lembrar de mudar nos 2.
    userFindPort.findByKeycloakId(keycloakId)
            .orElseThrow(() -> new UserNotFoundException(keycloakId));
    // ...
}
```

**CORRETO** — Logica em UM lugar so (Validator):

```java
// UserRoleValidator.java — a validacao existe em UM lugar so
@Component
@RequiredArgsConstructor
public class UserRoleValidator {

    private final UserFindPort userFindPort;

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }
}

// UserRoleAssigner.java — chama o Validator em vez de duplicar
public void assignRole(String keycloakId, UserRole role) {
    userRoleValidator.validateUserExists(keycloakId);  // delega
    // ...
}

// UserRoleRemover.java — chama o MESMO Validator
public void removeRole(String keycloakId, UserRole role) {
    userRoleValidator.validateUserExists(keycloakId);  // delega
    // ...
}
// Mudou a regra? Altera EM UM LUGAR SO (UserRoleValidator).
```

### Quando DRY NAO se aplica

DRY e sobre logica duplicada, nao sobre texto parecido:
- Mensagens de log parecidas? **NAO e DRY violation.** Cada log tem seu contexto.
- Mensagens de excecao parecidas? **NAO e DRY violation.** Cada excecao e unica.
- Duas regras de negocio diferentes que POR COINCIDENCIA sao iguais hoje? **NAO e DRY violation.** Elas podem divergir amanha.

---

## 6. KISS — Keep It Simple, Stupid

### Analogia: A porta

Voce quer entrar numa sala. Solucao simples: uma porta com macaneta. Solucao "engenheirada": uma porta com leitor de digital, reconhecimento facial, app no celular, e um painel de controle.

Se so precisa de uma macaneta, use uma macaneta.

### O principio

A solucao mais simples que resolve o problema e a melhor. So adicione complexidade quando tiver uma razao REAL, nao "vai que um dia precise".

### Sinais de que voce esta complicando demais

| Sinal | Problema | Solucao |
|-------|----------|---------|
| Interface com 1 unica implementacao | Abstracao que ninguem pediu | Remova a interface (exceto Ports da Hexagonal) |
| Factory/Strategy para 1 caso | Pattern desnecessario | Use a classe direta |
| Facade que so repassa para 1 Service | Camada que nao agrega valor | Controller chama o Service direto |
| Metodo com 5 parametros booleanos | Complexidade de fluxo | Divida em metodos separados |
| Classe wrapper que so chama outra | Indireção sem valor | Remova o wrapper |

**ERRADO** — 4 classes para enviar 1 tipo de email:

```java
// Interface (para que, se so tem 1 implementacao?)
public interface EmailStrategy { ... }

// Factory (para que, se so tem 1 tipo?)
public class EmailStrategyFactory { ... }

// Enum com 1 valor (para que?)
public enum EmailType { WELCOME }

// A unica implementacao
public class WelcomeEmailStrategy implements EmailStrategy { ... }

// Resultado: 4 arquivos para algo que 1 resolve.
```

**CORRETO** — 1 classe resolve:

```java
@Component
@RequiredArgsConstructor
public class WelcomeEmailSender {

    private final EmailPort emailPort;

    public void send(String to, String username) {
        emailPort.send(to, "welcome-template", Map.of("username", username));
    }
}
// Quando surgir o SEGUNDO tipo de email, AI SIM crie a interface e o pattern.
// Nao antes.
```

**O teste definitivo**: "Se eu deletar esta classe/camada, o sistema continua funcionando sem perda de clareza?" Se sim, ela nao deveria existir.

---

## 7. DDD — Domain-Driven Design

### Analogia: O idioma da empresa

Imagine que voce trabalha numa empresa de logistica. Todo mundo fala "despachar encomenda", "rastrear pacote", "notificar entrega". Ai chega um programador e escreve no codigo: `updateItem()`, `getData()`, `processEntity()`.

Ninguem entende o que o codigo faz. O gerente pergunta "onde esta a funcao de despachar?" e ninguem encontra porque no codigo ela se chama `processEntity`.

### O principio

O codigo deve usar as mesmas palavras que o negocio usa. Se a empresa diz "atribuir cargo", o codigo deve ter `assignRole`, nao `updateUser`.

### Linguagem Ubiqua — use as palavras do negocio

**ERRADO** — Verbos CRUD genericos que nao dizem nada:

```java
// O negocio diz "atribuir cargo ao usuario"
// O dev escreveu:
public void updateUser(String userId, String field, String value) {
    // "update" e generico. Update O QUE? O nome? O email? O cargo?
}

// O negocio diz "cancelar pedido"
// O dev escreveu:
public void deleteOrder(String orderId) {
    // "delete" e operacao de banco. O negocio diz "cancelar", nao "deletar".
    // Cancelar pode significar mudar status, nao apagar do banco.
}
```

**CORRETO** — Verbos que o negocio entende:

```java
// O negocio diz "atribuir cargo" → codigo diz assignRole
public void assignRole(String keycloakId, UserRole role) { ... }

// O negocio diz "cancelar pedido" → codigo diz cancel
public void cancel(String orderId) { ... }

// O negocio diz "criar usuario" → codigo diz create (aqui "criar" E o verbo do negocio)
public void create(CreateUserData data) { ... }
```

**Quando verbos CRUD sao OK?** Na camada de infraestrutura, porque la voce realmente esta fazendo operacoes de banco:

```java
// No repositorio, save() e findById() sao corretos — sao operacoes reais de banco
public interface OrderJpaRepository extends JpaRepository<OrderJpaEntity, Long> { }
```

### Onde cada tipo de logica deve ficar

```
REGRAS DE NEGOCIO (ex: "maximo 1 cargo por usuario"):
    → Application Validator ou Domain Service
    → NUNCA no Controller, Facade ou Adapter

ORQUESTRACAO (ex: "primeiro valida, depois salva, depois notifica"):
    → Application Service
    → Ele NAO decide regras, so coordena a ORDEM dos passos

CALCULOS PUROS (ex: "clientes fieis ganham 15% de desconto"):
    → Domain Service (Java puro, sem Spring, sem banco)
```

**ERRADO** — Regra de negocio no Controller:

```java
@RestController
public class OrderController {

    @PostMapping("/orders")
    public ResponseEntity<?> create(@RequestBody CreateOrderRequest request) {
        // PROBLEMA: a regra "maximo 100 itens" esta no Controller.
        // Se outro endpoint precisar dessa regra, vai duplicar.
        if (request.quantity() > 100) {
            return ResponseEntity.badRequest().body("Maximo 100 itens");
        }
        orderFacade.create(request);
        return ResponseEntity.status(201).build();
    }
}
```

**CORRETO** — Controller so delega, regra fica no Validator:

```java
@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderModuleFacade orderModuleFacade;

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@RequestBody @Valid CreateOrderRequest request) {
        // So delega. Se quantity > 100, o Validator lanca excecao automaticamente.
        orderModuleFacade.createOrder(request.userId(), request.product(), request.quantity());
    }
}

// A regra fica aqui — centralizada, reutilizavel
@Component
public class OrderValidator {
    private static final int MAX_ITEMS = 100;

    public void validateQuantity(int quantity) {
        if (quantity > MAX_ITEMS) {
            throw new OrderValidationException("Maximo " + MAX_ITEMS + " itens");
        }
    }
}
```

---

## 8. POO — Programacao Orientada a Objetos

### Analogia: Um cofre

Um cofre guarda dinheiro. Voce nao enfia a mao dentro do cofre para pegar notas avulsas — voce usa a INTERFACE do cofre (a porta com senha). O cofre controla como o dinheiro entra e sai.

Se o dinheiro ficasse numa mesa sem protecao, qualquer um poderia pegar, trocar, ou perder notas.

### Os 4 pilares

#### 1. Encapsulamento — "proteja seus dados"

Os campos de uma classe devem ser PRIVADOS. O mundo externo interage pelos metodos publicos. Isso garante que ninguem mexa nos dados de forma errada.

**Conceito chave — Tell, Don't Ask** (Diga, Nao Pergunte):
- **Ask** (errado): "Qual seu status? Se for PENDING, eu vou mudar para CONFIRMED."
- **Tell** (certo): "Confirme-se." O objeto sabe como fazer isso internamente.

**ERRADO** — Campos publicos, qualquer um altera sem controle:

```java
public class BankAccount {
    public double balance;    // qualquer codigo pode fazer: account.balance = -9999;
    public String status;     // qualquer codigo pode fazer: account.status = "ABCXYZ";
}

// No Service — logica FORA do objeto ("Ask": pergunta e decide)
BankAccount account = findAccount(id);
if (account.status.equals("ACTIVE")) {           // pergunta o status
    if (account.balance >= amount) {              // pergunta o saldo
        account.balance = account.balance - amount;  // manipula direto
    }
}
// Problema: essa regra de saque esta no Service. Se outro Service precisar sacar,
// vai copiar TODA essa logica. E se esquecer o if do status? Bug.
```

**CORRETO** — Campos privados, o objeto controla seus proprios dados:

```java
public class BankAccount {
    private double balance;     // privado — ninguem de fora acessa direto
    private String status;

    // O objeto SABE como sacar. Voce nao precisa perguntar nada.
    public void withdraw(double amount) {
        if (!"ACTIVE".equals(this.status)) {
            throw new AccountInactiveException();   // o OBJETO valida
        }
        if (this.balance < amount) {
            throw new InsufficientFundsException();  // o OBJETO valida
        }
        this.balance -= amount;  // o OBJETO modifica
    }

    public double getBalance() {
        return this.balance;  // leitura permitida via getter
    }
}

// No Service — so diz o que quer ("Tell": diga ao objeto)
BankAccount account = findAccount(id);
account.withdraw(amount);  // "saque 100 reais" — o objeto sabe as regras
// Se outro Service precisar sacar, chama o MESMO metodo. Sem duplicacao. DRY de graca.
```

**Copia defensiva** — quando retornar listas, retorne uma copia:

```java
public class Order {
    private List<String> items = new ArrayList<>();

    // ERRADO — retorna a lista original (qualquer um pode adicionar/remover itens)
    public List<String> getItems() {
        return this.items;  // quem receber pode fazer getItems().clear() e apagar tudo!
    }

    // CORRETO — retorna uma copia (a lista original fica protegida)
    public List<String> getItems() {
        return List.copyOf(this.items);  // copia imutavel
    }
}
```

#### 2. Heranca — "prefira composicao"

Heranca e quando uma classe "herda" tudo de outra (campos, metodos). Parece util, mas cria acoplamento forte. Se mudar a classe pai, TODAS as filhas sao afetadas.

**ERRADO** — Heranca profunda (4 niveis):

```java
public class BaseEntity { ... }
public class AuditableEntity extends BaseEntity { ... }           // nivel 2
public class SoftDeletableEntity extends AuditableEntity { ... }  // nivel 3
public class User extends SoftDeletableEntity { ... }             // nivel 4
// User herda de 3 classes. Mudar qualquer uma pode quebrar User.
// E se User precisar de soft delete mas NAO de auditoria? Impossivel separar.
```

**CORRETO** — Composicao (cada classe USA o que precisa):

```java
public class User {
    private final AuditInfo auditInfo;        // TEM auditoria (composicao)
    private final SoftDeleteInfo deleteInfo;   // TEM soft delete (composicao)
    private String name;
}

public class Product {
    private final AuditInfo auditInfo;        // TEM auditoria
    // NAO tem soft delete — nao precisa
    private String name;
}
// Cada classe usa SOMENTE o que precisa. Mudar AuditInfo nao afeta SoftDeleteInfo.
```

**Quando heranca E certa**: relacoes "E UM" genuinas, com no maximo 3 niveis:

```java
// UserNotFoundException "E UMA" BusinessException — faz sentido
public abstract class BusinessException extends RuntimeException { ... }
public class UserNotFoundException extends BusinessException { ... }
```

#### 3. Polimorfismo — "cada um responde do seu jeito"

Em vez de perguntar "que tipo voce e?" com if/else, voce chama o metodo e cada tipo responde diferente.

```java
// ERRADO — if/else perguntando o tipo
if (type == ReportType.PDF) {
    generatePdf(data);
} else if (type == ReportType.EXCEL) {
    generateExcel(data);
}

// CORRETO — cada tipo sabe se gerar
ReportGenerator generator = generators.get(type);  // pega o gerador certo automaticamente
generator.generate(data);                           // chama o metodo — cada tipo faz do seu jeito
```

#### 4. Abstracao — "esconda os detalhes"

O contrato publico (interface) mostra O QUE faz. Os detalhes de COMO faz ficam escondidos.

```java
// ERRADO — o nome do metodo expoe detalhes internos
public interface AuthPort {
    AccessTokenResponse authenticateWithKeycloak(String user, String pass);
    // Quem chama SABE que e Keycloak. Se trocar, o nome fica errado.
}

// CORRETO — o contrato fala de negocio, nao de implementacao
public interface AuthPort {
    AuthTokenResult authenticate(String user, String pass);
    // Quem chama nao sabe (e nao precisa saber) se e Keycloak, Auth0 ou Firebase.
}
```

---

## 9. Quando os Principios se Contradizem

Na vida real, os principios as vezes puxam para lados opostos. Isso e NORMAL e acontece em todo projeto. O segredo e saber QUAL principio deve vencer em cada situacao.

Lembre-se da hierarquia de prioridade:

```
1. Arquitetura Hexagonal  (SEMPRE vence)
2. DDD                    (quase sempre vence)
3. SOLID + POO            (vence na maioria dos casos)
4. Clean Code             (vence se nao conflitar com os acima)
5. DRY + KISS             (cedem quando os de cima exigem)
```

Agora vamos ver cada conflito com exemplos reais de codigo.

---

### 9.1 DRY vs KISS (o mais comum)

**O conflito**: Eliminar duplicacao (DRY) pode exigir criar classes extras, e criar classes extras pode ser complicar sem necessidade (viola KISS).

**Como decidir**: Depende do TAMANHO da duplicacao e se ja existe um lugar natural para extrair.

#### Cenario A — Duplicacao pequena (1-2 linhas). KISS vence.

Imagine que dois Services fazem a mesma chamada simples de log:

```java
// UserRoleAssigner.java
public void assignRole(String keycloakId, UserRole role) {
    log.info("Operacao iniciada para role={}", role);   // <-- linha "duplicada"
    // ... logica de atribuir
}

// UserRoleRemover.java
public void removeRole(String keycloakId, UserRole role) {
    log.info("Operacao iniciada para role={}", role);   // <-- mesma linha
    // ... logica de remover
}
```

**DRY diria**: "Essa linha esta duplicada! Extraia para um metodo compartilhado!"

**Resultado se aplicar DRY cegamente** (ERRADO — overengineering):

```java
// Criar uma classe SO para centralizar 1 linha de log? Exagero.
@Component
public class RoleOperationLogger {
    public void logOperationStarted(UserRole role) {
        log.info("Operacao iniciada para role={}", role);
    }
}

// Agora cada Service precisa injetar MAIS uma dependencia so para 1 linha de log:
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;
    private final RoleOperationLogger roleOperationLogger;  // dependencia extra para 1 linha!

    public void assignRole(String keycloakId, UserRole role) {
        roleOperationLogger.logOperationStarted(role);  // mais complexo que o original
        // ...
    }
}
// Resultado: MAIS classes, MAIS dependencias, MAIS complexidade. Tudo para evitar 1 linha duplicada.
// KISS diz: isso nao vale a pena.
```

**DECISAO CORRETA — KISS vence**: Mantenha a duplicacao. Uma linha de log nao e "logica de negocio" — e contexto local. Cada Service tem seu proprio contexto de logging.

#### Cenario B — Duplicacao grande (3+ linhas de logica real). DRY vence.

Agora imagine que a duplicacao e de logica de VALIDACAO — algo que, se mudar, precisa mudar em todos os lugares:

```java
// UserRoleAssigner.java
public void assignRole(String keycloakId, UserRole role) {
    // Estas 2 linhas sao uma REGRA DE NEGOCIO duplicada
    userFindPort.findByKeycloakId(keycloakId)
            .orElseThrow(() -> new UserNotFoundException(keycloakId));

    userRoleAssignmentPort.assignRole(keycloakId, role);
}

// UserRoleRemover.java
public void removeRole(String keycloakId, UserRole role) {
    // MESMA regra copiada. Se a excecao mudar, preciso lembrar de mudar nos 2.
    userFindPort.findByKeycloakId(keycloakId)
            .orElseThrow(() -> new UserNotFoundException(keycloakId));

    userRoleAssignmentPort.removeRole(keycloakId, role);
}
```

**Por que DRY vence aqui?** Porque e LOGICA DE NEGOCIO (verificar existencia de usuario), nao e contexto local (como um log). Se amanha a regra mudar (ex: alem de verificar existencia, verificar se o usuario esta ativo), voce precisaria lembrar de mudar em TODOS os Services. Esqueceu um? Bug.

**DECISAO CORRETA — DRY vence**: Extraia para o Validator que JA EXISTE no contexto (sem criar classe nova):

```java
// UserRoleValidator.java — a validacao existe em UM lugar so
@Component
@RequiredArgsConstructor
public class UserRoleValidator {

    private final UserFindPort userFindPort;

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }
}

// UserRoleAssigner.java — chama o Validator
public void assignRole(String keycloakId, UserRole role) {
    userRoleValidator.validateUserExists(keycloakId);  // DRY: UM lugar so
    userRoleAssignmentPort.assignRole(keycloakId, role);
}

// UserRoleRemover.java — chama o MESMO Validator
public void removeRole(String keycloakId, UserRole role) {
    userRoleValidator.validateUserExists(keycloakId);  // DRY: UM lugar so
    userRoleAssignmentPort.removeRole(keycloakId, role);
}
// Mudou a regra? Altera EM UM LUGAR SO. Sem risco de esquecer.
```

**Resumo DRY vs KISS:**

| Situacao | Quem vence | Motivo |
|----------|------------|--------|
| 1-2 linhas de log/formatacao duplicadas | KISS | Nao justifica criar classe/metodo extra |
| 1-2 linhas de logica, mas ja existe classe para extrair (ex: Validator) | DRY | Sem custo extra — o lugar ja existe |
| 3+ linhas de logica de negocio duplicadas | DRY | Risco de inconsistencia justifica a extracao |
| Mensagens de excecao ou log parecidas | Nenhum | NAO e duplicacao — cada uma tem contexto proprio |

---

### 9.2 SRP vs KISS

**O conflito**: Separar responsabilidades (SRP) pode criar muitas classes pequenas demais, cada uma com 1 metodo trivial — o que parece overengineering (viola KISS).

**Como decidir**: SRP vence quando as responsabilidades mudam por razoes DIFERENTES. KISS vence quando a separacao criaria uma classe que nao tem valor sozinha.

#### Cenario — Validator com 2 metodos de validacao relacionados

O `UserRoleValidator` tem dois metodos: `validateUserExists()` e `validateUserHasNoSystemRole()`. Um purista de SRP diria: "sao duas responsabilidades — separe!"

**Se aplicar SRP cegamente** (ERRADO — overengineering):

```java
// Classe 1: so verifica existencia (1 metodo de 2 linhas)
@Component
@RequiredArgsConstructor
public class UserExistenceValidator {

    private final UserFindPort userFindPort;

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }
}
// Uma classe INTEIRA para 2 linhas? E exagero.

// Classe 2: so verifica role
@Component
@RequiredArgsConstructor
public class UserSystemRoleValidator {

    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void validateUserHasNoSystemRole(String keycloakId, UserRole role) {
        // ... validacao de role
    }
}

// Agora cada Service precisa injetar DUAS dependencias de validacao:
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserExistenceValidator userExistenceValidator;     // dependencia 1
    private final UserSystemRoleValidator userSystemRoleValidator;   // dependencia 2

    public void assignRole(String keycloakId, UserRole role) {
        userExistenceValidator.validateUserExists(keycloakId);
        userSystemRoleValidator.validateUserHasNoSystemRole(keycloakId, role);
        // ...
    }
}
// Resultado: 2 classes de 1 metodo cada, mais dependencias nos Services.
// Ganhamos separacao pura, mas perdemos simplicidade.
```

**DECISAO CORRETA — KISS vence**: Mantenha ambos no mesmo Validator. Ambos servem ao mesmo CONTEXTO (operacoes de role):

```java
// As duas validacoes servem ao mesmo contexto: "preparar operacao de role"
// Nao ha valor em separar em 2 classes
@Component
@RequiredArgsConstructor
public class UserRoleValidator {

    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }

    public void validateUserHasNoSystemRole(String keycloakId, UserRole role) {
        List<String> currentRoles = userRoleAssignmentPort.getUserRoles(keycloakId);
        for (String currentRole : currentRoles) {
            if (SYSTEM_ROLE_NAMES.contains(currentRole)) {
                throw new RoleAssignmentException(
                        "Usuario ja possui um cargo atribuido", keycloakId, role);
            }
        }
    }
}
// Uma classe com 2 metodos do mesmo contexto e mais simples que 2 classes de 1 metodo.
```

**Quando SRP VENCERIA KISS?** Quando as responsabilidades mudam por razoes totalmente diferentes. Exemplo: se `validateUserExists` passasse a ser usado por 5 modulos diferentes (Orders, Payments, Reports, etc.), faria sentido extrair para uma classe generica `UserExistenceValidator` no modulo `shared`. Mas enquanto so e usado no contexto de roles, KISS vence.

---

### 9.3 SRP vs DRY

**O conflito**: Aplicar SRP (cada classe faz 1 coisa) pode criar classes que duplicam logica entre si. Se juntarmos tudo para evitar duplicacao, violamos SRP.

**Como decidir**: NUNCA junte classes para resolver DRY. Extraia a parte duplicada para uma TERCEIRA classe.

#### Cenario — Dois Services que precisam da mesma validacao

```java
// UserRoleAssigner — responsabilidade: atribuir role
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void assignRole(String keycloakId, UserRole role) {
        // Validacao duplicada ↓
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
        userRoleAssignmentPort.assignRole(keycloakId, role);
    }
}

// UserRoleRemover — responsabilidade: remover role
@Service
@RequiredArgsConstructor
public class UserRoleRemover {
    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void removeRole(String keycloakId, UserRole role) {
        // MESMA validacao duplicada ↓
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
        userRoleAssignmentPort.removeRole(keycloakId, role);
    }
}
```

**Solucao ERRADA — juntar tudo (resolve DRY, viola SRP)**:

```java
// Agora NAO tem duplicacao, mas a classe faz 2 coisas
@Service
@RequiredArgsConstructor
public class UserRoleService {  // nome generico = sinal de SRP violado
    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    public void assignRole(String keycloakId, UserRole role) {
        validateExists(keycloakId);  // sem duplicacao...
        userRoleAssignmentPort.assignRole(keycloakId, role);
    }

    public void removeRole(String keycloakId, UserRole role) {
        validateExists(keycloakId);  // sem duplicacao...
        userRoleAssignmentPort.removeRole(keycloakId, role);
    }

    private void validateExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }
}
// Problema: 1 classe com 2 operacoes publicas (assign + remove).
// Se a logica de assign ficar complexa, remove e afetado. Mudam por razoes diferentes.
```

**Solucao CORRETA — terceira classe (resolve DRY E SRP ao mesmo tempo)**:

```java
// Classe 1: so valida (SRP)
@Component
@RequiredArgsConstructor
public class UserRoleValidator {
    private final UserFindPort userFindPort;

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
    }
}

// Classe 2: so atribui (SRP) — sem duplicacao (DRY)
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;  // injeta o Validator

    public void assignRole(String keycloakId, UserRole role) {
        userRoleValidator.validateUserExists(keycloakId);  // delega
        userRoleAssignmentPort.assignRole(keycloakId, role);
    }
}

// Classe 3: so remove (SRP) — sem duplicacao (DRY)
@Service
@RequiredArgsConstructor
public class UserRoleRemover {
    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;  // injeta o MESMO Validator

    public void removeRole(String keycloakId, UserRole role) {
        userRoleValidator.validateUserExists(keycloakId);  // delega
        userRoleAssignmentPort.removeRole(keycloakId, role);
    }
}
// 3 classes, cada uma com 1 responsabilidade, sem duplicacao. SRP + DRY satisfeitos.
```

**Regra de ouro**: Quando SRP e DRY conflitam, a resposta quase sempre e uma terceira classe (Validator, Mapper, Helper) que centraliza a parte duplicada.

---

### 9.4 Hexagonal vs KISS

**O conflito**: A Arquitetura Hexagonal exige Ports (interfaces no Domain), Adapters (implementacoes na Infrastructure) e DTOs separados por camada. Isso parece "muita classe para pouca coisa" — viola KISS?

**Como decidir**: Hexagonal SEMPRE vence. As camadas protegem o dominio de mudancas externas. Essa "complexidade" e o preco da independencia.

#### Cenario — Service que precisa buscar usuario

**Opcao KISS (ERRADO — viola Hexagonal)**:

```java
// Service chama o Repository direto. "Simples", certo?
import com.app.infrastructure.repository.UserJpaRepository;  // import de infra!

@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserJpaRepository userRepository;  // classe CONCRETA de infra

    public void assignRole(String keycloakId, UserRole role) {
        UserJpaEntity entity = userRepository.findByKeycloakId(keycloakId);
        // Problema 1: Service sabe que usamos JPA e conhece UserJpaEntity
        // Problema 2: Se trocar JPA por MongoDB, preciso REESCREVER este Service
        // Problema 3: Domain importa Infrastructure — inversao de dependencia quebrada
    }
}
// Parece mais simples, mas criou ACOPLAMENTO.
// Trocar o banco = reescrever todos os Services.
```

**Opcao Hexagonal (CORRETO — KISS cede)**:

```java
// ===== DOMAIN — Port (interface) =====
public interface UserFindPort {
    Optional<User> findByKeycloakId(String keycloakId);
}
// "Mas e UMA interface para UM metodo! Nao e exagero?"
// NAO. Essa interface e o que PROTEGE seu Service de saber se e JPA, Mongo ou API.

// ===== INFRASTRUCTURE — Adapter (implementacao) =====
@Service
@RequiredArgsConstructor
public class UserPersistenceAdapter implements UserFindPort {
    private final UserJpaRepository repository;
    private final UserPersistenceMapper mapper;

    @Override
    public Optional<User> findByKeycloakId(String keycloakId) {
        return repository.findByKeycloakId(keycloakId)
                .map(mapper::toDomainEntity);
        // Converte JPA Entity → Domain Entity. Camadas isoladas.
    }
}

// ===== APPLICATION — Service conhece SO o Port =====
@Service
@RequiredArgsConstructor
public class UserRoleAssigner {
    private final UserFindPort userFindPort;  // INTERFACE — nao sabe se e JPA ou Mongo

    public void assignRole(String keycloakId, UserRole role) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(keycloakId));
        // Trocar JPA por Mongo = criar novo Adapter. ESTE Service nao muda.
    }
}
```

**Por que Hexagonal SEMPRE vence?** Porque a "simplicidade" de conectar direto no banco e uma armadilha. O projeto cresce, voce troca uma tecnologia, e descobre que 30 Services precisam ser reescritos. O custo de "algumas classes extras" agora e MUITO menor que o custo de reescrever tudo depois.

---

### 9.5 OCP vs KISS

**O conflito**: O Open/Closed Principle (OCP) diz para usar polimorfismo (interfaces + implementacoes) para que adicionar novos tipos nao exija alterar codigo existente. Mas se voce so tem 1 tipo hoje, criar todo esse pattern e overengineering (KISS).

**Como decidir**: Quantas implementacoes existem HOJE (nao "um dia talvez")?

#### Cenario — Sistema de envio de email

**Situacao 1: so tem 1 tipo de email. KISS vence.**

```java
// Se so existe email de boas-vindas, criar interface + strategy + factory e exagero.

// ERRADO (OCP aplicado cedo demais):
public interface EmailStrategy {
    EmailType getType();
    void send(String to, Map<String, Object> variables);
}

@Component
public class WelcomeEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.WELCOME; }
    public void send(String to, Map<String, Object> variables) {
        // envia welcome
    }
}

// Factory para UM tipo? Para que?
@Component
public class EmailStrategyFactory {
    private final Map<EmailType, EmailStrategy> strategies;
    // ... toda a logica de factory para retornar... 1 estrategia.
}
// Resultado: 3 classes (interface + strategy + factory) para 1 unico tipo de email.


// CORRETO (KISS — classe direta):
@Component
@RequiredArgsConstructor
public class WelcomeEmailSender {
    private final EmailPort emailPort;

    public void send(String to, String username) {
        emailPort.send(to, "welcome-template", Map.of("username", username));
    }
}
// 1 classe. Simples. Funciona. Quando surgir o SEGUNDO tipo, AI refatore.
```

**Situacao 2: ja tem 2+ tipos de email. OCP vence.**

```java
// Agora temos Welcome, PasswordReset e Confirmation. Se usar if/else:

// ERRADO (viola OCP):
@Component
public class EmailSender {
    public void send(String to, EmailType type, Map<String, Object> vars) {
        if (type == EmailType.WELCOME) {
            // 10 linhas de logica de welcome
        } else if (type == EmailType.PASSWORD_RESET) {
            // 10 linhas de logica de reset
        } else if (type == EmailType.CONFIRMATION) {
            // 10 linhas de logica de confirmation
        }
        // Novo tipo = ABRIR este metodo e adicionar mais um if.
        // Risco: quebrar os tipos que ja funcionam.
    }
}


// CORRETO (OCP — cada tipo e uma classe):
public interface EmailStrategy {
    EmailType getType();
    void send(String to, Map<String, Object> variables);
}

@Component
public class WelcomeEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.WELCOME; }
    public void send(String to, Map<String, Object> vars) { /* logica de welcome */ }
}

@Component
public class PasswordResetEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.PASSWORD_RESET; }
    public void send(String to, Map<String, Object> vars) { /* logica de reset */ }
}

// Novo tipo? Cria nova classe. NAO mexe em nenhum codigo existente.
@Component
public class ConfirmationEmailStrategy implements EmailStrategy {
    public EmailType getType() { return EmailType.CONFIRMATION; }
    public void send(String to, Map<String, Object> vars) { /* logica de confirmation */ }
}
// Cada tipo e independente. Nenhum if/else. Facil de testar individualmente.
```

**Resumo OCP vs KISS:**

| Quantos tipos HOJE? | Quem vence | O que fazer |
|----------------------|------------|-------------|
| 1 tipo | KISS | Classe direta, sem interface/factory |
| 2 tipos | Avalie | Se sao simples (2-3 linhas cada), if/else OK. Se complexos, use polimorfismo |
| 3+ tipos | OCP | Use interface + implementacoes. A complexidade se justifica |

---

### Resumo geral dos conflitos

| Conflito | Quem vence | Regra pratica |
|----------|------------|---------------|
| DRY vs KISS | Depende do tamanho | 1-2 linhas: KISS. 3+ linhas de logica: DRY |
| SRP vs KISS | Depende do contexto | Mesmo contexto: KISS (manter junto). Contextos diferentes: SRP |
| SRP vs DRY | Ambos (terceira classe) | Extraia a duplicacao para Validator/Mapper/Helper |
| Hexagonal vs KISS | Hexagonal SEMPRE | Camadas sao sagradas. O custo agora e menor que a divida futura |
| OCP vs KISS | Depende da quantidade | 1 tipo: KISS. 2+ tipos complexos: OCP |

**Dica final sobre conflitos**: Quando estiver em duvida, pergunte: "Se eu precisar mudar isso daqui a 3 meses, minha decisao de hoje vai me AJUDAR ou ATRAPALHAR?" Se a resposta for "atrapalhar", escolha o principio que facilita a mudanca futura.

---

## 10. Mapa de Decisao Rapida

Quando estiver em duvida, siga este fluxo mental:

```
Estou criando uma nova classe?
  |
  +--> Ela tem mais de 1 metodo publico com operacoes distintas?
  |      Sim → Divida em classes separadas (SRP)
  |      Nao → OK
  |
  +--> O codigo que estou escrevendo ja existe em outra classe?
  |      3+ linhas identicas → Extraia para classe compartilhada (DRY)
  |      1-2 linhas de padrao comum → Mantenha duplicado (KISS vence DRY)
  |
  +--> Estou criando uma interface?
  |      Tem 2+ implementacoes? → OK
  |      Tem so 1? → E um Port da Hexagonal? Sim → OK. Nao → Nao crie a interface (KISS)
  |
  +--> Estou fazendo if/else por tipo?
  |      Tipos vao crescer? → Use polimorfismo (OCP)
  |      Tipos sao fixos (2-3)? → if/else e aceitavel (KISS)
  |
  +--> Onde coloco o try-catch?
  |      Adapter → OBRIGATORIO (captura erro tecnico, converte para dominio)
  |      Service → PROIBIDO (deixa a excecao subir)
  |      Controller → PROIBIDO (GlobalExceptionHandler cuida)
  |
  +--> Estou importando algo de outra camada?
  |      Domain importa Infrastructure? → PROIBIDO (Hexagonal)
  |      Application importa Adapter?   → PROIBIDO (DIP)
  |      Application importa Port?      → OK
  |
  +--> O nome do metodo usa verbos do negocio?
  |      "assignRole" → OK (DDD)
  |      "updateUser" generico → Renomeie (DDD)
  |
  +--> Os campos da classe sao private?
         Sim → OK (POO - Encapsulamento)
         Nao → Torne privados, crie metodos de acesso (POO)
```

### Tabela de consulta rapida

| Principio  | Pergunta chave                                          | Se "sim"                         |
|------------|---------------------------------------------------------|----------------------------------|
| SRP        | Esta classe muda por mais de 1 razao?                  | Divida                           |
| OCP        | Adicionar tipo exige alterar codigo existente?          | Use polimorfismo                 |
| LSP        | A subclasse quebra o contrato do pai?                   | Redesenhe                        |
| ISP        | A interface forca metodos que ninguem usa?              | Divida a interface               |
| DIP        | Dependo de classe concreta em vez de interface?         | Use Port/interface               |
| DRY        | Esta logica existe em outro lugar?                      | Extraia para 1 lugar so          |
| KISS       | Existe forma mais simples de resolver?                  | Simplifique                      |
| Clean Code | O proximo dev entende isso em 5 segundos?               | Se nao, reescreva                |
| Hexagonal  | O dominio conhece detalhes de framework?                | Isole atras de Port              |
| DDD        | O codigo fala a lingua do negocio?                      | Renomeie com verbos do dominio   |
| POO        | A logica esta fora do objeto que deveria conte-la?      | Mova para dentro do objeto       |

---

## 11. Exemplo Final — Tudo Junto CERTO

Um cenario completo de "criar pedido" mostrando TODOS os principios aplicados corretamente. Leia os comentarios em cada trecho — eles explicam QUAL principio esta sendo aplicado e POR QUE.

```java
// =============================================================================
// DOMAIN — Java puro, ZERO framework (Hexagonal + POO)
// =============================================================================

// Entity do dominio — sem @Entity, sem @Table, sem Spring. Java puro.
// POO: campos privados, encapsulados
package com.app.domain.entity;

import lombok.Builder;
import lombok.Getter;

@Getter   // Lombok gera getters — encapsulamento: so leitura
@Builder  // Lombok gera builder — forma limpa de criar objetos
public class Order {
    private Long id;
    private String userId;
    private String product;
    private int quantity;
    private OrderStatus status;
}
// Por que nao tem @Entity aqui? Porque o DOMAIN nao pode conhecer JPA.
// Isso e a Arquitetura Hexagonal protegendo o dominio.


// Port — interface que define O QUE a infraestrutura deve saber fazer
// ISP: Port focado — so persistencia de orders, nada de email ou roles
package com.app.domain.port.persistence;

public interface OrderPersistencePort {
    void save(Order order);
    long countByUserId(String userId);
}
// DIP: O Service vai depender DESTA interface, nao da implementacao JPA.


// Port de busca de usuario — separado (ISP)
package com.app.domain.port.persistence;

public interface UserFindPort {
    Optional<User> findByKeycloakId(String keycloakId);
}


// Port de notificacao — separado (ISP)
package com.app.domain.port.notification;

public interface OrderNotificationPort {
    void notifyOrderCreated(String userId, Long orderId);
}


// Excecao do dominio — Java puro
package com.app.domain.exception;

public class OrderLimitException extends BusinessException {
    public OrderLimitException(String userId) {
        super("Usuario atingiu o limite de pedidos: " + userId);
    }
}


// =============================================================================
// APPLICATION — Coordena o fluxo (SRP + DRY + DDD)
// =============================================================================

// Validator — centraliza TODAS as validacoes de orders (SRP + DRY)
package com.app.application.validator;

@Component  // @Component porque e utilitario de validacao, nao logica de negocio
@RequiredArgsConstructor
public class OrderValidator {

    // Clean Code: constante nomeada em vez de "magic number" 10
    private static final int MAX_ORDERS_PER_USER = 10;

    private final UserFindPort userFindPort;
    private final OrderPersistencePort orderPersistencePort;

    // DRY: qualquer Service que precisar validar existencia chama ESTE metodo
    public void validateUserExists(String userId) {
        userFindPort.findByKeycloakId(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    // DRY: regra de limite em UM lugar so
    public void validateOrderLimit(String userId) {
        long count = orderPersistencePort.countByUserId(userId);
        if (count >= MAX_ORDERS_PER_USER) {
            throw new OrderLimitException(userId);
        }
    }
}


// Service — SRP: faz UMA coisa (criar pedido). Nao valida, nao remove, nao lista.
// DDD: metodo se chama "create" — verbo do negocio
package com.app.application.service.order;

@Slf4j
@Service  // @Service porque tem logica de orquestracao
@RequiredArgsConstructor
public class OrderCreator {

    // DIP: todas as dependencias sao interfaces (Ports), nenhuma concreta
    private final OrderPersistencePort orderPersistencePort;
    private final OrderNotificationPort orderNotificationPort;
    private final OrderValidator orderValidator;

    public void create(String userId, String product, int quantity) {
        // Clean Code: PII (userId) somente em debug
        log.info("Criando pedido para produto={}", product);
        log.debug("userId={}", userId);

        // DRY: delega validacao para o Validator (nao duplica aqui)
        orderValidator.validateUserExists(userId);
        orderValidator.validateOrderLimit(userId);

        // POO: cria objeto via builder (encapsulado, imutavel)
        Order order = Order.builder()
                .userId(userId)
                .product(product)
                .quantity(quantity)
                .status(OrderStatus.PENDING)
                .build();

        // Clean Code: sem try-catch no Service (camada errada). Se falhar, a excecao sobe.
        orderPersistencePort.save(order);
        orderNotificationPort.notifyOrderCreated(userId, order.getId());
        log.info("Pedido criado com sucesso");
    }
}
// Metodo com ~10 linhas. Sem aninhamento. Sem magic numbers. Sem try-catch.


// =============================================================================
// INFRASTRUCTURE — Implementa Ports, trata erros tecnicos (Hexagonal + Clean Code)
// =============================================================================

package com.app.infrastructure.adapter;

@Service
@RequiredArgsConstructor
public class OrderPersistenceAdapter implements OrderPersistencePort {

    private final OrderJpaRepository repository;
    private final OrderPersistenceMapper mapper;

    @Override
    public void save(Order order) {
        try {
            // Hexagonal: converte Domain Entity → JPA Entity (tipos separados por camada)
            OrderJpaEntity entity = mapper.toJpaEntity(order);
            repository.save(entity);
        } catch (DataAccessException e) {
            // Clean Code: try-catch no Adapter (camada CERTA)
            // Clean Code: log.error com a excecao inteira (nao so getMessage)
            log.error("Erro ao salvar pedido no banco", e);
            // Converte erro tecnico → erro de dominio
            throw new OrderCreationException("Erro ao persistir pedido", e);
        }
    }

    @Override
    public long countByUserId(String userId) {
        return repository.countByUserId(userId);
    }
}


// =============================================================================
// API — Recebe request, delega, retorna response (Hexagonal + DDD + Clean Code)
// =============================================================================

package com.app.api.controller;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Gerenciamento de pedidos")
public class OrderController {

    private final OrderModuleFacade orderModuleFacade;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Criar pedido")
    @ApiResponse(responseCode = "201", description = "Pedido criado")
    public void create(@RequestBody @Valid CreateOrderRequest request) {
        // DDD: Controller nao tem regra de negocio. So delega.
        // Clean Code: sem try-catch (GlobalExceptionHandler cuida)
        orderModuleFacade.createOrder(request.userId(), request.product(), request.quantity());
    }
}


// DTO de request — record com validacao
package com.app.api.dto.request;

public record CreateOrderRequest(
    @NotBlank @Schema(description = "ID do usuario") String userId,
    @NotBlank @Schema(description = "Nome do produto") String product,
    @Min(1) @Schema(description = "Quantidade") int quantity
) {}
// Por que record e nao class? Porque DTO e so dados — record e mais simples (KISS).
```

**Resumo de TODOS os principios aplicados:**

| Principio  | Onde esta sendo aplicado |
|------------|--------------------------|
| Hexagonal  | Domain puro (sem framework), Service via Ports, Adapter converte tipos |
| SRP        | 1 Service = 1 operacao, validacoes no Validator |
| OCP        | Ports permitem trocar implementacao sem alterar Service |
| LSP        | Adapter cumpre 100% do contrato do Port |
| ISP        | Ports segregados (Find, Persistence, Notification) |
| DIP        | Service depende de interfaces, nunca de concretas |
| DRY        | validateUserExists centralizado no Validator |
| KISS       | Sem abstracoes extras, sem patterns desnecessarios |
| Clean Code | Metodos curtos, logs seguros, try-catch so no Adapter, constantes nomeadas |
| DDD        | Verbos do negocio (create), regras no Validator, Controller so delega |
| POO        | Campos privados, builder, encapsulamento |

---

## 12. Exemplo Final — Tudo Junto ERRADO

A mesma funcionalidade (criar pedido), mas com TODOS os principios violados. Os comentarios mostram cada violacao.

```java
// =============================================================================
// DOMAIN — mas com JPA dentro (viola Hexagonal)
// =============================================================================

package com.app.domain.entity;

import jakarta.persistence.*;  // VIOLACAO HEXAGONAL: framework no dominio
import lombok.Data;            // VIOLACAO POO: @Data expoe tudo, sem encapsulamento

@Data    // gera getters, setters, equals, hashCode — expoe todos os campos
@Entity  // VIOLACAO HEXAGONAL: anotacao JPA no dominio
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String userId;
    private String product;
    private int quantity;
    private String status;  // VIOLACAO DDD: String em vez de enum. "PENDING" ou "pending"?
}


// =============================================================================
// SERVICE — faz TUDO (viola SRP, DIP, DRY, Clean Code, DDD, Hexagonal)
// =============================================================================

package com.app.application.service;

// VIOLACAO DIP + HEXAGONAL: importa classes concretas da Infrastructure
import com.app.infrastructure.repository.OrderJpaRepository;
import com.app.infrastructure.repository.UserJpaRepository;
import com.app.infrastructure.external.email.EmailClient;

@Service
public class OrderService {

    @Autowired  // VIOLACAO CLEAN CODE: Field Injection (use construtor)
    private OrderJpaRepository orderRepository;

    @Autowired  // VIOLACAO DIP: depende de classe concreta, nao de interface
    private UserJpaRepository userRepository;

    @Autowired
    private EmailClient emailClient;

    // VIOLACAO SRP: create + cancel + list na mesma classe (3 razoes para mudar)
    // VIOLACAO DDD: nenhum verbo especifico do negocio

    public void create(String userId, String product, int quantity) {

        // VIOLACAO CLEAN CODE: PII no println (nem e log, e println!)
        System.out.println("Criando pedido para user: " + userId);

        // VIOLACAO DRY: este bloco de validacao esta copiado no cancel() abaixo
        if (userRepository.findById(userId) == null) {
            throw new RuntimeException("User not found");
            // VIOLACAO CLEAN CODE: RuntimeException generica. Use excecao do dominio.
        }

        // VIOLACAO CLEAN CODE: aninhamento 3+ niveis
        if (userId != null) {
            if (product != null) {
                if (quantity > 0) {
                    try {
                        // VIOLACAO CLEAN CODE: try-catch no Service (deveria ser no Adapter)

                        // VIOLACAO PERFORMANCE: carrega TODOS os pedidos do banco para contar
                        long count = orderRepository.findAll().stream()
                                .filter(o -> o.getUserId().equals(userId))
                                .count();

                        // VIOLACAO CLEAN CODE: magic number "10" sem constante
                        if (count >= 10) {
                            throw new RuntimeException("Limit reached");
                        }

                        Order order = new Order();
                        order.setUserId(userId);       // POO: manipulacao direta de campos
                        order.setProduct(product);
                        order.setQuantity(quantity);
                        order.setStatus("PENDING");    // VIOLACAO CLEAN CODE: magic string

                        orderRepository.save(order);

                        try {
                            emailClient.send(userId, "Pedido criado");
                        } catch (Exception e) {
                            // VIOLACAO CLEAN CODE: excecao ENGOLIDA — so loga e segue
                            System.out.println("Erro email: " + e.getMessage());
                            // Ninguem sabe que o email falhou. Bug silencioso.
                        }

                    } catch (Exception e) {
                        // VIOLACAO CLEAN CODE: catch generico + log sem stacktrace
                        System.out.println("Erro: " + e.getMessage());
                    }
                }
            }
        }
    }

    // VIOLACAO SRP: segunda operacao na mesma classe
    public void cancel(String orderId, String userId) {
        // VIOLACAO DRY: mesma validacao de usuario copiada
        if (userRepository.findById(userId) == null) {
            throw new RuntimeException("User not found");
        }

        Order order = orderRepository.findById(Long.parseLong(orderId)).orElse(null);
        if (order != null) {
            order.setStatus("CANCELLED");  // VIOLACAO: magic string + manipulacao direta
            orderRepository.save(order);
        }
        // Se order == null, nada acontece. Falha SILENCIOSA. Bug.
    }

    // VIOLACAO SRP: terceira operacao na mesma classe
    public Object list(String userId) {
        // VIOLACAO NOMENCLATURA: retorno "Object" generico
        // VIOLACAO PERFORMANCE: sem paginacao
        return orderRepository.findAll();
    }
}
```

**Contagem de violacoes neste codigo:**

| Principio   | Violacoes | Detalhe |
|-------------|-----------|---------|
| Hexagonal   | 3 | JPA no Domain, imports de infra no Service |
| SRP         | 3 | create + cancel + list na mesma classe |
| DIP         | 3 | Depende de concretas (JpaRepository, EmailClient) |
| DRY         | 2 | Validacao de usuario duplicada, magic string duplicada |
| Clean Code  | 8+ | Field injection, PII em println, aninhamento 4 niveis, magic numbers, try-catch no Service, excecao engolida, log sem stacktrace, RuntimeException generica |
| POO         | 3 | @Data expondo tudo, manipulacao direta de campos, sem encapsulamento |
| DDD         | 2 | Verbos genericos, regra de negocio no Service |
| KISS        | 0 | Ironicamente, nao tem abstracoes demais — mas o codigo e um caos |
| Performance | 2 | findAll para contar, findAll sem paginacao |
| **Total**   | **~26** | Em apenas 2 arquivos |

### Comparacao lado a lado

| Aspecto                  | CORRETO                                     | ERRADO                                        |
|--------------------------|---------------------------------------------|------------------------------------------------|
| Quantidade de classes    | ~10 classes focadas                         | 2 classes monoliticas                          |
| Domain                   | Java puro, sem framework                    | JPA Entity dentro do dominio                   |
| Dependencias             | Interfaces (Ports)                          | Classes concretas (JpaRepository)              |
| Injecao de dependencia   | Construtor (`@RequiredArgsConstructor`)      | Campo (`@Autowired`)                           |
| Responsabilidades        | 1 por classe                                | 3+ na mesma classe                             |
| Validacoes               | Centralizadas no Validator                  | Copiadas em cada metodo                        |
| Try-catch                | Somente no Adapter                          | No Service + excecao engolida                  |
| Logs                     | PII em debug, stacktrace no error           | PII em println, sem stacktrace                 |
| Valores fixos            | Constantes nomeadas                         | Magic numbers e strings                        |
| Testabilidade            | Facil (mock dos Ports)                      | Dificil (acoplado a JPA, Email)                |
| Trocar Keycloak/JPA      | Criar novo Adapter                          | Reescrever o Service inteiro                   |
| Verbos                   | Do negocio (assignRole, create)             | Genericos (update, save, list)                 |
| Encapsulamento           | Campos private, builder                     | @Data com tudo exposto                         |
