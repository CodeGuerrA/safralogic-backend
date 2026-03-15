# Protocolo de Tratamento de Exceções — Best Practices

Este documento define onde e como devem ser tratadas as exceções no projeto **SafraLogic**, seguindo os princípios de *Clean Architecture* e os mandatos do *Antigravity Constitution*.

---

## 🏛️ Fluxo de Responsabilidades por Camada

Para manter o código limpo e facilitar a manutenção, seguimos a "Regra de Ouro" de onde colocar os blocos `try-catch`:

---

## 🛡️ Ordem de Defesa (Fluxo de Execução)

Ao implementar uma funcionalidade, as exceções devem ser aplicadas na seguinte ordem lógica:

1.  **1ª Camada: Existência (Service)**: A primeira ação deve ser verificar se o recurso existe. Lança **404 (Not Found)** via `orElseThrow()`.
2.  **2ª Camada: Regras de Negócio (Service)**: Validações de domínio, conflitos ou estados inválidos. Lança **400 (Bad Request)** ou **409 (Conflict)** via `if`.
3.  **3ª Camada: Segurança Técnica (Adapter)**: A barreira final. Envolve a persistência ou chamada externa em um **`try-catch`**. Lança **500 (Internal Server Error)** em caso de falha de infraestrutura.

### Exemplo de Fluxo Unificado (Update de Produtor)

```java
// --- CAMADA DE SERVIÇO (APPLICATION) ---
public void execute(Long id, UpdateRequest request) {
    // 1ª CAMADA: EXISTÊNCIA (404)
    var producer = findPort.findById(id)
        .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND, "Não achou", id));

    // 2ª CAMADA: REGRA DE NEGÓCIO (409)
    if (existencePort.existsByEmail(request.email())) {
        throw new ProducerBusinessException(ProducerErrorCode.EMAIL_ALREADY_EXISTS, "Conflito", request.email());
    }

    producer.updateInfo(request.name(), request.email());

    // Delega para o Adapter
    savePort.save(producer);
}

// --- CAMADA DE INFRAESTRUTURA (ADAPTER) ---
public void save(Producer p) {
    try {
        repository.save(mapper.toJpa(p));
    } catch (DataAccessException e) {
        // 3ª CAMADA: SEGURANÇA TÉCNICA (500)
        throw new ProducerBusinessException(
            ProducerErrorCode.PRODUCER_UPDATE_FAILED,
            "Erro de banco ao salvar",
            p.getId(),
            e);
    }
}
```
---

## 🚀 Workflow de Implementação

Para adicionar um novo erro ao sistema, siga esta sequência:

1.  **Enum (`ErrorCode`)**: Adicione a constante no enum do módulo (ex: `ProducerErrorCode.java`).
2.  **i18n (`messages.properties`)**: Defina as mensagens curta e detalhada para o novo código.
3.  **Mapeamento (`resolveStatus`)**: Se usar uma exceção genérica (`BusinessException`), mapeie o código para o status HTTP correto.
4.  **Código (`throw`)**: Lance a exceção no ponto correto do fluxo (Service ou Adapter).

---

## 🏛️ Responsabilidades por Camada
**Foco: Tratamento de Falhas Técnicas.**
Sempre que o código interage com recursos externos (Banco de Dados, Keycloak, APIs de IA), deve-se capturar exceções de tecnologia e convertê-las em exceções de domínio.

- **O que fazer:** Usar `try-catch` para capturar exceções do framework (ex: `DataAccessException`).
- **O que lançar:** Re-lançar como uma `BusinessException` (ou subclasse como `ProducerBusinessException`) com status **500**.
- **Regra:** Nunca deixe uma exceção de banco (JPA/Hibernate) vazar para a camada de serviço sem tratamento.

```java
// Exemplo no Adapter
try {
    return repository.save(entity);
} catch (DataAccessException e) {
    throw new ProducerBusinessException(
        ProducerErrorCode.PRODUCER_CREATION_FAILED, // Mapeado para 500
        "Erro técnico ao persistir produtor",
        entity.getEmail(),
        e // Preserva a stack trace original para o log
    );
}
```

### 2. Aplicação (Services)
**Foco: Regras de Negócio e Existência.**
Os serviços não devem lidar com falhas técnicas (deixe-as subir do Adapter). O foco aqui é validar se o dado existe e se as regras de domínio são respeitadas.

- **O que fazer:** Usar `Optional.orElseThrow()` para buscas mandatárias e validações de fluxo.
- **O que lançar:**
    - `NotFoundException` (**404**) para recursos inexistentes.
    - `BusinessException` (**400/409**) para violação de regras (ex: e-mail já cadastrado).

#### Exemplo A: Busca Mandatária (Find)
```java
public Producer execute(Long id, String userId) {
    return findPort.findById(id, userId)
        .orElseThrow(() -> new ProducerNotFoundException(
            ProducerErrorCode.PRODUCER_NOT_FOUND,
            "Tentativa de acesso a produtor inexistente ou de outro usuário",
            id
        ));
}
```

#### Exemplo B: Validação de Regra de Negócio (Conflict)
```java
public void validateUniqueness(String email) {
    if (existencePort.existsByEmail(email)) {
        throw new ProducerBusinessException(
            ProducerErrorCode.EMAIL_ALREADY_EXISTS,
            "Violação de unicidade de email",
            email
        );
    }
}
```

#### Exemplo C: Uso de Metadados para Contexto de Erro
```java
public void processItems(List<Item> items) {
    items.forEach(item -> {
        try {
            // lógica...
        } catch (Exception e) {
            var ex = new ProducerBusinessException(ProducerErrorCode.PRODUCER_UPDATE_FAILED, "Falha no item", item.getId());
            ex.addMetadata("itemDetail", item.getDetail());
            throw ex;
        }
    });
}
```

### 3. Interface (Controllers)
**Foco: Exposição de Endpoints.**
Os controllers devem ser "burros" e apenas delegar a chamada para os serviços.

- **O que fazer:** **NADA.** Não use `try-catch` em controllers.
- **Regra:** Deixe as exceções fluírem. O `GlobalExceptionHandler` captura qualquer erro automaticamente.

#### Exemplo de Controller Limpo (Padrão Antigravity)
```java
@DeleteMapping("/{id}")
public ResponseEntity<Void> delete(@PathVariable Long id, Authentication auth) {
    // A exceção 404 ou 500 pode vir lá de dentro, o Controller delega.
    deleteService.execute(id, auth.getName());
    return ResponseEntity.noContent().build();
}
```
---

## 🚦 Matriz de Decisão (Status HTTP)

| Situação | Camada | Exceção Sugerida | Código | Status |
| :--- | :--- | :--- | :--- | :--- |
| Falha no Banco/Rede | Adapter | `BusinessException` | `*_FAILED` | 500 |
| Registro não encontrado | Service | `NotFoundException` | `*_NOT_FOUND` | 404 |
| Dado duplicado (Unicidade) | Service | `BusinessException` | `*_ALREADY_EXISTS` | 409 |
| Dado inválido/Imutável | Service | `BusinessException` | `*_INVALID / *_UNCHANGED` | 400 |

---

## 📝 Boas Práticas (Checklist)

1.  **Preserve a Causa:** Sempre passe a exceção original (`cause`) no construtor da sua `BusinessException` dentro dos Adapters. Isso é vital para o *debug*.
2.  **Identificadores:** Use sempre o campo `identifier` nas exceções para ajudar na rastreabilidade (ex: passar o ID ou E-mail que gerou o erro).
3.  **Metadados:** Adicione informações extras via `addMetadata()` para enriquecer os logs sem expor dados sensíveis ao cliente final.
4.  **Zero Hardcoded Tags:** Nunca coloque mensagens em português direto no código. Use sempre o `errorCode` vinculado ao `messages.properties`.

---
_Documentação gerada pelo Antigravity Agent v2.0_
