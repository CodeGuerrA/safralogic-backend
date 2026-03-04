---
description: "Cria e organiza a camada de testes seguindo a arquitetura hexagonal e cobertura obrigatória do projeto."
---

# 🛠️ WORKFLOW: Implementar Testes (/test)

**Descrição**: Utilizado para criar a estrutura completa de testes focado no **Quality Gate** do projeto, garantindo isolamento total por meio das diretrizes do `testing-patterns.md`.

---

## 🚀 Processo Obrigatório — Etapas da Testagem

### FASE 1 — Socrático dos Testes e Planejamento
- Ao iniciar o comando `/test`, primeiro identifique as classes modificadas e escopos de cobertura através do `sequential-thinking`.
- Analise os fluxos e branches de controle (if/else/throws/return value) para definir os cenários BDD a serem criados. Ex: "`should_[Expected]_when_[Condition]`".

### FASE 2 — Mental Double-Check & Fixture Scaffolding (Zero Rework)
- Antes de redigir o teste com a mão na massa, cheque mentalmente seu plano de cenários felizes e tristes: _"Eu não posso errar meu teste, ele tem que funcionar de primeira. Como forçar essa ramificação falhar no Service via Mock?"_
- Crie ou use a **`Fixture`** para aquele contexto:
  `src/test/java/.../<modulo>/fixture/<Domain>Fixture.java`.
- Crie métodos estáticos claros (ex: `validProducer()`). Esse dado precisa ser utilizado com flexibilidade.
- Antes do Assert no arquivo, OBRIGATORIAMENTE adicione um comentário inteligente de negócio explicando a intenção.

### FASE 3 — Escrita de Testes por Camada (Agente T: Revisor)
Baseado nos requisitos do Pilar 15, crie as classes seguindo a matriz:
1. **Controller Tests (`@WebMvcTest`)**: Valide Status Codes. Mocks na Facade e no Mapper. Requisições JSON puras.
2. **Facade Tests**: Assegure o fluxo e delegações através de instâncias injetadas `Mock` dos serviços. Valide invocações (Mockito `verify()`).
3. **Application Services Tests (`@ExtendWith(MockitoExtension.class)`)**: Mock do Port Externo e Validações detalhadas. Cobertura dos "happy e sad paths" obrigatória (AssertThrows, verify times=X). Todos os retornos condicionais nulos ou exceções devem ser previstos.
4. **Adapter Tests (`@DataJpaTest`)**: Salve na base via in-memory Database e verifique restrições `@SQLRestriction` e integridade JPA.
5. **Entity Tests**: Validação da regra pura contida no objeto POJO (Domínio limpo).
6. **Mapeamento (MapStruct)**: Garantia de que a biblioteca MapStruct resolve atributos sem NullPointers.

### FASE 4 — Testes Relacionais e de Ouro (E2E)
- Para garantir estabilidade e ausência de problemas por integridade relacional, **construa arquivos E2E** com `@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)`.
- Chame a criação da entidade pai, seguida da entidade filha. 
- Realize o GET ou query na base após ação atestando o funcionamento perfeito (Ex: `FarmController Integration Test` que cria o Produtor e o salva real no banco H2 para acoplar no DTO). 

### FASE 5 — Build & Validação
- O fluxo `/test` conclui após a certeza de cobertura verde, seja por CI/CD e revisão técnica (Agente `@reviewer-tester`).

> ⚠️ Nota: Um arquivo SEM um acompanhante testável (com exceção de Records de POJO simples que não contêm lógica de verificação, e enums constantes) NÃO está `Done`.
