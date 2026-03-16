# Sistema de Exceptions — shared/exception

## Visao Geral

O sistema trata **todas** as exceptions da API num unico ponto centralizado, transformando qualquer erro (de negocio, validacao, seguranca, persistencia ou inesperado) numa resposta JSON padronizada.

```
Codigo lanca exception
        |
        v
AdvancedGlobalExceptionHandler (intercepta)
        |
        v
Sub-handler especializado (monta a resposta)
        |
        v
JSON padronizado para o cliente
```

---

## Resposta JSON padrao

Toda exception vira este formato (AdvancedErrorResponse):

```json
{
  "timestamp": "2026-03-15T14:30:00",
  "status": 404,
  "error": "Produtor nao encontrado",
  "messages": ["Nenhum produtor foi encontrado com o identificador informado."],
  "path": "/api/v1/producers/99"
}
```

- `error` — mensagem curta traduzida (vem do `messages.properties`)
- `messages` — lista de detalhes (pode ter varios no caso de validacao)
- `path` — endpoint que deu erro

---

## Fluxo completo passo a passo

```
1. Service lanca:  throw new ProducerNotFoundException(errorCode, msg, id)
                          |
                          | errorCode = ProducerErrorCode.PRODUCER_NOT_FOUND
                          | que internamente tem messageKey = "producer.not.found"
                          |
2. Spring intercepta via @RestControllerAdvice
                          |
                          v
3. AdvancedGlobalExceptionHandler identifica o tipo:
   - BusinessException?     → BusinessExceptionHandler
   - MethodArgumentNotValid? → ValidationExceptionHandler
   - AccessDeniedException?  → SecurityExceptionHandler
   - EntityNotFoundException? → PersistenceExceptionHandler
   - Exception generica?     → GenericExceptionHandler
                          |
                          v
4. Sub-handler pega o errorCode ("producer.not.found")
   e passa pro I18nMessageResolver
                          |
                          v
5. I18nMessageResolver busca no messages.properties:
   - "producer.not.found"        → "Produtor nao encontrado"
   - "producer.not.found.detail" → "Nenhum produtor foi encontrado..."
                          |
                          v
6. ExceptionResponseBuilder monta o AdvancedErrorResponse
                          |
                          v
7. Retorna ResponseEntity<AdvancedErrorResponse> com status HTTP correto
```

---

## Estrutura de arquivos

```
shared/exception/
├── BusinessException.java          ← Classe base abstrata (todas exceptions de negocio herdam)
├── dto/
│   └── AdvancedErrorResponse.java  ← DTO da resposta JSON
└── handler/
    ├── AdvancedGlobalExceptionHandler.java  ← @RestControllerAdvice (orquestrador)
    ├── BusinessExceptionHandler.java        ← BusinessException e subclasses
    ├── ValidationExceptionHandler.java      ← @Valid e IllegalArgument
    ├── SecurityExceptionHandler.java        ← AccessDeniedException
    ├── PersistenceExceptionHandler.java     ← EntityNotFound e DataIntegrity
    ├── GenericExceptionHandler.java         ← Fallback para qualquer Exception
    ├── ExceptionResponseBuilder.java        ← Fabrica o AdvancedErrorResponse
    ├── I18nMessageResolver.java             ← Traduz errorCode → mensagem pt-BR
    └── WebRequestUtils.java                 ← Extrai path da request
```

---

## BusinessException — a classe base

Todas as exceptions de negocio herdam dela:

```java
public abstract class BusinessException extends RuntimeException {
    private final String errorCode;      // ex: "producer.not.found"
    private final HttpStatus httpStatus;  // ex: HttpStatus.NOT_FOUND (404)
    private final Map<String, Object> metadata; // dados extras pro log
}
```

**Dois construtores:**
- `(errorCode, message, httpStatus)` — erro de regra de negocio
- `(errorCode, message, cause, httpStatus)` — wrap de exception tecnica (ex: DataAccessException)

**metadata:** cada subclasse adiciona dados contextuais via `addMetadata()`. Exemplo: `addMetadata("farmId", 42)`. Isso aparece nos logs, nao na resposta ao cliente.

---

## Hierarquia de exceptions por modulo

Cada modulo define suas proprias exceptions que herdam de BusinessException:

```
BusinessException (abstrata)
├── UserNotFoundException          → 404
├── UserBusinessException          → variavel (400, 409, 428...)
├── ProducerNotFoundException      → 404
├── ProducerBusinessException      → variavel
├── FarmNotFoundException          → 404
├── FarmBusinessException          → 500
├── FieldNotFoundException         → 404
├── FieldBusinessException          → 500
├── OperationNotFoundException     → 404
├── OperationBusinessException      → 500
├── AgriLibraryNotFoundException   → 404
├── AgriLibraryBusinessException    → 500
├── KeycloakException              → variavel (401, 404, 500, 502, 503)
├── EmailSendException             → 503
├── EmailTemplateException         → 500
└── AiIntegrationException         → 503
```

---

## ErrorCode enums

Cada modulo tem um enum que define os codigos de erro possiveis. Exemplo:

```java
public enum FarmErrorCode {
    FARM_NOT_FOUND("farm.not.found"),
    FARM_CREATION_FAILED("farm.creation.failed"),
    ...
    private final String messageKey;  // mapeia para messages.properties
}
```

A messageKey eh a ponte entre o enum e o `messages.properties`.

---

## messages.properties — traducao i18n

Cada errorCode tem duas entradas:

```properties
# Mensagem curta (campo "error" do JSON)
farm.not.found=Fazenda nao encontrada

# Detalhe (campo "messages" do JSON)
farm.not.found.detail=Nenhuma fazenda foi encontrada com o identificador informado.
```

O `I18nMessageResolver` faz a busca:
- `resolve("farm.not.found")` → retorna a mensagem curta
- `resolveWithDetail("farm.not.found")` → busca `farm.not.found.detail` automaticamente

Se a chave nao existir no properties, retorna o proprio codigo como fallback (nao quebra).

---

## Handlers especializados — o que cada um trata

### BusinessExceptionHandler
Trata qualquer subclasse de `BusinessException`. Pega o `errorCode` da exception, traduz via i18n, e retorna o status HTTP que a exception define.

### ValidationExceptionHandler
- **MethodArgumentNotValidException** — erros de `@Valid` nos DTOs. Extrai cada campo invalido e monta uma lista de mensagens.
- **IllegalArgumentException** — argumentos invalidos. Retorna 400.

### SecurityExceptionHandler
- **AccessDeniedException** — Spring Security lanca quando o usuario nao tem permissao. Retorna 403.

### PersistenceExceptionHandler
- **EntityNotFoundException** — JPA lanca quando entidade nao existe. Retorna 404.
- **DataIntegrityViolationException** — violacao de constraint (unique, FK). Retorna 409.

### GenericExceptionHandler
Fallback para qualquer `Exception` que nao foi capturada pelos outros. Retorna 500 com mensagem generica. Loga o stack trace completo.

---

## AdvancedGlobalExceptionHandler — o orquestrador

Eh a unica classe com `@RestControllerAdvice`. Nao tem logica propria — apenas delega para o sub-handler correto via `@ExceptionHandler`:

```
@ExceptionHandler(BusinessException.class) → businessHandler.handle()
@ExceptionHandler(MethodArgumentNotValidException.class) → validationHandler.handle()
@ExceptionHandler(AccessDeniedException.class) → securityHandler.handleAccessDenied()
@ExceptionHandler(EntityNotFoundException.class) → persistenceHandler.handleEntityNotFound()
@ExceptionHandler(DataIntegrityViolationException.class) → persistenceHandler.handleDataIntegrityViolation()
@ExceptionHandler(IllegalArgumentException.class) → validationHandler.handleIllegalArgument()
@ExceptionHandler(Exception.class) → genericHandler.handle() (fallback)
```

A ordem importa: Spring usa a mais especifica primeiro. `BusinessException` captura antes de `Exception`.

---

## Como criar uma nova exception

1. **Crie o ErrorCode no enum do modulo:**
```java
public enum MeuModuloErrorCode {
    ITEM_NOT_FOUND("meumodulo.item.not.found"),
    ...
}
```

2. **Crie a exception herdando BusinessException:**
```java
public class MeuModuloNotFoundException extends BusinessException {
    public MeuModuloNotFoundException(MeuModuloErrorCode errorCode, String message, Long id) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        addMetadata("itemId", id);
    }
}
```

3. **Adicione as mensagens no messages.properties:**
```properties
meumodulo.item.not.found=Item nao encontrado
meumodulo.item.not.found.detail=O item solicitado nao existe.
```

4. **Lance no service:**
```java
throw new MeuModuloNotFoundException(
    MeuModuloErrorCode.ITEM_NOT_FOUND,
    "Item not found with id: " + id,  // msg tecnica pro log
    id
);
```

Nao precisa mexer em nenhum handler — o `BusinessExceptionHandler` ja trata automaticamente qualquer subclasse de `BusinessException`.

---

## Resumo do design

| Principio | Como eh aplicado |
|-----------|-----------------|
| **SRP** | Cada handler cuida de um tipo de exception |
| **OCP** | Novas BusinessExceptions funcionam sem mudar handlers |
| **i18n** | Mensagens ao usuario vem do messages.properties, nunca hardcoded |
| **Separacao log vs resposta** | `message` da exception vai pro log; `errorCode` traduzido vai pro cliente |
| **metadata** | Dados extras (IDs, contexto) ficam no log, nunca vazam pro cliente |
